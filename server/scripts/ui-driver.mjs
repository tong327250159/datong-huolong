/**
 * 阶段 5 装机验证的「模拟器端自动玩家」：用 adb + uiautomator dump 读 App 界面、点按操作，
 * 扮演模拟器里那台真机 App 的玩家（座位由 ui-bots.mjs 写入 STATE_FILE 的 appSeat 提供）。
 *
 * 行为：
 *  - DECLARE：手里有大王就选 1 张点亮主；没有就等（窗口超时后服务端自动重发）
 *  - BURY（仅庄家是 App 时）：选 1 张大王 + 5 张最便宜的副牌 → 埋底 6/6
 *  - KOUWANG：手里有大王就选 1 张点「扣王 1」，没有就点「不扣」
 *  - PLAYING：轮到自己时按 ui-bots 同款「最小合法牌」逻辑选牌并点「出牌」
 * 每个阶段切换都自动截图留证，SETTLING 后把结算截完退出。
 *
 * 环境变量：ADB / ADB_SERIAL / STATE_FILE / OUT_DIR / LOG_FILE / SHOT_DIR / MAX_MINUTES
 */
import { execFileSync } from 'node:child_process';
import { appendFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';

const ADB = process.env.ADB ?? 'C:\\Users\\tong\\.android-toolchain\\sdk\\platform-tools\\adb.exe';
const SERIAL = process.env.ADB_SERIAL ?? '127.0.0.1:5555';
const STATE_FILE = process.env.STATE_FILE ?? '';
const OUT_DIR = process.env.OUT_DIR ?? '.';
const LOG_FILE = process.env.LOG_FILE ?? path.join(OUT_DIR, 'driver.log');
const SHOT_DIR = process.env.SHOT_DIR ?? OUT_DIR;
const MAX_MINUTES = Number(process.env.MAX_MINUTES ?? '25');

mkdirSync(OUT_DIR, { recursive: true });
mkdirSync(SHOT_DIR, { recursive: true });

function log(s) {
  const line = `[${new Date().toISOString().slice(11, 19)}] ${s}`;
  console.log(line);
  try {
    appendFileSync(LOG_FILE, line + '\n');
  } catch {
    /* ignore */
  }
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function adbText(args, timeout = 20000) {
  try {
    return execFileSync(ADB, ['-s', SERIAL, ...args], {
      timeout,
      encoding: 'utf8',
      stdio: ['ignore', 'pipe', 'pipe'],
    });
  } catch {
    return '';
  }
}
function adbBin(args, timeout = 20000) {
  try {
    return execFileSync(ADB, ['-s', SERIAL, ...args], {
      timeout,
      maxBuffer: 64 * 1024 * 1024,
      stdio: ['ignore', 'pipe', 'pipe'],
    });
  } catch {
    return null;
  }
}

function shoot(name) {
  const buf = adbBin(['exec-out', 'screencap', '-p']);
  if (!buf || buf.length < 1000) return;
  writeFileSync(path.join(SHOT_DIR, name), buf);
}

function readState() {
  if (!STATE_FILE || !existsSync(STATE_FILE)) return null;
  try {
    return JSON.parse(readFileSync(STATE_FILE, 'utf8'));
  } catch {
    return null;
  }
}

// ------------------------------------------------------------------ UI 树

function decode(s) {
  return s
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&#10;/g, '\n')
    .replace(/&amp;/g, '&');
}

function parseXml(xml) {
  const root = { attrs: {}, children: [], parent: null };
  const stack = [root];
  const tagRe = /<node\b([^>]*?)(\/?)>|<\/node>/g;
  let m;
  while ((m = tagRe.exec(xml))) {
    if (m[0].startsWith('</')) {
      if (stack.length > 1) stack.pop();
      continue;
    }
    const attrs = {};
    const attrRe = /([a-zA-Z0-9_-]+)="([^"]*)"/g;
    let a;
    while ((a = attrRe.exec(m[1]))) attrs[a[1]] = decode(a[2]);
    const node = { attrs, children: [], parent: stack[stack.length - 1] };
    stack[stack.length - 1].children.push(node);
    if (m[2] !== '/') stack.push(node);
  }
  return root;
}

