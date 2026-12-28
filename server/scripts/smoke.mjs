/**
 * 端到端冒烟：4 个客户端建房 → 进房 → 准备 → 开局 → 亮主 → 埋底 → 摘星 → 出牌 → 重连。
 * 用法：node scripts/smoke.mjs
 *      WS_URL=ws://127.0.0.1:8080 node scripts/smoke.mjs
 */
import { WebSocket } from 'ws';

const URL = process.env.WS_URL ?? 'ws://127.0.0.1:8080';
const PASSWORD = 'smoke-pass-1234';

function createClient(name) {
  const ws = new WebSocket(URL);
  const inbox = [];
  const waiters = [];
  const client = {
    name,
    seat: undefined,
    token: undefined,
    hand: [],
    lastState: undefined,
    lastTurn: undefined,
  };
  let seq = 0;

  ws.on('message', (raw) => {
    const frame = JSON.parse(raw.toString());

    // 客户端视角维护手牌：dealt 覆盖，自己出牌则移除
    if (frame.type === 'game.dealt') client.hand = frame.data.hand ?? [];
    if (frame.type === 'game.played' && frame.data.seat === client.seat) {
      const drop = new Set((frame.data.cards ?? []).map((card) => card.id));
      client.hand = client.hand.filter((card) => !drop.has(card.id));
    }
    if (frame.type === 'room.state') client.lastState = frame.data;
    if (frame.type === 'game.turn') client.lastTurn = frame.data;
    if (frame.type === 'session.issued') {
      client.seat = frame.data.seat;
      client.token = frame.data.token;
    }

    const index = waiters.findIndex(
      (w) => w.type === frame.type && (!w.predicate || w.predicate(frame)),
    );
    if (index >= 0) {
      const waiter = waiters.splice(index, 1)[0];
      waiter.resolve(frame);
      return;
    }
    inbox.push(frame);
  });

  const opened = new Promise((resolve, reject) => {
    ws.once('open', resolve);
    ws.once('error', reject);
  });

  function waitWhere(type, predicate, timeoutMs) {
    const index = inbox.findIndex((f) => f.type === type && (!predicate || predicate(f)));
    if (index >= 0) return Promise.resolve(inbox.splice(index, 1)[0]);

    return new Promise((resolve, reject) => {
      const waiter = {
        type,
        predicate,
        resolve: (frame) => {
          clearTimeout(timer);
          resolve(frame);
        },
      };
      waiters.push(waiter);
      const timer = setTimeout(() => {
        const i = waiters.indexOf(waiter);
        if (i >= 0) waiters.splice(i, 1);
        reject(new Error(`${name}: 等待 ${type} 超时`));
      }, timeoutMs ?? 6000);
    });
  }

  client.opened = opened;
  client.send = (type, data) => {
    seq += 1;
    ws.send(JSON.stringify({ v: 1, type, seq, ts: Date.now(), data }));
  };
  client.wait = (type, timeoutMs) => waitWhere(type, undefined, timeoutMs);
  client.waitWhere = waitWhere;
  client.close = () => ws.close();
  client.frameDump = () => JSON.stringify(inbox);
  return client;
}

/** 轮询本地快照，比等帧更稳（同一帧可能被前面的步骤消费掉） */
async function waitFor(label, predicate, timeoutMs = 8000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (predicate()) return;
    await new Promise((resolve) => setTimeout(resolve, 50));
  }
  throw new Error(`等待状态超时：${label}`);
}

