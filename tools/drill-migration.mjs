#!/usr/bin/env node
/**
 * 阶段 6 迁移演练（本机 Node 等价演练，不需要 Docker / bash / 云服务器）：
 *
 *   A 机（部署产物拷贝 + 自签证书 + wss）
 *     → 4 个机器人建房开局、亮主、埋底、扣王、打 6 墩
 *     → 服务不停机做在线备份（db-backup backup）
 *     → 停 A
 *   B 机（另一份部署产物拷贝 + 同一套证书 + 备份恢复出来的 DB + 另一个端口）
 *     → 原 4 个 token 重连：座位/手牌/墩数一一对上
 *     → 接着把本局打完 → game.settled 结算
 *
 * 用法（仓库根目录）：
 *   node scripts/drill-migration.mjs [--work DIR] [--tricks 6] [--report FILE]
 *
 * 产出：<work>/report.json（machine-readable）、<work>/drill.log、A/B 各自 server.log
 * 默认 work = docs/screens/stage6/drill
 */
import { execFileSync, spawn } from 'node:child_process';
import { createHash, X509Certificate } from 'node:crypto';
import {
  closeSync,
  copyFileSync,
  cpSync,
  existsSync,
  mkdirSync,
  openSync,
  readFileSync,
  rmSync,
  symlinkSync,
  writeFileSync,
} from 'node:fs';
import https from 'node:https';
import { createRequire } from 'node:module';
import net from 'node:net';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..');
const SERVER_DIR = path.join(REPO_ROOT, 'server');
const requireFromServer = createRequire(path.join(SERVER_DIR, 'package.json'));
const { WebSocket } = requireFromServer('ws');

// ------------------------------------------------------------------ 参数

function parseArgs(argv) {
  const opts = {
    work: path.join(REPO_ROOT, 'docs', 'screens', 'stage6', 'drill'),
    tricks: 6,
    report: '',
  };
  for (let i = 0; i < argv.length; i += 1) {
    const a = argv[i];
    if (a === '--work') opts.work = path.resolve(argv[++i]);
    else if (a === '--tricks') opts.tricks = Number.parseInt(argv[++i], 10);
    else if (a === '--report') opts.report = path.resolve(argv[++i]);
    else if (a === '-h' || a === '--help') {
      console.log('用法: node scripts/drill-migration.mjs [--work DIR] [--tricks 6] [--report FILE]');
      process.exit(0);
    } else throw new Error(`未知参数：${a}`);
  }
  if (!Number.isInteger(opts.tricks) || opts.tricks < 1 || opts.tricks > 30) throw new Error('--tricks 取值 1..30');
  if (!opts.report) opts.report = path.join(opts.work, 'report.json');
  return opts;
}

const OPTS = parseArgs(process.argv.slice(2));
const WORK = OPTS.work;
const LOG_LINES = [];