function* walk(node) {
  yield node;
  for (const c of node.children) yield* walk(c);
}
function textsOf(node) {
  const out = [];
  for (const n of walk(node)) if (n.attrs.text) out.push(n.attrs.text);
  return out;
}
function allNodes(ui) {
  return [...walk(ui)];
}
function findExact(ui, text) {
  return allNodes(ui).filter((n) => n.attrs.text === text);
}
function hasText(ui, text) {
  return allNodes(ui).some((n) => n.attrs.text === text || (n.attrs.text ?? '').includes(text));
}
function centerOf(node) {
  const m = /\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]/.exec(node.attrs.bounds ?? '');
  if (!m) return null;
  return [((+m[1] + +m[3]) / 2) | 0, ((+m[2] + +m[4]) / 2) | 0];
}
function tapNode(node) {
  const c = centerOf(node);
  if (!c) return false;
  adbText(['shell', 'input', 'tap', String(c[0]), String(c[1])]);
  return true;
}

/** 找到包含某段文案、且自身 clickable=true 的按钮节点 */
function findButton(ui, text) {
  for (const n of allNodes(ui)) {
    if (n.attrs.clickable !== 'true') continue;
    const ts = textsOf(n);
    if (ts.some((t) => t === text || t.startsWith(text))) return n;
  }
  return null;
}

function dumpUi() {
  const out = adbText(['shell', 'uiautomator', 'dump', '/sdcard/ui-driver.xml']);
  if (!/dumped/i.test(out)) return null;
  const xml = adbText(['exec-out', 'cat', '/sdcard/ui-driver.xml'], 30000);
  if (!xml || !xml.includes('<hierarchy')) return null;
  return parseXml(xml);
}

// ------------------------------------------------------------------ 手牌解析

const RANKS = new Set(['2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K', 'A']);
const SUITS = new Set(['♠', '♥', '♦', '♣']);

function handCards(ui) {
  const cards = [];
  for (const n of allNodes(ui)) {
    if (n.attrs.clickable !== 'true') continue;
    const ts = textsOf(n);
    let rank = null;
    if (ts.includes('大王')) rank = 'BJ';
    else if (ts.includes('小王')) rank = 'SJ';
    else rank = ts.find((t) => RANKS.has(t)) ?? null;
    if (!rank) continue;
    const suit = ts.find((t) => SUITS.has(t)) ?? 'J';
    // 只认手牌区（按钮区也可能含 "10" 之类的数字文案，用「有花色/主角标/王」已能区分，再排除极小按钮）
    const b = /\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]/.exec(n.attrs.bounds ?? '');
    const w = b ? +b[3] - +b[1] : 0;
    const h = b ? +b[4] - +b[2] : 0;
    if (w < 40 || h < 60) continue;
    cards.push({ rank, suit, node: n, x: centerOf(n)?.[0] ?? 0, y: centerOf(n)?.[1] ?? 0, idx: cards.length });
  }
  return cards;
}

// ------------------------------------------------------------------ 最小合法牌

const LV = { '3': 3, '4': 4, '5': 5, '6': 6, '7': 7, '8': 8, '9': 9, '10': 10, J: 11, Q: 12, K: 13, A: 14, '2': 15, SJ: 16, BJ: 17 };
function isTrump(c, level, trumpSuit) {
  if (c.rank === 'BJ' || c.rank === 'SJ' || c.rank === '2') return true;
  if (c.rank === level) return true;
  return trumpSuit != null && c.suit === trumpSuit;
}
function costOf(c, level, trumpSuit) {
  let v = LV[c.rank] ?? 0;
  if (c.rank === '5') v += 20;
  if (c.rank === '10' || c.rank === 'K') v += 25;
  if (isTrump(c, level, trumpSuit)) v += 60;
  return v;
}
function choosePlay(cards, level, trumpSuit, leadSuit, leadCount) {
  const byCost = (a, b) => costOf(a, level, trumpSuit) - costOf(b, level, trumpSuit) || a.idx - b.idx;
  const sorted = [...cards].sort(byCost);
  if (leadSuit == null) return [sorted[0]];
  const k = leadCount ?? 1;
  if (leadSuit === 'TRUMP') {
    const trumps = cards.filter((c) => isTrump(c, level, trumpSuit)).sort(byCost);
    if (trumps.length >= k) return trumps.slice(0, k);
    const rest = cards.filter((c) => !isTrump(c, level, trumpSuit)).sort(byCost);
    return [...trumps, ...rest.slice(0, k - trumps.length)];
  }
  const suitCards = cards.filter((c) => !isTrump(c, level, trumpSuit) && c.suit === leadSuit).sort(byCost);
  if (suitCards.length >= k) return suitCards.slice(0, k);
  if (suitCards.length > 0) {
    const rest = cards.filter((c) => !suitCards.includes(c)).sort(byCost);
    return [...suitCards, ...rest.slice(0, k - suitCards.length)];
  }
  const nonTrump = cards.filter((c) => !isTrump(c, level, trumpSuit)).sort(byCost);
  const tr = cards.filter((c) => isTrump(c, level, trumpSuit)).sort(byCost);
  const out = [];
  for (const c of [...nonTrump, ...tr]) {
    if (out.length >= k) break;
    out.push(c);
  }
  return out;
}

