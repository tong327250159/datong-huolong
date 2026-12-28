// 诊断脚本：对线上服务端走一遍「发牌过程中亮主」，打印时间线
// 用法：node scripts/probe-declare.mjs [wss://host:port]
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const require = createRequire(import.meta.url);
const WebSocket = require(join(here, '..', 'server', 'node_modules', 'ws'));

const url = process.argv[2] || 'wss://101.33.228.31:8080';
const t0 = Date.now();
const log = (...args) => console.log(`[+${String(Date.now() - t0).padStart(5)}ms]`, ...args);

const ws = new WebSocket(url, { rejectUnauthorized: false });
let seq = 0;
let roomCode = '';
let started = false;
const flags = { fillBots: false, ready: false, start: false };
let actions = 0;
let declared = false;
let dealtCount = 0;
let bjSeenAt = null;
let windowAt = null;

function send(type, data) {
  seq += 1;
  ws.send(JSON.stringify({ v: 1, type, seq, ts: Date.now(), data }));
  log('>>', type, JSON.stringify(data).slice(0, 120));
}

ws.on('open', () => {
  log('open', url);
  send('hello', { protocolVersion: 1, clientVersion: 'probe-0.0.1' });
});

ws.on('message', (raw) => {
  const env = JSON.parse(raw.toString());
  const { type, data } = env;
  if (type === 'hello.ok') {
    log('<< hello.ok');
    send('room.create', { nickname: '探测', password: 'test1234' });
    return;
  }
  if (type === 'room.state') {
    const seats = (data.seats || []).map((s) => (s.occupied ? (s.isBot ? 'B' : 'H') : '-')).join('');
    log('<< room.state', `phase=${data.phase}`, `round=${data.round}`, `seats=${seats}`, `handCounts=${JSON.stringify(data.game?.handCounts)}`, `trump=${data.game?.trumpSuit}`);
    if (roomCode === '') {
      roomCode = data.roomCode;
    }
    if (data.phase === 'FINISHED') return;
    if (data.phase === 'WAITING') {
      const n = (data.seats || []).filter((s) => s.occupied).length;
      const me = data.seats?.find((s) => s.seat === data.mySeat);
      if (n === 1 && !flags.fillBots) { flags.fillBots = true; send('room.fillBots', {}); }
      else if (n === 4 && me && !me.ready && !flags.ready) { flags.ready = true; send('room.ready', { ready: true }); }
      else if (n === 4 && me && me.ready && !flags.start) { flags.start = true; send('room.start', {}); }
    }
    return;
  }
  if (type === 'game.dealt') {
    const hand = data.hand || [];
    dealtCount += 1;
    const bj = hand.find((c) => c.rank === 'BJ');
    log('<< game.dealt', `reason=${data.reason}`, `n=${hand.length}`, `dealing=${data.dealing}`, `progress=${data.progress}`, `bj=${bj ? bj.id : '-'}`);
    if (bj && !declared && (data.dealing || hand.length < 39)) {
      declared = true;
      bjSeenAt = Date.now();
      log('   >> 发牌途中发现大王，立刻亮主', bj.id);
      send('game.declare', { cardIds: [bj.id] });
    } else if (bj && !declared) {
      log('   !! 发完才发现大王（发牌途中没出现过大王）');
    }
    return;
  }
  if (type === 'game.declareWindow') {
    windowAt = Date.now();
    log('<< game.declareWindow', JSON.stringify(data));
    return;
  }
  if (type === 'game.declared' || type === 'game.trumpDecided' || type === 'game.redeal' || type === 'game.buried' || type === 'game.bottomTaken' || type === 'room.finished' || type === 'game.settled' || type === 'error' || type === 'game.turn' || type === 'game.played' || type === 'game.trickEnd') {
    if (type === 'game.turn' || type === 'game.played') {
      log('<<', type, JSON.stringify(data).slice(0, 140));
      return;
    }
    log('<<', type, JSON.stringify(data).slice(0, 220));
    if (type === 'game.trumpDecided' || type === 'game.redeal' || type === 'room.finished' || type === 'game.settled' || type === 'error') {
      // 完成探测
      setTimeout(() => finish(0), 1500);
    }
    return;
  }
  if (type !== 'pong') log('<<', type, JSON.stringify(data).slice(0, 160));
});

ws.on('error', (e) => { log('ws error', e.message); });
ws.on('close', (c, r) => { log('close', c, r.toString()); });

const hardTimeout = setTimeout(() => {
  log('!! 超时退出', { actions, started, declared, dealtCount, windowAt, bjSeenAt });
  finish(1);
}, 30000);

function finish(code) {
  clearTimeout(hardTimeout);
  try {
    if (roomCode) send('room.dissolve', {});
  } catch {}
  setTimeout(() => { try { ws.close(); } catch {} process.exit(code); }, 400);
}