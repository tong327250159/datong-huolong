/**
 * 阶段 5 装机联调：3 个机器人 + 1 台模拟器上的真实 App，凑一桌打一局。
 *
 * 用法：
 *   node scripts/ui-bots.mjs
 * 环境变量：
 *   WS_URL                默认 ws://127.0.0.1:8080
 *   ROOM_PWD              默认 test1234
 *   CODE_FILE             把 6 位房间码写到这个文件，方便模拟器端输入
 *   LOG_FILE              日志落盘路径
 *   BOT_DECLARE_DELAY_MS  0（默认）= 机器人不亮主，把亮主机会留给 App；
 *                         >0 = 窗口开始后等这么久仍无人亮主，手里有大王的机器人就亮
 *   MAX_ROUNDS            打几局后停（默认 1）
 *
 * 机器人行为：能亮主时不亮（除非 BOT_DECLARE_DELAY_MS）；庄家自动埋 6 张最小的副牌；
 * 扣王一律“不扣”；出牌按最小合法牌跟（首家只出单张）。
 */
import { WebSocket } from 'ws';
import { appendFileSync, writeFileSync } from 'node:fs';

const URL = process.env.WS_URL ?? 'ws://127.0.0.1:8080';
const PASSWORD = process.env.ROOM_PWD ?? 'test1234';
const CODE_FILE = process.env.CODE_FILE ?? '';
const LOG_FILE = process.env.LOG_FILE ?? '';
const BOT_DECLARE_DELAY = Number.parseInt(process.env.BOT_DECLARE_DELAY_MS ?? '0', 10);
const MAX_ROUNDS = Number.parseInt(process.env.MAX_ROUNDS ?? '1', 10);
const STATE_FILE = process.env.STATE_FILE ?? '';
const BOT_NAMES = ['机器人1', '机器人2', '机器人3'];

// 给 PowerShell/Node 驱动脚本看的共享状态（当前阶段 / 轮到谁 / 首家花色 / App 座位）
const shared = { phase: '', roundNo: 1, dealerSeat: 0, level: '3', trumpSuit: null, turn: null, appSeat: null, declareAttempt: 0, declaredCount: 0, declaredSeat: null };
let botsRef = [];
function flushState() {
  if (!STATE_FILE) return;
  try {
    const st = botsRef[0]?.lastState;
    if (st) {
      shared.phase = st.phase;
      shared.roundNo = st.game?.roundNo ?? st.round ?? 1;
      shared.dealerSeat = st.game?.dealerSeat ?? 0;
      shared.level = st.game?.level ?? shared.level;
      shared.trumpSuit = st.game?.trumpSuit ?? null;
      const appView = (st.seats ?? []).find((s) => s.occupied && !BOT_NAMES.includes(s.nickname));
      shared.appSeat = appView ? appView.seat : shared.appSeat;
    }
    writeFileSync(STATE_FILE, JSON.stringify(shared));
  } catch {
    /* 状态文件写失败不影响牌局 */
  }
}

const RANK_VALUE = {
  '3': 3, '4': 4, '5': 5, '6': 6, '7': 7, '8': 8, '9': 9, '10': 10,
  J: 11, Q: 12, K: 13, A: 14, '2': 15, SJ: 16, BJ: 17,
};
const LOW_ORDER = ['3', '4', '5', '6', '7', '8', '9', 'J', 'Q', '2', 'A', '10', 'K', 'SJ', 'BJ'];

function log(line) {
  const text = `[${new Date().toISOString().slice(11, 23)}] ${line}`;
  console.log(text);
  if (LOG_FILE) appendFileSync(LOG_FILE, text + '\n');
}

function isTrump(card, level, trumpSuit) {
  if (card.rank === 'BJ' || card.rank === 'SJ') return true;
  if (card.rank === '2') return true;
  if (card.rank === level) return true;
  return card.suit === trumpSuit;
}

