/**
 * 单人 + 内置机器人 的 App 端自动玩家（只靠 adb + uiautomator 读界面，不需要旁路状态文件）。
 *
 * 与 ui-driver.mjs 的区别：
 *  - 房间由 App 自己当房主建、自己点「机器人补位」，其余三家是服务端内置机器人；
 *  - 没有其他 ws 客户端能收到 game.* 帧，所以阶段/级牌/主花色/跟牌提示全部从 App 界面读取。
 *  - 内置机器人首出只会出单张，所以本脚本也只出单张：先点最便宜的牌，按钮不可点就按界面
 *    提示（"首家出的是方块，有方块必须跟方块"）换一张同花色/主牌再点。
 *
 * 环境变量：ADB / ADB_SERIAL / OUT_DIR / LOG_FILE / SHOT_DIR / MAX_MINUTES / ROUNDS
 */
import { execFileSync } from 'node:child_process';
import { appendFileSync, mkdirSync, writeFileSync } from 'node:fs';
import path from 'node:path';

const ADB = process.env.ADB ?? 'C:\\Users\\tong\\.android-toolchain\\sdk\\platform-tools\\adb.exe';
const SERIAL = process.env.ADB_SERIAL ?? '127.0.0.1:5555';
const OUT_DIR = process.env.OUT_DIR ?? '.';
const LOG_FILE = process.env.LOG_FILE ?? path.join(OUT_DIR, 'solo-driver.log');
const SHOT_DIR = process.env.SHOT_DIR ?? OUT_DIR;
const MAX_MINUTES = Number(process.env.MAX_MINUTES ?? '25');
const ROUNDS = Number(process.env.ROUNDS ?? '1');
const USE_HINT = process.env.USE_HINT === '1';
const NEXT_ROUND_BUTTON = process.env.NEXT_ROUND_BUTTON === '1';
const SHOT_HINT = process.env.SHOT_HINT === '1';
const STOP_AFTER_HINT_SHOT = process.env.STOP_AFTER_HINT_SHOT === '1';
let hintShotDone = false;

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
function findButton(ui, text) {
  for (const n of allNodes(ui)) {
    if (n.attrs.clickable !== 'true') continue;
    const ts = textsOf(n);
    if (ts.some((t) => t === text || t.startsWith(text))) return n;
  }
  return null;
}
function dumpUi() {
  const out = adbText(['shell', 'uiautomator', 'dump', '/sdcard/ui-solo.xml']);
  if (!/dumped/i.test(out)) return null;
  const xml = adbText(['exec-out', 'cat', '/sdcard/ui-solo.xml'], 30000);
  if (!xml || !xml.includes('<hierarchy')) return null;
  return parseXml(xml);
}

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
    const b = /\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]/.exec(n.attrs.bounds ?? '');
    const w = b ? +b[3] - +b[1] : 0;
    const h = b ? +b[4] - +b[2] : 0;
    if (w < 40 || h < 60) continue;
    cards.push({ rank, suit, node: n, x: centerOf(n)?.[0] ?? 0, y: centerOf(n)?.[1] ?? 0, idx: cards.length });
  }
  return cards;
}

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
const nameOf = (c) => (c.rank === 'BJ' ? '大王' : c.rank === 'SJ' ? '小王' : `${c.suit}${c.rank}`);
const SUIT_BY_NAME = { 黑桃: '♠', 红桃: '♥', 方块: '♦', 梅花: '♣' };

function parseTableInfo(ui) {
  const texts = textsOf(ui);
  const levelChip = texts.find((t) => /^本局级牌\s/.test(t)) ?? '';
  const level = levelChip.split(/\s+/)[1] ?? '3';
  const trumpChip = texts.find((t) => /^主\s/.test(t)) ?? '';
  const parts = trumpChip.split(/\s+/);
  const symbol = parts[1] && SUITS.has(parts[1]) ? parts[1] : null;
  const phaseText = texts.find((t) => / · 第 \d+ 局$/.test(t)) ?? '';
  const m = /^(.*?) · 第 (\d+) 局$/.exec(phaseText);
  return { level, trumpSymbol: symbol, phase: m?.[1] ?? '', round: m ? Number(m[2]) : 0, texts };
}

async function clearSelectionIfAny(ui) {
  const clr = findButton(ui, '清除');
  if (!clr) return ui;
  tapNode(clr);
  await sleep(250);
  return dumpUi() ?? ui;
}

async function tryTapPlay(card, level, trumpSymbol, label) {
  adbText(['shell', 'input', 'tap', String(card.x), String(card.y)]);
  await sleep(220);
  const ui2 = dumpUi();
  if (!ui2) return { ok: false, ui: null };
  const btn = findButton(ui2, '出牌');
  if (btn && btn.attrs.enabled === 'true') {
    log(`${label}：出 ${nameOf(card)}`);
    tapNode(btn);
    await sleep(350);
    return { ok: true, ui: ui2 };
  }
  return { ok: false, ui: ui2 };
}