// ------------------------------------------------------------------ 主动作

const nameOf = (c) => (c.rank === 'BJ' ? '大王' : c.rank === 'SJ' ? '小王' : `${c.suit}${c.rank}`);
// 服务端花色码（S/H/D/C）↔ 界面花色符号（♠♥♦♣）：UI dump 里拿到的是符号，必须换算后再比
const SUIT_SYMBOL = { S: '♠', H: '♥', D: '♦', C: '♣' };
const sym = (s) => (s == null || s === 'TRUMP' ? s : (SUIT_SYMBOL[s] ?? s));

/** 如果有残留选中（界面出现「清除」按钮）就点掉，避免"点选变成反选" */
async function clearSelectionIfAny(ui) {
  const clr = findButton(ui, '清除');
  if (!clr) return null;
  tapNode(clr);
  await sleep(300);
  return dumpUi();
}

async function act(st) {
  const phase = st.phase;
  let ui = dumpUi();
  if (!ui) return;

  if (phase === 'DECLARE') {
    if ((st.declaredCount ?? 0) > 0) return; // 已经有人亮主（只会是我们自己），不再重复点
    const cards = handCards(ui);
    const bjs = cards.filter((c) => c.rank === 'BJ');
    if (bjs.length === 0) return;
    log(`DECLARE：手上有 ${bjs.length} 张大王 → 点选 1 张 → 找「亮主」按钮`);
    tapNode(bjs[0].node);
    await sleep(350);
    ui = dumpUi();
    if (!ui) return;
    const btn2 = findButton(ui, '亮主');
    if (!btn2 || btn2.attrs.enabled !== 'true') {
      const hint = allNodes(ui).filter((n) => n.attrs.text && (n.attrs.text.includes('可以') || n.attrs.text.includes('需选') || n.attrs.text.includes('只有'))).map((n) => n.attrs.text);
      log(`DECLARE：选牌后亮主按钮不可点（${hint.join(' | ')}）`);
      return;
    }
    tapNode(btn2);
    log('DECLARE：已点「亮主」');
    await sleep(500);
    shoot(`auto-declare-${Date.now() % 100000}.png`);
    return;
  }

  if (phase === 'BURY' && st.dealerSeat === st.appSeat) {
    let cards = handCards(ui);
    if (cards.length !== 45) return;
    const trump = sym(st.trumpSuit);
    const btn0 = findButton(ui, '埋底');
    const txt0 = btn0 ? textsOf(btn0).join('') : '';
    if (btn0 && btn0.attrs.enabled === 'true' && txt0.includes('6/6')) {
      log(`BURY：已选满 6 张 → 点「${txt0}」`);
      tapNode(btn0);
      await sleep(500);
      shoot(`auto-bury-${Date.now() % 100000}.png`);
      return;
    }
    // 清掉残留选中后重选：1 张大王（若有）+ 5 张最便宜的副牌
    const cleared = await clearSelectionIfAny(ui);
    if (cleared) {
      ui = cleared;
      cards = handCards(ui);
      if (cards.length !== 45) return;
    }
    const byCost = (a, b) => costOf(a, st.level, trump) - costOf(b, st.level, trump) || a.idx - b.idx;
    const bjs = cards.filter((c) => c.rank === 'BJ');
    const picked = [];
    if (bjs.length > 0) picked.push(bjs[0]);
    const rest = cards.filter((c) => c !== picked[0]).sort(byCost);
    while (picked.length < 6 && rest.length > 0) picked.push(rest.shift());
    log(`BURY：庄家是 App → 选 6 张埋底 ${picked.map((c) => nameOf(c)).join(' ')}`);
    for (const c of picked) {
      adbText(['shell', 'input', 'tap', String(c.x), String(c.y)]);
      await sleep(140);
    }
    await sleep(300);
    const ui2 = dumpUi();
    const btn2 = ui2 ? findButton(ui2, '埋底') : null;
    if (ui2 && btn2 && btn2.attrs.enabled === 'true') {
      log(`BURY：点「${textsOf(btn2).join('')}」`);
      tapNode(btn2);
      await sleep(500);
      shoot(`auto-bury-${Date.now() % 100000}.png`);
    } else {
      log(`BURY：选完 6 张后按钮不可点（${btn2 ? JSON.stringify(textsOf(btn2)) + ' enabled=' + btn2.attrs.enabled : '未找到按钮'}）`);
    }
    return;
  }

  if (phase === 'KOUWANG') {
    if (hasText(ui, '已表态')) return;
    const cards = handCards(ui);
    const bjs = cards.filter((c) => c.rank === 'BJ');
    if (bjs.length > 0) {
      for (const c of bjs.slice(0, 1)) {
        adbText(['shell', 'input', 'tap', String(c.x), String(c.y)]);
        await sleep(140);
      }
      await sleep(300);
      const ui2 = dumpUi();
      if (!ui2) return;
      const kw = findButton(ui2, '扣王');
      if (kw && kw.attrs.enabled === 'true') {
        log(`KOUWANG：选 1 张大王 → 点「${textsOf(kw).join(' ')}」`);
        tapNode(kw);
        await sleep(500);
        shoot(`auto-kouwang-${Date.now() % 100000}.png`);
      }
    } else {
      const skip = findButton(ui, '不扣');
      if (skip) {
        log('KOUWANG：没大王 → 点「不扣」');
        tapNode(skip);
        await sleep(500);
      }
    }
    return;
  }

  if (phase === 'PLAYING') {
    const turn = st.turn;
    if (!turn || turn.seat !== st.appSeat) return;
    if (!hasText(ui, '轮到你出牌')) return;
    const cleared = await clearSelectionIfAny(ui);
    if (cleared) ui = cleared;
    const cards = handCards(ui);
    if (cards.length === 0) return;
    const trump = sym(st.trumpSuit);
    const leadSuit = sym(turn.leadSuit);
    const chosen = choosePlay(cards, st.level, trump, leadSuit, turn.leadCount);
    for (const c of chosen) {
      adbText(['shell', 'input', 'tap', String(c.x), String(c.y)]);
      await sleep(150);
    }
    await sleep(250);
    const ui2 = dumpUi();
    if (!ui2) return;
    const play = findButton(ui2, '出牌');
    if (play && play.attrs.enabled === 'true') {
      log(`PLAYING 第 ${turn.trickIndex + 1} 墩：出 ${chosen.map(nameOf).join(' ')}（首家=${leadSuit ?? '我'} ${turn.leadCount ?? 1} 张）`);
      tapNode(play);
      await sleep(400);
    } else {
      // 打出操作栏里的提示文案，方便排查
      const bar = allNodes(ui2)
        .filter((n) => n.attrs.text && (n.attrs.text.includes('请先选牌') || n.attrs.text.includes('需出') || n.attrs.text.includes('必须') || n.attrs.text.includes('不够') || n.attrs.text.includes('已选')))
        .map((n) => n.attrs.text);
      log(`PLAYING：选牌后「出牌」不可点 → ${bar.join(' | ') || '未读到提示'}`);
    }
    return;
  }
}