/** 出牌成本：越小越先扔（先扔便宜副牌，不轻易给分、不轻易动主） */
function costOf(card, level, trumpSuit) {
  let v = RANK_VALUE[card.rank] ?? 0;
  if (card.rank === '5') v += 20;
  if (card.rank === '10' || card.rank === 'K') v += 25;
  if (isTrump(card, level, trumpSuit)) v += 60;
  return v;
}

function createBot(name) {
  const ws = new WebSocket(URL);
  const bot = {
    name,
    seat: undefined,
    hand: [],
    level: '3',
    trumpSuit: null,
    phase: 'WAITING',
    roundNo: 0,
    autoPlayedRound: -1,
    lastTurnKey: '',
    declaredSeen: false,
    declareTimer: null,
    kouwangSentRound: -1,
    burySentRound: -1,
    busy: false,
    lastState: undefined,
    closed: false,
  };
  let seq = 0;

  const send = (type, data) => {
    seq += 1;
    ws.send(JSON.stringify({ v: 1, type, seq, ts: Date.now(), data }));
  };
  bot.send = send;

  const ctx = () => ({ level: bot.level, trumpSuit: bot.trumpSuit });

  function leadSingle() {
    const { level, trumpSuit } = ctx();
    const sorted = [...bot.hand].sort((a, b) => costOf(a, level, trumpSuit) - costOf(b, level, trumpSuit));
    const pick = sorted[0];
    if (!pick) return;
    log(`${name}(S${bot.seat}) 首家出 ${pick.label ?? pick.id}`);
    send('game.play', { cards: [pick.id] });
  }

  function follow(leadSuit, leadCount) {
    const { level, trumpSuit } = ctx();
    const k = leadCount ?? 1;
    const byCost = (a, b) => costOf(a, level, trumpSuit) - costOf(b, level, trumpSuit);
    let chosen = [];
    if (leadSuit === 'TRUMP') {
      const trumps = bot.hand.filter((c) => isTrump(c, level, trumpSuit)).sort(byCost);
      if (trumps.length >= k) chosen = trumps.slice(0, k);
      else {
        chosen = [...trumps];
        const rest = bot.hand.filter((c) => !isTrump(c, level, trumpSuit)).sort(byCost);
        chosen.push(...rest.slice(0, k - chosen.length));
      }
    } else {
      const suitCards = bot.hand
        .filter((c) => !isTrump(c, level, trumpSuit) && c.suit === leadSuit)
        .sort(byCost);
      if (suitCards.length >= k) chosen = suitCards.slice(0, k);
      else if (suitCards.length > 0) {
        chosen = [...suitCards];
        const rest = bot.hand.filter((c) => !suitCards.includes(c)).sort(byCost);
        chosen.push(...rest.slice(0, k - chosen.length));
      } else {
        // 断门：只垫副牌，不主动毙
        const rest = bot.hand.filter((c) => !isTrump(c, level, trumpSuit)).sort(byCost);
        const all = [...rest, ...[...bot.hand].sort(byCost)];
        const seen = new Set();
        for (const c of all) {
          if (chosen.length >= k) break;
          if (seen.has(c.id)) continue;
          seen.add(c.id);
          chosen.push(c);
        }
      }
    }
    if (chosen.length !== k) return;
    log(`${name}(S${bot.seat}) 跟牌(${leadSuit}/${k}) 出 ${chosen.map((c) => c.id).join(',')}`);
    send('game.play', { cards: chosen.map((c) => c.id) });
  }

  function tryBury() {
    if (bot.burySentRound === bot.roundNo) return;
    if (bot.hand.length !== 45) return;
    const { level, trumpSuit } = ctx();
    const sorted = [...bot.hand]
      .filter((c) => c.rank !== 'BJ')
      .sort((a, b) => costOf(a, level, trumpSuit) - costOf(b, level, trumpSuit));
    const picked = sorted.slice(0, 6);
    if (picked.length !== 6) return;
    bot.burySentRound = bot.roundNo;
    log(`${name}(S${bot.seat}) 埋底 ${picked.map((c) => c.id).join(',')}`);
    send('game.bury', { cards: picked.map((c) => c.id) });
  }

  ws.on('message', (raw) => {
    let frame;
    try {
      frame = JSON.parse(raw.toString());
    } catch {
      return;
    }
    const d = frame.data ?? {};
    switch (frame.type) {
      case 'session.issued':
        bot.seat = d.seat;
        log(`${name} 入座 S${d.seat}（房主=${d.isHost ?? '?'}）`);
        break;
      case 'room.state':
        bot.lastState = d;
        bot.phase = d.phase;
        bot.roundNo = d.game?.roundNo ?? d.round ?? 0;
        if (bot === botsRef[0] && d.phase !== 'PLAYING') {
          shared.turn = null;
        }
        flushState();
        if (d.phase === 'KOUWANG' && bot.kouwangSentRound !== bot.roundNo) {
          bot.kouwangSentRound = bot.roundNo;
          log(`${name}(S${bot.seat}) 扣王窗口 -> 不扣`);
          send('game.zhaixing.skip', {});
        }
        if (d.phase === 'BURY' && d.game?.dealerSeat === bot.seat) {
          setTimeout(tryBury, 600);
        }
        break;
      case 'game.declareWindow':
        if (bot === botsRef[0]) {
          shared.declareAttempt = d.attempt ?? 0;
          shared.declaredCount = 0;
          shared.declaredSeat = null;
          flushState();
        }
        bot.declaredSeen = false;
        if (bot.declareTimer) {
          clearTimeout(bot.declareTimer);
          bot.declareTimer = null;
        }
        if (BOT_DECLARE_DELAY > 0) {
          bot.declareTimer = setTimeout(() => {
            bot.declareTimer = null;
            if (bot.declaredSeen || bot.phase !== 'DECLARE') return;
            const bj = bot.hand.filter((c) => c.rank === 'BJ');
            if (bj.length === 0) return;
            bot.declaredSeen = true;
            send('game.declare', { cardIds: [bj[0].id] });
            log(`${name}(S${bot.seat}) 机器人亮主 1 张大王`);
          }, BOT_DECLARE_DELAY);
        }
        break;
      case 'game.declared':
        bot.declaredSeen = true;
        if (bot === botsRef[0]) {
          shared.declaredCount = d.bigJokerCount ?? 0;
          shared.declaredSeat = d.seat ?? null;
          flushState();
        }
        log(`公告：S${d.seat} 亮主 ${d.bigJokerCount} 张（isCounter=${d.isCounter}）`);
        break;
      case 'game.trumpDecided':
        bot.trumpSuit = d.trumpSuit;
        log(`定主：主=${d.trumpSuit} 庄家=S${d.dealerSeat} 原因=${d.reason}`);
        break;
      case 'game.redeal':
        log(`无人亮主 -> 重新发牌（attempt=${d.attempt}）`);
        break;
      case 'game.dealt':
        bot.hand = d.hand ?? [];
        if (d.level) bot.level = d.level;
        if (d.trumpSuit !== undefined) bot.trumpSuit = d.trumpSuit;
        break;
      case 'game.buried':
        log(`S${d.seat} 埋底完成（大王 ${d.bigJokers} 张）`);
        break;
      case 'game.played': {
        // 谁出的牌都要从自己的手牌镜像里删掉（之前漏了这一步，机器人第 5 墩起就会打出已出过的牌）
        if (d.seat === bot.seat) {
          const ids = new Set((d.cards ?? []).map((c) => (typeof c === 'string' ? c : c.id)));
          bot.hand = bot.hand.filter((c) => !ids.has(c.id));
        }
        break;
      }
      case 'game.turn': {
        if (bot === botsRef[0]) {
          shared.turn = {
            seat: d.seat,
            leadSuit: d.leadSuit ?? null,
            leadCount: d.leadCount ?? null,
            leadType: d.leadType ?? null,
            trickIndex: d.trickIndex,
          };
          flushState();
        }
        if (d.seat !== bot.seat) break;
        const turnKey = `${bot.roundNo}:${d.trickIndex}`;
        if (bot.lastTurnKey === turnKey) break;
        bot.lastTurnKey = turnKey;
        setTimeout(() => {
          if (bot.hand.length === 0) return;
          if (d.leadSuit == null) leadSingle();
          else follow(d.leadSuit, d.leadCount);
        }, 250);
        break;
      }
      case 'game.settled':
        log(`第 ${d.roundNo} 局结算：闲家墩分=${d.xianTrick} 抠底=${d.laodi} 最终=${d.xianFinal} 胜方=${d.winnerTeam} 升级=${d.upgradeLevels ?? '?'} 级别=${JSON.stringify(d.levels)} 积分=${JSON.stringify(d.scores)}`);
        if ((d.roundNo ?? 0) >= MAX_ROUNDS) {
          log(`已打满 ${MAX_ROUNDS} 局，机器人收工（不关连接，继续陪坐）`);
        }
        break;
      case 'room.finished':
        log(`整场结束：${JSON.stringify(d)}`);
        break;
      case 'error':
        log(`!! 错误: ${JSON.stringify(d)}`);
        break;
      default:
        break;
    }
  });

  ws.on('close', () => {
    bot.closed = true;
    log(`${name} 连接关闭`);
  });
  ws.on('error', (e) => log(`${name} ws error: ${e.message}`));

  bot.opened = new Promise((resolve, reject) => {
    ws.once('open', resolve);
    ws.once('error', reject);
  });
  return bot;
}