async function actPlaying(ui, info) {
  if (!hasText(ui, '轮到你出牌')) return;

  // 0.6.3 提示出牌：点「提示」自动选中合法候选，再点「出牌」；失败回退到逐张试牌
  if (USE_HINT) {
    const hintBtn = findButton(ui, '提示');
    if (hintBtn && hintBtn.attrs.enabled === 'true') {
      tapNode(hintBtn);
      await sleep(260);
      const ui2 = dumpUi();
      if (ui2) {
        const note = textsOf(ui2).find((t) => /^提示 \d+\/\d+ ·/.test(t));
        const playBtn = findButton(ui2, '出牌');
        if (note && playBtn && playBtn.attrs.enabled === 'true') {
          log(`PLAYING(提示)：${note} → 出牌`);
          if (SHOT_HINT && !hintShotDone) {
            hintShotDone = true;
            await sleep(150);
            shoot(`solo-hint-selected-r${info.round}.png`);
            const sel = textsOf(ui2).find((t) => /^已选 \d+ 张$/.test(t)) ?? '';
            log(`提示选中态截图完成（${sel || '已选'}，出牌按钮可用）`);
            if (STOP_AFTER_HINT_SHOT) return 'STOP_AFTER_HINT_SHOT';
          }
          tapNode(playBtn);
          await sleep(380);
          return;
        }
        log(`PLAYING(提示)：未就绪（note=${note ?? '无'} play=${playBtn?.attrs.enabled ?? '无'}）→ 回退手动`);
      }
    }
  }

  let cur = await clearSelectionIfAny(ui);
  let cards = handCards(cur);
  if (cards.length === 0) return;
  const sorted = [...cards].sort(
    (a, b) => costOf(a, info.level, info.trumpSymbol) - costOf(b, info.level, info.trumpSymbol) || a.idx - b.idx,
  );

  const first = await tryTapPlay(sorted[0], info.level, info.trumpSymbol, 'PLAYING');
  if (first.ok) return;

  // 按钮不可点：从提示里读必须跟的花色。
  // 0.6.2 新 UI：金色提示片「必须跟主牌 1 张」/「必须跟 ♥红桃 1 张」；
  // 旧 UI 兜底文案：「首家出的是方块，有方块必须跟方块」/「首家出的是主牌，...」。
  const hintTexts = first.ui ? textsOf(first.ui) : [];
  const mustChip = hintTexts.find((t) => t.includes('必须跟'));
  let must = null;
  if (mustChip) {
    if (mustChip.includes('必须跟主牌')) must = '主牌';
    else {
      const mm = /必须跟\s*[♠♥♦♣]\s*(黑桃|红桃|方块|梅花)/.exec(mustChip);
      if (mm) must = mm[1];
    }
  }
  if (!must) {
    const hint = hintTexts.find((t) => t.includes('首家出的是'));
    if (hint) {
      const m = /首家出的是(.+?)，有/.exec(hint);
      if (m) must = m[1];
    }
  }
  if (must) {
    const want = must === '主牌'
      ? (c) => isTrump(c, info.level, info.trumpSymbol)
      : (c) => !isTrump(c, info.level, info.trumpSymbol) && c.suit === SUIT_BY_NAME[must];
    const cand = sorted.find(want);
    if (cand) {
      const cleared = await clearSelectionIfAny(first.ui ?? cur);
      const cards2 = handCards(cleared);
      const target = cards2.find((c) => c.rank === cand.rank && c.suit === cand.suit && c.idx === cand.idx)
        ?? cards2.find((c) => c.rank === cand.rank && c.suit === cand.suit)
        ?? cand;
      const second = await tryTapPlay(target, info.level, info.trumpSymbol, `PLAYING(跟${must})`);
      if (second.ok) return;
      cur = second.ui ?? cleared;
    }
  }

  // 兜底：逐张试
  for (const card of sorted.slice(1)) {
    const cleared = await clearSelectionIfAny(cur);
    const cards2 = handCards(cleared);
    const target = cards2.find((c) => c.rank === card.rank && c.suit === card.suit && c.idx === card.idx)
      ?? cards2.find((c) => c.rank === card.rank && c.suit === card.suit);
    if (!target) continue;
    const res = await tryTapPlay(target, info.level, info.trumpSymbol, 'PLAYING(兜底)');
    if (res.ok) return;
    cur = res.ui ?? cleared;
  }
  const hints = textsOf(cur).filter((t) => t.includes('必须') || t.includes('需') || t.includes('请先'));
  log(`PLAYING：所有候选都不可点 → ${hints.join(' | ')}`);
}