function log(msg) {
  const line = `[${new Date().toISOString().slice(11, 23)}] ${msg}`;
  console.log(line);
  LOG_LINES.push(line);
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function waitUntil(label, pred, timeoutMs = 10000, intervalMs = 25) {
  const deadline = Date.now() + timeoutMs;
  for (;;) {
    if (pred()) return;
    if (Date.now() > deadline) throw new Error(`等待超时：${label}`);
    await sleep(intervalMs);
  }
}

// ------------------------------------------------------------------ 网络小工具

function freePort() {
  return new Promise((resolve, reject) => {
    const s = net.createServer();
    s.once('error', reject);
    s.listen(0, '127.0.0.1', () => {
      const { port } = s.address();
      s.close(() => resolve(port));
    });
  });
}

function healthz(port) {
  return new Promise((resolve, reject) => {
    const req = https.get(
      { host: '127.0.0.1', port, path: '/healthz', rejectUnauthorized: false, timeout: 2000 },
      (res) => {
        let body = '';
        res.setEncoding('utf8');
        res.on('data', (c) => (body += c));
        res.on('end', () => {
          try {
            resolve({ status: res.statusCode, json: JSON.parse(body) });
          } catch {
            reject(new Error(`healthz 返回非 JSON：${body}`));
          }
        });
      },
    );
    req.on('timeout', () => req.destroy(new Error('healthz timeout')));
    req.on('error', reject);
  });
}

async function waitHealth(port, timeoutMs = 20000) {
  const deadline = Date.now() + timeoutMs;
  let lastErr;
  while (Date.now() < deadline) {
    try {
      const r = await healthz(port);
      if (r.status === 200 && r.json?.ok === true) return r;
      lastErr = new Error(`status=${r.status}`);
    } catch (e) {
      lastErr = e;
    }
    await sleep(150);
  }
  throw new Error(`healthz 等待超时：${lastErr?.message}`);
}

/** 从叶子证书取 SPKI DER → sha256/<base64>，与 CertPin.kt / pin.txt 同口径 */
function spkiPinOfCertDer(der) {
  const x = new X509Certificate(der);
  const spki = x.publicKey.export({ type: 'spki', format: 'der' });
  return 'sha256/' + createHash('sha256').update(spki).digest('base64');
}

/** tls 的 checkServerIdentity：只比 SPKI 指纹（等价 Android 端 PinTrustManager） */
function pinCheck(expectedPin) {
  return (_host, cert) => {
    const actual = spkiPinOfCertDer(cert.raw);
    if (actual === expectedPin) return undefined;
    return new Error(`证书指纹不匹配：期望 ${expectedPin}，实际 ${actual}`);
  };
}

/** 用 pin 去探一次 /healthz；返回 {ok,status?,error?} */
function pinProbe(port, expectedPin, caPem) {
  return new Promise((resolve) => {
    const req = https.get(
      { host: '127.0.0.1', port, path: '/healthz', ca: caPem, checkServerIdentity: pinCheck(expectedPin), timeout: 3000 },
      (res) => {
        res.resume();
        resolve({ ok: true, status: res.statusCode });
      },
    );
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', (e) => resolve({ ok: false, error: e.message }));
  });
}

// ------------------------------------------------------------------ 部署产物 / 进程

/** 模拟「新机只拿到部署产物」：dist + config + package.json，node_modules 用目录联接指到本机已装好的那份 */
function deployCopy(appDir) {
  rmSync(appDir, { recursive: true, force: true });
  mkdirSync(appDir, { recursive: true });
  cpSync(path.join(SERVER_DIR, 'dist'), path.join(appDir, 'dist'), { recursive: true });
  cpSync(path.join(SERVER_DIR, 'config'), path.join(appDir, 'config'), { recursive: true });
  copyFileSync(path.join(SERVER_DIR, 'package.json'), path.join(appDir, 'package.json'));
  symlinkSync(path.join(SERVER_DIR, 'node_modules'), path.join(appDir, 'node_modules'), 'junction');
}

function startServer(label, appDir, port, opts) {
  const fd = openSync(opts.logFile, 'w');
  const child = spawn(process.execPath, [path.join(appDir, 'dist', 'index.js')], {
    cwd: appDir,
    env: {
      ...process.env,
      PORT: String(port),
      HOST: '127.0.0.1',
      DB_PATH: opts.dbPath,
      TLS_CERT_FILE: opts.certFile,
      TLS_KEY_FILE: opts.keyFile,
      LOG_LEVEL: 'info',
      ALLOW_DEV_COMMANDS: '0',
    },
    stdio: ['ignore', fd, fd],
    windowsHide: true,
  });
  closeSync(fd);
  const exited = new Promise((resolve) => child.once('exit', (code, signal) => resolve({ code, signal })));
  log(`[${label}] 起服 pid=${child.pid} port=${port} db=${opts.dbPath}`);
  return { label, child, port, pid: child.pid, exited, logFile: opts.logFile };
}

async function stopServer(srv) {
  if (srv.child.exitCode !== null) return srv.exited;
  try {
    srv.child.kill('SIGTERM');
  } catch {
    /* 已退出 */
  }
  const hard = setTimeout(() => {
    try {
      srv.child.kill('SIGKILL');
    } catch {
      /* ignore */
    }
  }, 3000);
  const r = await srv.exited;
  clearTimeout(hard);
  log(`[${srv.label}] 已停止 exit=${JSON.stringify(r)}`);
  return r;
}

function runTool(appDir, args) {
  const out = execFileSync(process.execPath, [path.join(appDir, 'dist', 'tools', 'db-backup.js'), ...args], {
    cwd: appDir,
    encoding: 'utf8',
    windowsHide: true,
  });
  const lines = out.trim().split(/\r?\n/);
  return JSON.parse(lines[lines.length - 1]);
}

// ------------------------------------------------------------------ 机器人

const RANK_VALUE = {
  '3': 3, '4': 4, '5': 5, '6': 6, '7': 7, '8': 8, '9': 9, '10': 10,
  J: 11, Q: 12, K: 13, A: 14, '2': 15, SJ: 16, BJ: 17,
};

function isTrumpCard(card, level, trumpSuit) {
  if (card.rank === 'BJ' || card.rank === 'SJ') return true;
  if (card.rank === '2') return true;
  if (card.rank === level) return true;
  return card.suit === trumpSuit;
}

class DrillBot {
  constructor({ name, url, pin, caPem, playDelayMs = 25, pauseAt = Infinity, autoPlay = true }) {
    this.name = name;
    this.url = url;
    this.pin = pin;
    this.playDelayMs = playDelayMs;
    this.pauseAt = pauseAt;
    this.autoPlay = autoPlay;
    this.seq = 0;
    this.inbox = [];
    this.waiters = [];
    this.hand = [];
    this.seat = undefined;
    this.token = undefined;
    this.roomCode = undefined;
    this.level = '3';
    this.trumpSuit = null;
    this.dealerSeat = undefined;
    this.roundNo = 0;
    this.phase = '';
    this.lastState = undefined;
    this.lastTurnKey = '';
    this.declaredAttempt = -1;
    this.buriedRound = -1;
    this.kouwangRound = -1;
    this.trickEnds = 0;
    this.lastTrickEnd = undefined;
    this.settled = undefined;
    this.syncInfo = undefined;
    this.abortedReason = undefined;
    this.syncedHand = undefined;
    this.paused = false;
    this.closed = false;

    this.ws = new WebSocket(url, { ca: caPem, checkServerIdentity: pinCheck(pin), handshakeTimeout: 8000 });
    this.ws.on('message', (raw) => this.onFrame(raw));
    this.ws.on('error', (e) => log(`[${name}] ws error: ${e.message}`));
    this.ws.on('close', (code) => {
      this.closed = true;
      log(`[${name}] 连接关闭 code=${code}`);
    });
    this.opened = new Promise((resolve, reject) => {
      this.ws.once('open', resolve);
      this.ws.once('error', reject);
    });
  }

  send(type, data) {
    this.seq += 1;
    this.ws.send(JSON.stringify({ v: 1, type, seq: this.seq, ts: Date.now(), data }));
  }

  close() {
    try {
      this.ws.close();
    } catch {
      /* ignore */
    }
  }

  waitFor(type, pred = () => true, timeoutMs = 8000) {
    const idx = this.inbox.findIndex((f) => f.type === type && pred(f));
    if (idx >= 0) return Promise.resolve(this.inbox.splice(idx, 1)[0]);
    return new Promise((resolve, reject) => {
      let timer;
      const waiter = {
        type,
        pred,
        resolve: (f) => {
          clearTimeout(timer);
          resolve(f);
        },
      };
      this.waiters.push(waiter);
      timer = setTimeout(() => {
        const i = this.waiters.indexOf(waiter);
        if (i >= 0) this.waiters.splice(i, 1);
        reject(new Error(`${this.name}: 等待 ${type} 超时（${timeoutMs}ms）`));
      }, timeoutMs);
    });
  }

  onFrame(raw) {
    let frame;
    try {
      frame = JSON.parse(raw.toString());
    } catch {
      return;
    }
    const d = frame.data ?? {};
    try {
      this.applyFrame(frame.type, d);
    } catch (e) {
      log(`[${this.name}] 帧处理异常 ${frame.type}: ${e.message}`);
    }
    const wi = this.waiters.findIndex((w) => w.type === frame.type && w.pred(frame));
    if (wi >= 0) {
      const w = this.waiters.splice(wi, 1)[0];
      w.resolve(frame);
      return;
    }
    this.inbox.push(frame);
    if (this.inbox.length > 300) this.inbox.shift();
  }

  applyFrame(type, d) {
    switch (type) {
      case 'session.issued':
        this.seat = d.seat;
        this.token = d.token;
        this.roomCode = d.roomCode ?? this.roomCode;
        break;
      case 'room.state': {
        this.lastState = d;
        this.phase = d.phase;
        this.roundNo = d.game?.roundNo ?? this.roundNo;
        if (d.phase === 'KOUWANG' && this.kouwangRound !== this.roundNo) {
          this.kouwangRound = this.roundNo;
          log(`[${this.name}] S${this.seat} 扣王窗口 → 不扣`);
          this.send('game.zhaixing.skip', {});
        }
        if (d.phase === 'BURY') this.scheduleBuryIfDealer();
        break;
      }
      case 'game.dealt':
        this.hand = d.hand ?? [];
        if (d.level) this.level = d.level;
        if (d.trumpSuit !== undefined) this.trumpSuit = d.trumpSuit;
        if (d.dealerSeat !== undefined) this.dealerSeat = d.dealerSeat;
        if (d.reason === 'sync') this.syncedHand = this.hand;
        // 注意顺序：服务端先广播 room.state(BURY) 再单独给庄家补发 45 张的 game.dealt，
        // 所以「手牌到 45 张」这一刻也要检查一次是否该埋底
        this.scheduleBuryIfDealer();
        break;
      case 'game.trumpDecided':
        this.trumpSuit = d.trumpSuit;
        this.dealerSeat = d.dealerSeat;
        break;
      case 'game.redeal':
        this.declaredAttempt = -1;
        break;
      case 'game.played':
        if (d.seat === this.seat) {
          const ids = new Set((d.cards ?? []).map((c) => (typeof c === 'string' ? c : c.id)));
          this.hand = this.hand.filter((c) => !ids.has(c.id));
        }
        break;
      case 'game.turn':
        if (d.seat === this.seat) {
          this.maybePlay({ trickIndex: d.trickIndex, leadSuit: d.leadSuit ?? null, leadCount: d.leadCount ?? null });
        }
        break;
      case 'game.trickEnd':
        this.lastTrickEnd = d;
        this.trickEnds = Math.max(this.trickEnds, d.trickIndex ?? 0);
        if (this.trickEnds >= this.pauseAt) this.paused = true;
        break;
      case 'game.sync':
        this.syncInfo = d;
        if (d.phase === 'PLAYING' && d.currentSeat === this.seat) {
          this.maybePlay({ trickIndex: d.trickIndex, leadSuit: d.leadSuit ?? null, leadCount: d.leadCount ?? null });
        }
        break;
      case 'game.settled':
        this.settled = d;
        break;
      case 'game.aborted':
        this.abortedReason = d.reason;
        break;
      case 'error':
        log(`[${this.name}] !! 服务端错误 ${JSON.stringify(d)}`);
        break;
      default:
        break;
    }
  }

  // ---------------------------------------------------------- 出牌策略（只出单张，跟牌用最小合法牌）

  costOf(card) {
    let v = RANK_VALUE[card.rank] ?? 0;
    if (card.rank === '5') v += 20;
    if (card.rank === '10' || card.rank === 'K') v += 25;
    if (isTrumpCard(card, this.level, this.trumpSuit)) v += 60;
    return v;
  }

  declareNow() {
    const attempt = this.lastState?.phase === 'DECLARE' ? 1 : 0;
    const bj = this.hand.find((c) => c.rank === 'BJ');
    if (!bj) return false;
    if (this.declaredAttempt === attempt && attempt !== 0) return false;
    this.declaredAttempt = attempt;
    log(`[${this.name}] S${this.seat} 亮主：1 张大王 ${bj.id}`);
    this.send('game.declare', { cardId: bj.id });
    return true;
  }

  scheduleBuryIfDealer() {
    if (this.phase !== 'BURY' || this.dealerSeat !== this.seat) return;
    if (this.buriedRound === this.roundNo || this.hand.length !== 45 || this.buryTimer) return;
    this.buryTimer = setTimeout(() => {
      this.buryTimer = null;
      try {
        this.bury();
      } catch (e) {
        log(`[${this.name}] 埋底失败 ${e.message}`);
      }
    }, 30);
  }

  bury() {
    if (this.buriedRound === this.roundNo || this.hand.length !== 45) return;
    const picked = [...this.hand]
      .filter((c) => c.rank !== 'BJ')
      .sort((a, b) => this.costOf(a) - this.costOf(b))
      .slice(0, 6);
    if (picked.length !== 6) return;
    this.buriedRound = this.roundNo;
    log(`[${this.name}] S${this.seat} 埋底 ${picked.map((c) => c.id).join(',')}`);
    this.send('game.bury', { cards: picked.map((c) => c.id) });
  }

  maybePlay({ trickIndex, leadSuit, leadCount }) {
    if (!this.autoPlay || this.paused || this.closed) return;
    const key = String(trickIndex);
    if (this.lastTurnKey === key) return;
    this.lastTurnKey = key;
    setTimeout(() => {
      try {
        this.playNow(leadSuit, leadCount);
      } catch (e) {
        log(`[${this.name}] 出牌异常 ${e.message}`);
      }
    }, this.playDelayMs);
  }

  playNow(leadSuit, leadCount) {
    if (this.closed || this.hand.length === 0) return;
    if (leadSuit == null) {
      const pick = [...this.hand].sort((a, b) => this.costOf(a) - this.costOf(b))[0];
      if (!pick) return;
      this.send('game.play', { cards: [pick.id] });
      return;
    }
    const k = leadCount ?? 1;
    const byCost = (a, b) => this.costOf(a) - this.costOf(b);
    let chosen = [];
    if (leadSuit === 'TRUMP') {
      const trumps = this.hand.filter((c) => isTrumpCard(c, this.level, this.trumpSuit)).sort(byCost);
      if (trumps.length >= k) chosen = trumps.slice(0, k);
      else {
        chosen = [...trumps];
        const rest = this.hand.filter((c) => !isTrumpCard(c, this.level, this.trumpSuit)).sort(byCost);
        chosen.push(...rest.slice(0, k - chosen.length));
      }
    } else {
      const suitCards = this.hand
        .filter((c) => !isTrumpCard(c, this.level, this.trumpSuit) && c.suit === leadSuit)
        .sort(byCost);
      if (suitCards.length >= k) chosen = suitCards.slice(0, k);
      else if (suitCards.length > 0) {
        chosen = [...suitCards];
        const rest = this.hand.filter((c) => !suitCards.includes(c)).sort(byCost);
        chosen.push(...rest.slice(0, k - chosen.length));
      } else {
        const rest = this.hand.filter((c) => !isTrumpCard(c, this.level, this.trumpSuit)).sort(byCost);
        const all = [...rest, ...[...this.hand].sort(byCost)];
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
    this.send('game.play', { cards: chosen.map((c) => c.id) });
  }
}

// ------------------------------------------------------------------ 主流程

const report = {
  drill: 'stage6-migration',
  startedAt: new Date().toISOString(),
  ok: false,
  env: { node: process.version, platform: process.platform, work: WORK },
  steps: [],
  artifacts: {},
  result: {},
};

async function step(name, fn) {
  const t0 = Date.now();
  log(`=== ${name}`);
  const out = await fn();
  const ms = Date.now() - t0;
  report.steps.push({ name, ok: true, ms });
  log(`=== ${name} ✓（${ms}ms）`);
  return out;
}

const PASSWORD = 'drill-pass-5678';
const BOT_NAMES = ['演练1', '演练2', '演练3', '演练4'];
let serverA;
let serverB;
let clients = [];

async function main() {
  rmSync(WORK, { recursive: true, force: true });
  const A = { app: path.join(WORK, 'A', 'server'), data: path.join(WORK, 'A', 'data'), certs: path.join(WORK, 'A', 'certs'), backups: path.join(WORK, 'A', 'backups') };
  const B = { app: path.join(WORK, 'B', 'server'), data: path.join(WORK, 'B', 'data'), certs: path.join(WORK, 'B', 'certs') };
  for (const d of [A.data, A.backups, B.data]) mkdirSync(d, { recursive: true });

  // ---------- 0. 前置检查
  await step('0. 前置检查（server/dist 与 node_modules 就绪）', async () => {
    for (const f of ['dist/index.js', 'dist/tools/selfcert.js', 'dist/tools/db-backup.js', 'node_modules/ws/package.json']) {
      if (!existsSync(path.join(SERVER_DIR, f))) throw new Error(`缺少 ${f}（先在 server/ 里 npm run build）`);
    }
  });

  // ---------- 1. A 机：部署产物拷贝 + 自签证书
  await step('1. A 机部署拷贝 + 生成自签证书（selfcert.js）', async () => {
    deployCopy(A.app);
    const out = execFileSync(
      process.execPath,
      [path.join(A.app, 'dist', 'tools', 'selfcert.js'), '--out', A.certs, '--san', 'IP:127.0.0.1,IP:10.0.2.2,DNS:localhost', '--days', '3650', '--cn', 'datong-huolong'],
      { cwd: A.app, encoding: 'utf8', windowsHide: true },
    );
    const pin = readFileSync(path.join(A.certs, 'pin.txt'), 'utf8').trim();
    const certPem = readFileSync(path.join(A.certs, 'server.crt'), 'utf8');
    // 复核：证书里算出来的 pin 与 pin.txt 一致
    const certDer = new X509Certificate(certPem).raw;
    const pinFromCert = spkiPinOfCertDer(certDer);
    if (pinFromCert !== pin) throw new Error(`pin.txt 与证书不符：${pin} vs ${pinFromCert}`);
    report.artifacts.pin = pin;
    report.artifacts.certSha256 = createHash('sha256').update(certPem).digest('hex');
    report.artifacts.selfcertStdout = out.trim().split(/\r?\n/).slice(-2).join(' | ');
    log(`pin=${pin}`);
    log(`certSha256=${report.artifacts.certSha256}`);
    // 证书随部署迁移到 B（不重新生成）
    cpSync(A.certs, B.certs, { recursive: true });
  });

  const pin = report.artifacts.pin;
  const caPem = readFileSync(path.join(A.certs, 'server.crt'), 'utf8');
  const portA = await freePort();
  const portB = await freePort();
  report.result.portA = portA;
  report.result.portB = portB;

  // ---------- 2. 起 A（wss）
  serverA = await step('2. A 机起服（wss + 自签证书）并等 /healthz', async () => {
    const srv = startServer('A', A.app, portA, {
      dbPath: path.join(A.data, 'huolong.db'),
      certFile: path.join(A.certs, 'server.crt'),
      keyFile: path.join(A.certs, 'server.key'),
      logFile: path.join(WORK, 'A', 'server.log'),
    });
    const h = await waitHealth(portA);
    log(`A /healthz -> ${JSON.stringify(h.json)}`);
    if (h.json.tls !== true) throw new Error('healthz 未报告 tls=true');
    report.result.healthA = h.json;
    return srv;
  });

  // ---------- 3. 指纹 pin 正/反向验证（Node 侧同口径）
  await step('3. wss 指纹验证：正确 pin 放行 / 错误 pin 拒绝', async () => {
    const good = await pinProbe(portA, pin, caPem);
    const bad = await pinProbe(portA, 'sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=', caPem);
    log(`正确 pin -> ${JSON.stringify(good)}`);
    log(`错误 pin -> ${JSON.stringify(bad)}`);
    if (!good.ok) throw new Error('正确 pin 应放行');
    if (bad.ok) throw new Error('错误 pin 不应放行');
    report.result.pinProbe = { correct: good, wrong: bad };
  });

  // ---------- 4. 4 机器人开局，打到第 N 墩
  const urlA = `wss://127.0.0.1:${portA}`;
  const botsA = BOT_NAMES.map((name, i) => new DrillBot({ name: `${name}#A`, url: urlA, pin, caPem, playDelayMs: 25, pauseAt: OPTS.tricks }));
  clients = botsA;

  let snapshot;
  await step(`4. 4 机器人连 A 建房开局：亮主 → 埋底 → 扣王 → 打 ${OPTS.tricks} 墩`, async () => {
    for (const b of botsA) await b.opened;
    for (const b of botsA) b.send('hello', { protocolVersion: 1, clientVersion: 'drill-1' });
    for (const b of botsA) await b.waitFor('hello.ok');

    botsA[0].send('room.create', { nickname: BOT_NAMES[0], password: PASSWORD });
    await botsA[0].waitFor('session.issued');
    const roomCode = botsA[0].roomCode;
    report.result.roomCode = roomCode;
    log(`房间码 ${roomCode}`);
    await waitUntil('房主收到 room.state', () => botsA[0].lastState?.seats?.filter((s) => s.occupied).length === 1);

    for (let i = 1; i < 4; i += 1) {
      botsA[i].send('room.join', { roomCode, password: PASSWORD, nickname: BOT_NAMES[i] });
      await botsA[i].waitFor('session.issued');
      await waitUntil(`第 ${i + 1} 人入座`, () => botsA[0].lastState?.seats?.filter((s) => s.occupied).length === i + 1);
    }
    for (const b of botsA) b.send('room.ready', { ready: true });
    await waitUntil('四人已准备', () => (botsA[0].lastState?.seats ?? []).filter((s) => s.occupied).every((s) => s.ready));
    botsA[0].send('room.start', {});

    // 等发牌完成（每人 39 张 + DECLARE），挑一个拿大王的人亮主（只剩他有大王时无需反主）
    await waitUntil('进入 DECLARE 且四人各 39 张', () => botsA[0].lastState?.phase === 'DECLARE' && botsA.every((b) => b.hand.length === 39), 15000);
    const declarer = [...botsA].filter((b) => b.hand.some((c) => c.rank === 'BJ')).sort((a, b) => a.seat - b.seat)[0];
    if (!declarer) throw new Error('四家都没有大王');
    declarer.declareNow();
    const declared = await botsA[0].waitFor('game.declared');
    log(`亮主：S${declared.data.seat}（${declared.data.bigJokerCount} 张大王）`);
    const decided = await botsA[0].waitFor('game.trumpDecided', () => true, 25000);
    log(`定主：${JSON.stringify(decided.data)}`);
    report.result.trump = decided.data;

    const dealerBot = botsA.find((b) => b.seat === decided.data.dealerSeat);
    await waitUntil('庄家收底 45 张', () => dealerBot.hand.length === 45, 8000);
    // 扣王窗口很短（4 家收到 KOUWANG 后立即 skip，服务端马上转 PLAYING），所以直接等 PLAYING
    await waitUntil('进入 PLAYING（埋底 → 扣王 → 出牌）', () => botsA[0].lastState?.phase === 'PLAYING', 20000);
    await waitUntil(`打完 ${OPTS.tricks} 墩并暂停`, () => botsA.every((b) => b.trickEnds >= OPTS.tricks && b.paused), 60000);
    await sleep(120); // 让最后一墩的广播帧落地

    const st = botsA[0].lastState;
    const te = botsA[0].lastTrickEnd;
    snapshot = {
      seats: botsA.map((b) => ({ seat: b.seat, nickname: b.name, handCount: b.hand.length, handIds: b.hand.map((c) => c.id).sort() })),
      // 注：room.state 只在阶段切换时广播，墩内分数/墩数取 game.trickEnd 帧里的权威值
      state: {
        phase: st.phase,
        roundNo: st.game.roundNo,
        trickIndex: te.trickIndex,
        dealerSeat: st.game.dealerSeat,
        trumpSuit: st.game.trumpSuit,
        level: st.game.level,
        xianPoints: te.xianTotal,
        dealerPoints: te.dealerTotal,
      },
    };
    log(`暂停快照：${JSON.stringify(snapshot.state)}`);
    report.result.beforeStop = snapshot;
    // 手牌张数守恒：39*4 - 4*N
    const expectEach = 39 - OPTS.tricks;
    for (const s of snapshot.seats) if (s.handCount !== expectEach) throw new Error(`S${s.seat} 手牌 ${s.handCount}，应为 ${expectEach}`);
  });

  // ---------- 5. 在线备份
  let backupFile;
  await step('5. A 在线热备（db-backup backup，服务不停）', async () => {
    backupFile = path.join(A.backups, 'huolong-drill.db');
    const res = runTool(A.app, ['backup', path.join(A.data, 'huolong.db'), backupFile]);
    log(`backup -> ${JSON.stringify(res.verify)}`);
    if (!res.ok || !res.verify?.ok) throw new Error('备份校验失败');
    if (res.verify.rooms < 1 || res.verify.sessions < 4) throw new Error(`备份里 rooms=${res.verify.rooms} sessions=${res.verify.sessions}，缺数据`);
    report.artifacts.backup = { file: backupFile, sizeBytes: res.verify.sizeBytes, verify: res.verify, sha256: createHash('sha256').update(readFileSync(backupFile)).digest('hex') };
  });

  // ---------- 6. 停 A
  await step('6. 停 A（模拟 A 机下线）', async () => {
    const r = await stopServer(serverA);
    report.result.exitA = r;
    for (const b of botsA) b.close();
    let down = false;
    for (let i = 0; i < 40 && !down; i += 1) {
      try {
        await healthz(portA);
        await sleep(100);
      } catch {
        down = true;
      }
    }
    if (!down) throw new Error('A 停服后 /healthz 仍可达');
  });

  // ---------- 7. B 机：部署产物拷贝 + 证书 + 恢复备份
  await step('7. B 机部署拷贝 + 证书 + 恢复备份（db-backup verify）', async () => {
    deployCopy(B.app);
    cpSync(A.certs, B.certs, { recursive: true });
    const dbB = path.join(B.data, 'huolong.db');
    copyFileSync(backupFile, dbB);
    const v = runTool(B.app, ['verify', dbB]);
    log(`B 恢复后 verify -> ${JSON.stringify(v)}`);
    if (!v.ok) throw new Error('B 恢复后完整性校验失败');
    if (v.rooms < 1 || v.sessions < 4) throw new Error('B 恢复后 rooms/sessions 不足');
    report.artifacts.restore = { verify: v, sha256: createHash('sha256').update(readFileSync(dbB)).digest('hex') };
  });

  // ---------- 8. 起 B
  serverB = await step('8. B 机起服（wss，另一个端口）并等 /healthz（rooms 应恢复为 1）', async () => {
    const srv = startServer('B', B.app, portB, {
      dbPath: path.join(B.data, 'huolong.db'),
      certFile: path.join(B.certs, 'server.crt'),
      keyFile: path.join(B.certs, 'server.key'),
      logFile: path.join(WORK, 'B', 'server.log'),
    });
    const h = await waitHealth(portB);
    log(`B /healthz -> ${JSON.stringify(h.json)}`);
    if (h.json.tls !== true) throw new Error('B healthz 未报告 tls=true');
    if (h.json.rooms !== 1) throw new Error(`B 恢复后 rooms=${h.json.rooms}，应为 1`);
    report.result.healthB = h.json;
    return srv;
  });

  // ---------- 9. 原 token 重连
  const urlB = `wss://127.0.0.1:${portB}`;
  const botsB = BOT_NAMES.map((name, i) => new DrillBot({ name: `${name}#B`, url: urlB, pin, caPem, playDelayMs: 25, pauseAt: Infinity, autoPlay: false }));
  clients = botsB;

  // 设计口径（docs/02-状态机与可见性-v1.md）：手牌不落盘。进程重启/迁移后，进行中的一局作废
  // （给回连的人发 game.aborted{reason:'server_restart'}），房间回 WAITING，但座位、token、
  // 跨局的级别/积分/庄家/主花色都在 DB 快照里 —— 四人原 token 回房重新准备，继续打下一局。
  await step('9. 原 4 个 token 重连 B：座位 / 房间 / 跨局状态继承 + game.aborted(server_restart)', async () => {
    await Promise.all(botsB.map((b) => b.opened));
    botsA.forEach((old, i) => botsB[i].send('hello', { protocolVersion: 1, clientVersion: 'drill-1', sessionToken: old.token }));
    for (const b of botsB) await b.waitFor('hello.ok', () => true, 8000);

    const checks = [];
    let abortedNotifiedSeat = -1;
    for (let i = 0; i < 4; i += 1) {
      const b = botsB[i];
      const old = snapshot.seats[i];
      const issued = await b.waitFor('session.issued', () => true, 5000);
      if (issued.data.seat !== old.seat) throw new Error(`S${old.seat} 重连后座位变成 ${issued.data.seat}`);
      if (issued.data.roomCode !== report.result.roomCode) throw new Error('重连后 roomCode 不一致');
      const stateFrame = await b.waitFor('room.state', () => true, 5000);
      const sv = stateFrame.data;
      if (sv.mySeat !== old.seat) throw new Error('room.state.mySeat 不对');
      if (sv.phase !== 'WAITING') throw new Error(`重连后 phase=${sv.phase}，应为 WAITING（本局作废回等待）`);
      const seats = sv.seats ?? [];
      if (seats.filter((s) => s.occupied).length !== 4) throw new Error('重连后四个座位不全');
      if (!seats.every((s) => s.occupied && s.ready === false)) throw new Error('重连后 ready 应全部为 false');
      const g = sv.game;
      if (g.roundNo !== snapshot.state.roundNo) throw new Error(`跨局 roundNo ${g.roundNo} != ${snapshot.state.roundNo}`);
      if (g.trumpSuit !== snapshot.state.trumpSuit) throw new Error(`主花色未延续：${g.trumpSuit} != ${snapshot.state.trumpSuit}`);
      if (g.dealerSeat !== snapshot.state.dealerSeat) throw new Error(`庄家未延续：${g.dealerSeat} != ${snapshot.state.dealerSeat}`);
      if (g.level !== snapshot.state.level) throw new Error(`级别未延续：${g.level} != ${snapshot.state.level}`);
      if (JSON.stringify(g.levels) !== JSON.stringify(['3', '3'])) throw new Error(`levels 不对：${JSON.stringify(g.levels)}`);
      if (JSON.stringify(g.scores) !== JSON.stringify([0, 0])) throw new Error(`scores 不对：${JSON.stringify(g.scores)}`);
      // 手牌不落盘：作废的那一局不应再补发 game.dealt(sync) / game.sync，也不该带手牌量
      await sleep(200);
      if (b.syncedHand !== undefined || b.syncInfo !== undefined) throw new Error(`S${old.seat} 收到了作废局的 sync 帧（不应发生）`);
      if (g.myHandCount !== 0 || g.handCounts.some((n) => n !== 0)) throw new Error('WAITING 状态不应带手牌张数');
      // game.aborted 是一次性提示（abortNotice 只发给第一个回连的人）
      if (b.abortedReason !== undefined) {
        if (b.abortedReason !== 'server_restart') throw new Error(`game.aborted reason=${b.abortedReason}`);
        abortedNotifiedSeat = old.seat;
      }
      checks.push({
        seat: old.seat,
        seatResumed: true,
        roomCode: issued.data.roomCode,
        abortedNotified: b.abortedReason === 'server_restart',
        phaseAfterRestore: sv.phase,
        game: {
          roundNo: g.roundNo,
          level: g.level,
          levels: g.levels,
          trumpSuit: g.trumpSuit,
          dealerSeat: g.dealerSeat,
          scores: g.scores,
        },
      });
      log(`S${old.seat} 重连 ✓ 同座同房；phase=${sv.phase} roundNo=${g.roundNo} level=${g.level} trumpSuit=${g.trumpSuit} dealerSeat=${g.dealerSeat}${b.abortedReason ? `；收到 game.aborted(${b.abortedReason})` : ''}`);
    }
    if (abortedNotifiedSeat < 0) throw new Error('没有任何人收到 game.aborted(server_restart)');
    report.result.reconnect = checks;
    report.result.abortedNotifiedSeat = abortedNotifiedSeat;
    log(`game.aborted(server_restart) 一次性提示发给了 S${abortedNotifiedSeat}`);
  });

  // ---------- 10. 同房继续对局：重新准备 → 第 2 局打满结算
  // 规则：主花色只在第一局亮主确定，之后各局沿用（match.trumpSuit 已由 DB 快照继承），
  // 所以第 2 局没有 DECLARE，发牌后直接进 BURY → KOUWANG → PLAYING。
  await step('10. 同房间继续对局：重新准备 → 第 2 局（沿用主花色，免亮主）埋底/扣王 → 打满 39 墩 → game.settled', async () => {
    for (const b of botsB) b.autoPlay = true;
    for (const b of botsB) b.send('room.ready', { ready: true });
    await waitUntil('四人已重新准备', () => (botsB[0].lastState?.seats ?? []).filter((s) => s.occupied).every((s) => s.ready), 8000);
    botsB[0].send('room.start', {});

    await waitUntil(
      '第 2 局进入 BURY（沿用主花色，无亮主阶段）',
      () => botsB[0].lastState?.phase === 'BURY' && botsB[0].lastState?.game?.roundNo === 2,
      8000,
    );
    if (botsB[0].lastState.game.trumpSuit !== snapshot.state.trumpSuit) {
      throw new Error(`第 2 局主花色 ${botsB[0].lastState.game.trumpSuit} 未沿用第 1 局的 ${snapshot.state.trumpSuit}`);
    }
    log(`第 2 局起手：phase=${botsB[0].lastState.phase} roundNo=${botsB[0].lastState.game.roundNo} dealerSeat=${botsB[0].lastState.game.dealerSeat} trumpSuit=${botsB[0].lastState.game.trumpSuit}（免亮主，沿用）`);

    await waitUntil('第 2 局进入 PLAYING（埋底 → 扣王 → 出牌）', () => botsB[0].lastState?.phase === 'PLAYING', 20000);
    await waitUntil('第 2 局结算帧 game.settled', () => botsB.every((b) => b.settled !== undefined), 180000);
    const s = botsB[0].settled;
    if (s.roundNo !== 2) throw new Error(`roundNo=${s.roundNo}，应为 2`);
    if (botsB[0].trickEnds !== 39) throw new Error(`第 2 局总墩数 ${botsB[0].trickEnds}，应为 39`);
    recordSettled(s);
  });

  report.result.afterSettle = {
    trickEnds: botsB[0].trickEnds,
    finalState: {
      phase: botsB[0].lastState?.phase,
      xianPoints: botsB[0].lastState?.game?.xianPoints,
      dealerPoints: botsB[0].lastState?.game?.dealerPoints,
    },
  };

  await step('11. 收尾：断开 4 个客户端、停 B', async () => {
    for (const b of botsB) b.close();
    const r = await stopServer(serverB);
    report.result.exitB = r;
  });

  report.ok = true;
}

function recordSettled(s) {
  report.result.settled = {
    roundNo: s.roundNo,
    xianTrick: s.xianTrick,
    dealerTrick: s.dealerTrick,
    laodi: s.laodi,
    bottomPoints: s.bottomPoints,
    bottomJokers: s.bottomJokers,
    xianFinal: s.xianFinal,
    threshold: s.threshold,
    winnerTeam: s.winnerTeam,
    upgrade: s.upgrade,
    dealerSeat: s.dealerSeat,
    levels: s.levels,
    scores: s.scores,
    scoreChanges: s.scoreChanges,
    matchOver: s.matchOver,
  };
  log(`结算：${JSON.stringify(report.result.settled)}`);
}

main()
  .catch(async (e) => {
    report.ok = false;
    report.error = e?.stack ?? String(e);
    log(`演练失败：${e?.message ?? e}`);
    try {
      for (const c of clients) c.close();
      if (serverA) await stopServer(serverA);
      if (serverB) await stopServer(serverB);
    } catch {
      /* ignore */
    }
    process.exitCode = 1;
  })
  .finally(() => {
    report.finishedAt = new Date().toISOString();
    try {
      mkdirSync(WORK, { recursive: true });
      writeFileSync(path.join(WORK, 'drill.log'), LOG_LINES.join('\n') + '\n');
      writeFileSync(OPTS.report, JSON.stringify(report, null, 2));
      console.log(`\n报告：${OPTS.report}`);
      console.log(`结论：${report.ok ? '演练通过 ✅' : '演练失败 ❌ ' + (report.error ?? '')}`);
    } catch (e) {
      console.error('写报告失败', e);
    }
  });