async function main() {
  const deadline = Date.now() + MAX_MINUTES * 60000;
  log('driver 启动');
  let lastPhase = '';
  let settlingShot = 0;
  while (Date.now() < deadline) {
    const st = readState();
    if (!st) {
      await sleep(500);
      continue;
    }
    if (st.phase !== lastPhase) {
      log(`阶段 ${lastPhase || '-'} → ${st.phase}（第 ${st.roundNo} 局，庄家 S${st.dealerSeat}，主 ${st.trumpSuit ?? '-'}）`);
      lastPhase = st.phase;
      if (['DECLARE', 'BURY', 'KOUWANG', 'PLAYING', 'SETTLING'].includes(st.phase)) {
        shoot(`auto-phase-${st.phase}-r${st.roundNo}-${Date.now() % 100000}.png`);
      }
    }
    if (st.phase === 'SETTLING') {
      settlingShot += 1;
      if (settlingShot === 3) {
        shoot(`auto-settled-r${st.roundNo}.png`);
        log('已到结算，driver 收工');
        return;
      }
      await sleep(700);
      continue;
    }
    settlingShot = 0;
    try {
      await act(st);
    } catch (e) {
      log(`act 异常：${e.message}`);
    }
    await sleep(st.phase === 'PLAYING' || st.phase === 'KOUWANG' ? 200 : 500);
  }
  log('driver 超时退出');
}

main();