async function act(ui) {
  const info = parseTableInfo(ui);

  if (info.phase === '亮主中') {
    if ((info.texts.find((t) => /^最高 \d+ 张大王$/.test(t)) ?? '') !== '') return; // 已经有人亮主
    let cur = await clearSelectionIfAny(ui);
    const bjs = handCards(cur).filter((c) => c.rank === 'BJ');
    if (bjs.length === 0) return; // 没大王：等服务端机器人自动亮或窗口重发
    log(`DECLARE：手上有 ${bjs.length} 张大王 → 点选 1 张`);
    tapNode(bjs[0].node);
    await sleep(300);
    cur = dumpUi() ?? cur;
    const btn = findButton(cur, '亮主') ?? findButton(cur, '反主');
    if (btn && btn.attrs.enabled === 'true') {
      tapNode(btn);
      log(`DECLARE：已点「${textsOf(btn).join('')}」`);
      await sleep(400);
      shoot(`solo-declared-r${info.round}.png`);
    } else {
      log('DECLARE：选牌后按钮不可点');
    }
    return;
  }

  if (info.phase === '庄家埋底') {
    const btn = findButton(ui, '埋底');
    if (!btn) return; // 庄家是机器人，自动埋底
    let cur = await clearSelectionIfAny(ui);
    let cards = handCards(cur);
    if (cards.length !== 45) return;
    // 随便选 6 张（本脚本只为推进测试，不挑牌）：选最上面 6 张可见牌
    const pick = cards.slice(0, 6);
    log(`BURY：我是庄家，选 6 张埋底 ${pick.map(nameOf).join(' ')}`);
    for (const c of pick) {
      adbText(['shell', 'input', 'tap', String(c.x), String(c.y)]);
      await sleep(120);
    }
    await sleep(250);
    cur = dumpUi();
    const btn2 = cur ? findButton(cur, '埋底') : null;
    if (cur && btn2 && btn2.attrs.enabled === 'true') {
      tapNode(btn2);
      await sleep(400);
      shoot(`solo-buried-r${info.round}.png`);
    } else {
      log(`BURY：6 张选完按钮不可点（${btn2 ? JSON.stringify(textsOf(btn2)) + ' enabled=' + btn2.attrs.enabled : '未找到'}）`);
    }
    return;
  }

  if (info.phase === '扣王（摘星）') {
    if (hasText(ui, '已表态')) return;
    const skip = findButton(ui, '不扣');
    if (skip && skip.attrs.enabled === 'true') {
      tapNode(skip);
      log('KOUWANG：点「不扣」');
      await sleep(350);
      shoot(`solo-kouwang-skip-r${info.round}.png`);
    }
    return;
  }

  if (info.phase === '出牌中') {
    return await actPlaying(ui, info);
  }
}

async function main() {
  const deadline = Date.now() + MAX_MINUTES * 60000;
  log('solo-driver 启动');
  let lastPhase = '';
  let lastRound = 0;
  let settledShot = 0;
  let doneRounds = 0;
  let manualNextFromRound = 0;
  while (Date.now() < deadline) {
    const ui = dumpUi();
    if (!ui) {
      await sleep(300);
      continue;
    }
    const info = parseTableInfo(ui);
    if (manualNextFromRound > 0 && info.round > manualNextFromRound) {
      shoot(`solo-manual-next-r${info.round}.png`);
      log(`已通过「立即开始下一局」进入第 ${info.round} 局（${info.phase}，级牌 ${info.level}，主 ${info.trumpSymbol ?? '未定'}），收工`);
      return;
    }
    if (info.phase !== lastPhase || info.round !== lastRound) {
      log(`阶段 ${lastPhase || '-'} → ${info.phase || '?'}（第 ${info.round} 局，级牌 ${info.level}，主 ${info.trumpSymbol ?? '未定'}）`);
      lastPhase = info.phase;
      lastRound = info.round;
      if (['亮主中', '庄家埋底', '扣王（摘星）', '出牌中'].includes(info.phase)) {
        shoot(`solo-phase-${info.phase}-r${info.round}-${Date.now() % 100000}.png`);
      }
    }

    if (info.phase === '结算中') {
      settledShot += 1;
      if (settledShot === 2) {
        shoot(`solo-settled-r${info.round}.png`);
        log(`第 ${info.round} 局结算截图完成`);
        doneRounds += 1;
        if (NEXT_ROUND_BUTTON && info.round >= ROUNDS) {
          const nextBtn = findButton(ui, '立即开始下一局');
          if (nextBtn && nextBtn.attrs.enabled === 'true') {
            log(`第 ${info.round} 局结算页点「立即开始下一局」`);
            tapNode(nextBtn);
            manualNextFromRound = info.round;
            await sleep(500);
            continue;
          }
          log(`结算页未找到可点的「立即开始下一局」按钮（${nextBtn ? 'enabled=' + nextBtn.attrs.enabled : '未找到'}）`);
        }
        if (doneRounds >= ROUNDS) return;
      }
      await sleep(700);
      continue;
    }
    settledShot = 0;

    // 已经自动进入下一局（验证结算 6 秒后自动开下一局）
    if (info.round > ROUNDS && info.phase === '出牌中' && doneRounds >= ROUNDS) {
      shoot(`solo-round${info.round}-started.png`);
      log(`已自动进入第 ${info.round} 局，收工`);
      return;
    }

    try {
      const stop = await act(ui);
      if (stop === 'STOP_AFTER_HINT_SHOT') return;
    } catch (e) {
      log(`act 异常：${e.message}`);
    }
    await sleep(info.phase === '出牌中' || info.phase === '扣王（摘星）' ? 180 : 400);
  }
  log('solo-driver 超时退出');
}

main();