async function main() {
  const bots = [createBot('机器人1'), createBot('机器人2'), createBot('机器人3')];
  botsRef = bots;
  for (const bot of bots) {
    await bot.opened;
    bot.send('hello', { protocolVersion: 1, clientVersion: 'ui-bots-1' });
  }
  await new Promise((r) => setTimeout(r, 600));

  bots[0].send('room.create', { nickname: bots[0].name, password: PASSWORD });
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('建房超时')), 8000);
    const check = () => {
      if (bots[0].seat !== undefined && bots[0].lastState?.roomCode) {
        clearTimeout(timer);
        resolve();
      } else setTimeout(check, 100);
    };
    check();
  });
  const roomCode = bots[0].lastState.roomCode;
  log(`房间已创建：${roomCode}（密码 ${PASSWORD}）`);
  if (CODE_FILE) writeFileSync(CODE_FILE, roomCode);

  for (let i = 1; i < bots.length; i += 1) {
    bots[i].send('room.join', { roomCode, password: PASSWORD, nickname: bots[i].name });
    await new Promise((r) => setTimeout(r, 300));
  }
  log('3 个机器人已入座，等 App 进房…');

  // 等 4 人齐 -> 机器人全部准备 -> 全准备 -> 房主开局
  let started = false;
  let readySent = false;
  const watcher = setInterval(() => {
    const st = bots[0].lastState;
    if (!st) return;
    const occupied = (st.seats ?? []).filter((s) => s.occupied).length;
    if (occupied === 4 && !readySent) {
      readySent = true;
      for (const bot of bots) bot.send('room.ready', { ready: true });
      log('4 人已到齐，机器人已准备');
      return;
    }
    const seats = st.seats ?? [];
    if (readySent && !started && occupied === 4 && seats.filter((s) => s.occupied).every((s) => s.ready)) {
      started = true;
      clearInterval(watcher);
      log('四人全准备 -> 房主开局');
      bots[0].send('room.start', {});
    }
  }, 250);

  // 跑租约：默认常驻，直到被杀
  process.on('SIGINT', () => {
    for (const bot of bots) bot.close?.();
    process.exit(0);
  });
  setInterval(() => {}, 1 << 30);
}

main().catch((e) => {
  log(`启动失败：${e.stack ?? e}`);
  process.exit(1);
});