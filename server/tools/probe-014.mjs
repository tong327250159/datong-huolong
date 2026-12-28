// 0.14.0 公网探针：验证登录重试链路、10 张公共牌桌、4 人实时连麦（PCM 中继）
import { WebSocket } from 'ws';

const URL = 'wss://123.57.244.99:8080';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function connect(name) {
  const ws = new WebSocket(URL, { rejectUnauthorized: false, handshakeTimeout: 8000 });
  let seq = 0;
  const messages = [];
  const waiters = [];
  ws.on('message', (raw) => {
    let frame;
    try {
      frame = JSON.parse(raw.toString());
    } catch {
      return;
    }
    messages.push(frame);
    for (const w of [...waiters]) {
      if (w.match(frame)) {
        waiters.splice(waiters.indexOf(w), 1);
        w.resolve(frame);
      }
    }
  });
  const opened = new Promise((resolve, reject) => {
    ws.once('open', resolve);
    ws.once('error', reject);
  });
  function send(type, data = {}) {
    seq += 1;
    ws.send(JSON.stringify({ v: 1, type, seq, ts: Date.now(), data }));
  }
  function waitFor(type, pred = () => true, timeoutMs = 8000) {
    const match = (f) => f.type === type && pred(f);
    const existing = messages.find(match);
    if (existing) return Promise.resolve(existing);
    return new Promise((resolve, reject) => {
      const w = { match, resolve };
      waiters.push(w);
      setTimeout(() => {
        const i = waiters.indexOf(w);
        if (i >= 0) waiters.splice(i, 1);
        reject(new Error(`${name}: timeout waiting ${type}`));
      }, timeoutMs);
    });
  }
  return { name, ws, messages, opened, send, waitFor };
}

const results = [];
function check(label, cond, detail = '') {
  results.push({ label, ok: !!cond, detail });
  console.log(`${cond ? 'PASS' : 'FAIL'} ${label}${detail ? ' :: ' + detail : ''}`);
  if (!cond) throw new Error(`probe failed: ${label} ${detail}`);
}

const a = connect('A');
await a.opened;
a.send('hello', { protocolVersion: 1, clientVersion: 'android-0.24.0', sessionToken: 'expired-bogus-token' });
const err = await a.waitFor('error');
check('旧/无效 sessionToken 返回 ERR_SESSION', err.data?.code === 'ERR_SESSION', JSON.stringify(err.data));
a.send('hello', { protocolVersion: 1, clientVersion: 'android-0.24.0' });
const helloA = await a.waitFor('hello.ok');
check('清掉旧 token 后同连接重发 hello 成功', !!helloA.data?.playerId);

a.send('room.publicList');
const list1 = await a.waitFor('lobby.publicRooms');
const rooms = list1.data?.rooms ?? [];
check('公共牌桌列表 10 张', rooms.length === 10, `len=${rooms.length}`);
check('首张为「自由牌桌 1」且可加入', rooms[0]?.name === '自由牌桌 1' && rooms[0]?.joinable === true && rooms[0]?.occupied === 0, JSON.stringify(rooms[0]));
const code = rooms[0].roomCode;
check('公共房号前缀 PUBT', String(code).startsWith('PUBT'), code);

a.send('room.joinPublic', { roomCode: code, nickname: '探针甲' });
const sessA = await a.waitFor('session.issued');
const stateA = await a.waitFor('room.state');
check('A 免密码加入公共房并拿到会话', sessA.data?.roomCode === code && stateA.data?.public === true, `seat=${sessA.data?.seat} public=${stateA.data?.public} name=${stateA.data?.publicName}`);

const b = connect('B');
await b.opened;
b.send('hello', { protocolVersion: 1, clientVersion: 'android-0.24.0' });
await b.waitFor('hello.ok');
b.send('room.joinPublic', { roomCode: code, nickname: '探针乙' });
const sessB = await b.waitFor('session.issued');
await b.waitFor('room.state');
check('B 加入同一公共房不同座位', sessA.data?.seat !== sessB.data?.seat, `A=${sessA.data?.seat} B=${sessB.data?.seat}`);

a.send('voice.live.join');
const liveA = await a.waitFor('room.state', (f) => Array.isArray(f.data?.liveSeats) && f.data.liveSeats.includes(0));
check('A 加入实时连麦，liveSeats=[0]', JSON.stringify(liveA.data.liveSeats) === '[0]', JSON.stringify(liveA.data.liveSeats));

b.send('voice.live.join');
const liveAB = await b.waitFor('room.state', (f) => Array.isArray(f.data?.liveSeats) && f.data.liveSeats.length === 2);
check('B 加入后 liveSeats=[0,1]', JSON.stringify(liveAB.data.liveSeats) === '[0,1]', JSON.stringify(liveAB.data.liveSeats));

const pcm = Buffer.alloc(640, 0x11).toString('base64');
const beforeA = a.messages.length;
a.send('voice.live.frame', { pcm });
const relayed = await b.waitFor('voice.live.frame');
check('实时连麦 PCM 帧中继给同桌他人', relayed.data?.seat === 0 && relayed.data?.pcm === pcm && relayed.data?.nick === '探针甲', `seat=${relayed.data?.seat} nick=${relayed.data?.nick} bytes=640`);
await sleep(400);
const echoed = a.messages.slice(beforeA).filter((f) => f.type === 'voice.live.frame');
check('发送者不回放自己的连麦帧', echoed.length === 0, `echoed=${echoed.length}`);

b.send('voice.live.leave');
const leftB = await a.waitFor('room.state', (f) => Array.isArray(f.data?.liveSeats) && f.data.liveSeats.length === 1);
check('B 退出连麦后 liveSeats=[0]', JSON.stringify(leftB.data.liveSeats) === '[0]', JSON.stringify(leftB.data.liveSeats));

// 公共房不可解散
a.messages.length = 0;
a.send('room.dissolve');
const dissolveErr = await a.waitFor('error');
check('公共房不可解散', dissolveErr.data?.code === 'ERR_ROOM_STATE', JSON.stringify(dissolveErr.data));

a.send('room.leave');
b.send('room.leave');
await sleep(700);
a.send('room.publicList');
const list2 = await a.waitFor('lobby.publicRooms', (f) => f !== list1);
const firstAfter = (list2.data?.rooms ?? []).find((r) => r.roomCode === code);
check('两人离开后公共桌自动复位空闲', firstAfter?.occupied === 0 && firstAfter?.joinable === true && firstAfter?.phase === 'WAITING', JSON.stringify(firstAfter));

a.ws.close();
b.ws.close();
await sleep(300);
console.log(`ALL ${results.length} CHECKS PASSED`);
process.exit(0);