async function main() {
  const names = ['房主', '玩家A', '玩家B', '玩家C'];
  const players = names.map(createClient);

  for (const player of players) {
    await player.opened;
    player.send('hello', { protocolVersion: 1, clientVersion: 'smoke-2' });
    const ok = await player.wait('hello.ok');
    console.log(`[hello] ${player.name} -> playerId=${ok.data.playerId}`);
  }

  players[0].send('room.create', { nickname: '房主', password: PASSWORD });
  const issued = await players[0].wait('session.issued');
  const roomCode = issued.data.roomCode;
  await players[0].waitWhere('room.state', (f) => f.data.seats?.filter((s) => s.occupied).length === 1);
  console.log(`[create] 房间码=${roomCode} 座位=${issued.data.seat}`);

  for (let i = 1; i < players.length; i += 1) {
    players[i].send('room.join', { roomCode, password: PASSWORD, nickname: players[i].name });
    await players[i].wait('session.issued');
    await players[i].waitWhere(
      'room.state',
      (f) => f.data.seats?.filter((s) => s.occupied).length === i + 1,
    );
    console.log(`[join] ${players[i].name} 座位=${players[i].seat}`);
  }

  for (const player of players) player.send('room.ready', { ready: true });
  for (const player of players) {
    await player.waitWhere(
      'room.state',
      (f) => f.data.seats?.filter((s) => s.occupied).every((s) => s.ready),
    );
  }
  console.log('[ready] 四人已准备');

  // 越权：非房主不能开局
  players[1].send('room.start', {});
  const guard = await players[1].wait('error');
  console.log(`[guard] 非房主开局被拒 -> ${guard.data.code}`);
  if (guard.data.code !== 'ERR_NOT_HOST') throw new Error('越权校验失效');

  for (const player of players) player.lastState = undefined;

  players[0].send('room.start', {});
  await waitFor('进入亮主阶段', () => players[0].lastState?.phase === 'DECLARE');
  console.log('[start] 阶段=DECLARE');

  // 每人都拿到 39 张自己的牌
  await waitFor('四人手牌下发', () => players.every((p) => p.hand.length === 39));
  console.log(`[dealt] 手牌=${players.map((p) => p.hand.length).join('/')}`);

  // 隐私抽查：别人的帧里不该出现我的牌
  const host = players[0];
  const guest = players[1];
  const hostIds = new Set(host.hand.map((card) => card.id));
  const leaked = [...hostIds].filter((id) => guest.frameDump().includes(id));
  if (leaked.length > 0) throw new Error(`泄露他人手牌 ${leaked.length} 张`);
  console.log('[privacy] 他人帧中未出现我的手牌 ✓');

  // 亮主：谁手里有大王谁亮
  const declarer = players.find((p) => p.hand.some((card) => card.rank === 'BJ'));
  if (!declarer) throw new Error('四家都没有大王，无法亮主');
  const joker = declarer.hand.find((card) => card.rank === 'BJ');
  declarer.send('game.declare', { cardId: joker.id });
  const declared = await players[0].wait('game.declared');
  console.log(`[declare] 座位=${declared.data.seat} 大王数=${declared.data.bigJokerCount}`);

  // 亮主窗口 12 秒，等满窗口才定主（其他人还有反主机会）
  const decided = await players[0].wait('game.trumpDecided', 25000);
  const dealerSeat = decided.data.dealerSeat;
  console.log(`[trump] 主花色=${decided.data.trumpSuit} 庄家=${dealerSeat} 原因=${decided.data.reason}`);
  if (dealerSeat !== declarer.seat) throw new Error('亮主者应成为庄家');

  const dealer = players.find((p) => p.seat === dealerSeat);
  await waitFor('庄家收底 45 张', () => dealer.hand.length === 45);
  console.log(`[bottom] 庄家手牌=${dealer.hand.length}`);

  const bury = dealer.hand.filter((card) => card.rank !== 'BJ').slice(0, 6).map((card) => card.id);
  dealer.send('game.bury', { cards: bury });

  await waitFor('进入扣王阶段', () => players[0].lastState?.phase === 'KOUWANG');
  await waitFor('庄家埋底后 39 张', () => dealer.hand.length === 39);
  console.log('[bury] 埋底 6 张完成，进入 KOUWANG');

  for (const player of players) player.send('game.zhaixing.skip', {});
  await waitFor('进入出牌阶段', () => players[0].lastState?.phase === 'PLAYING');
  console.log('[zhaixing] 四家均不扣王，进入 PLAYING');

  // 庄家先出：出一张单牌（以 game.turn 帧为准，不用 room.state 的镜像）
  await waitFor('轮到庄家', () => players[0].lastTurn?.seat === dealerSeat);
  const lead = dealer.hand[0];
  const beforeCount = dealer.hand.length;
  dealer.send('game.play', { cards: [lead.id] });

  const played = await players[0].wait('game.played');
  console.log(`[play] 座位=${played.data.seat} 牌数=${played.data.cards.length} 剩余=${played.data.handCount}`);
  if (played.data.handCount !== beforeCount - 1) throw new Error('出牌后手牌张数不对');

  // 非法出牌：不是当前该出牌的人发牌应被拒
  await waitFor('轮到下家', () => players[0].lastTurn?.seat !== dealerSeat);
  const currentSeat = players[0].lastTurn.seat;
  const outsider = players.find((p) => p.seat !== currentSeat);
  outsider.send('game.play', { cards: [outsider.hand[0].id] });
  const notTurn = await outsider.wait('error');
  if (notTurn.data.code !== 'ERR_NOT_YOUR_TURN') {
    throw new Error(`非法出牌应报 ERR_NOT_YOUR_TURN，实际 ${notTurn.data.code}`);
  }
  console.log(`[guard] 非当前回合出牌被拒 -> ${notTurn.data.code}`);

  // 断线重连：应拿回原座位 + 自己的手牌 + 当前墩
  const reconnect = createClient('庄家-重连');
  await reconnect.opened;
  reconnect.send('hello', { protocolVersion: 1, sessionToken: dealer.token });
  await reconnect.wait('hello.ok');
  const resumed = await reconnect.wait('room.state');
  console.log(`[reconnect] 座位=${resumed.data.mySeat} 阶段=${resumed.data.phase}`);
  if (resumed.data.mySeat !== dealerSeat) throw new Error('重连未恢复原座位');
  await waitFor('重连补发手牌', () => reconnect.hand.length === beforeCount - 1);
  const sync = await reconnect.wait('game.sync');
  console.log(`[reconnect] 手牌=${reconnect.hand.length} 当前墩已出=${sync.data.plays.length}`);
  reconnect.close();

  for (const player of players) player.close();
  console.log('\n冒烟通过 ✅');
  process.exit(0);
}

main().catch((error) => {
  console.error('\n冒烟失败 ❌', error);
  process.exit(1);
});