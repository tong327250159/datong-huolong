import { AppError } from '../protocol/errors';
import { SUITS, cardPoint, rankValue, type Card, type CardSuit, type Rank } from './cards';
import { validateFollow, type LeadInfo, type LeadSuit } from './follow';
import type { Ruleset } from './rules';
import { isTrump, trickKeyOf, trumpClass, trumpValue, type TrumpContext } from './trump';
import { resolveTrick, type TrickPlay } from './trick';
import { opposite, teamOf, type Seat } from './types';

/** 最多枚举多少种组合；45 张选 3 也只有 14190 种，正常不会触发上限 */
const MAX_COMBOS = 20_000;

/**
 * 0.18.0 自动出牌（内置机器人 + 玩家托管共用）的公开局面信息。
 * 只包含任何玩家都能看到的公开信息：当前牌墩、已出牌、各家手牌张数、局内进度和已公开底牌；
 * 不使用其他三家的暗牌，保证机器人不"开挂"。
 */
export interface AutoPlayInfo {
  seat: Seat;
  /** 当前牌墩已出的牌（按出牌顺序） */
  plays: readonly TrickPlay[];
  /** 本局所有已经亮明打出的牌（可包含当前牌墩，按 id 去重） */
  history: readonly Card[];
  /** 四家当前手牌张数（按座位） */
  handCounts: readonly number[];
  /** 已完成的墩数（0 起），用于判断前期/后期 */
  trickIndex: number;
  /** 庄家座位，仅用于最后一墩判断抠底价值 */
  dealerSeat?: Seat;
  /** 已经公开的底牌（未公开时不传） */
  bottomRevealed?: readonly Card[];
}

interface Face {
  suit: CardSuit;
  rank: Rank;
}

const RANKS_13: readonly Rank[] = [
  '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K', 'A',
];

const ALL_FACES: readonly Face[] = [
  ...SUITS.flatMap((suit) => RANKS_13.map((rank) => ({ suit: suit as CardSuit, rank }))),
  { suit: 'J' as CardSuit, rank: 'SJ' as Rank },
  { suit: 'J' as CardSuit, rank: 'BJ' as Rank },
];

/** 组合枚举：只产出下标，避免提前复制牌对象 */
function* combinations(n: number, k: number): Generator<number[]> {
  if (k <= 0 || k > n) return;
  const idx: number[] = Array.from({ length: k }, (_, i) => i);
  while (true) {
    yield [...idx];
    let i = k - 1;
    while (i >= 0 && idx[i] === n - k + i) i -= 1;
    if (i < 0) return;
    idx[i] += 1;
    for (let j = i + 1; j < k; j += 1) idx[j] = idx[j - 1] + 1;
  }
}

/** 普通点数比较值；2 / 王 不属于副牌序列，返回 0 */
function normalRankValue(rank: Rank): number {
  if (rank === '2' || rank === 'SJ' || rank === 'BJ') return 0;
  return rankValue(rank);
}

function faceKey(suit: CardSuit, rank: Rank): string {
  return `${suit}:${rank}`;
}

function sameFace(a: Card, b: Card): boolean {
  return a.suit === b.suit && a.rank === b.rank;
}

/** 生成所有规则允许的候选出牌（首家单/对/三，跟牌枚举同张数并过 validateFollow） */
function legalCandidates(
  hand: readonly Card[],
  lead: LeadInfo | undefined,
  ctx: TrumpContext,
  rules: Ruleset,
): Card[][] {
  const out: Card[][] = [];
  if (!lead) {
    for (const card of hand) out.push([card]);
    const groups = new Map<string, Card[]>();
    for (const card of hand) {
      const key = faceKey(card.suit, card.rank);
      const list = groups.get(key);
      if (list) list.push(card);
      else groups.set(key, [card]);
    }
    for (const group of groups.values()) {
      if (group.length >= 2) out.push(group.slice(0, 2));
      if (group.length >= 3) out.push(group.slice(0, 3));
    }
    return out;
  }

  const size = lead.count;
  let considered = 0;
  for (const picks of combinations(hand.length, size)) {
    considered += 1;
    if (considered > MAX_COMBOS) break;
    const cards = picks.map((index) => hand[index] as Card);
    try {
      validateFollow(hand, cards, lead, ctx, rules);
    } catch {
      continue;
    }
    out.push(cards);
  }
  return out;
}

interface SeenState {
  /** 每个花色的每个点数还有多少张没露面（0..3） */
  remaining: Map<string, number>;
  /** 没露面的牌总数（其他三家手牌 + 未公开底牌） */
  unseenTotal: number;
}

/** 用「我的手牌 + 本局已出牌 + 已公开底牌」的 id 去重，算出每个牌面还剩几张没露面 */
function buildSeenState(hand: readonly Card[], info: AutoPlayInfo): SeenState {
  const ids = new Set<string>();
  const counts = new Map<string, number>();
  const mark = (card: Card): void => {
    if (ids.has(card.id)) return;
    ids.add(card.id);
    const key = faceKey(card.suit, card.rank);
    counts.set(key, (counts.get(key) ?? 0) + 1);
  };
  for (const card of hand) mark(card);
  for (const card of info.history) mark(card);
  for (const play of info.plays) for (const card of play.cards) mark(card);
  if (info.bottomRevealed) for (const card of info.bottomRevealed) mark(card);

  const remaining = new Map<string, number>();
  for (const face of ALL_FACES) {
    const seen = counts.get(faceKey(face.suit, face.rank)) ?? 0;
    remaining.set(faceKey(face.suit, face.rank), Math.max(0, 3 - seen));
  }
  return { remaining, unseenTotal: Math.max(0, 162 - ids.size) };
}

/**
 * 从 U 张未知牌里随机发 slots 张，至少包含 H 张指定牌的概率（超几何近似，逐张相乘）。
 * 用来估算"外面还有多少大牌能压过我"。
 */
function probAtLeast(H: number, slots: number, U: number): number {
  if (H <= 0 || slots <= 0 || U <= 0) return 0;
  const h = Math.min(H, U);
  const n = Math.min(slots, U);
  let pNone = 1;
  for (let i = 0; i < n; i += 1) {
    const numerator = U - h - i;
    if (numerator <= 0) return 1;
    pNone *= numerator / (U - i);
  }
  return Math.max(0, Math.min(1, 1 - pNone));
}

/**
 * 估算当前领先的一手牌被"还没出牌的对手"压过的概率。
 * 只按公开信息数：同花色更大单牌/对子/三张，以及断门毙牌的大致风险。
 */
function estimateBeatRisk(
  winnerCards: readonly Card[],
  leadSuit: LeadSuit,
  ctx: TrumpContext,
  seen: SeenState,
  opponentSlots: number,
): number {
  if (opponentSlots <= 0) return 0;
  const key = trickKeyOf(winnerCards, leadSuit, ctx);
  if (key.tier === 0) return 0;

  const size = winnerCards.length;
  const pairPlus = size >= 2;
  let sameThreat = 0;
  let ruffThreat = 0;
  let remainingLeadSuit = 0;

  for (const face of ALL_FACES) {
    const remain = seen.remaining.get(faceKey(face.suit, face.rank)) ?? 0;
    if (remain <= 0) continue;
    const rep: Card = { id: `face-${face.suit}-${face.rank}`, deck: 0, suit: face.suit, rank: face.rank };
    const trump = isTrump(rep, ctx);
    const canFormPattern = !pairPlus || remain >= size;

    if (leadSuit !== 'TRUMP' && !trump && face.suit === leadSuit) remainingLeadSuit += remain;

    if (leadSuit === 'TRUMP') {
      if (trump && canFormPattern && trumpValue(rep, ctx) > key.value) sameThreat += remain;
      continue;
    }

    if (key.tier === 2) {
      // 当前已经是主牌毙/主牌墩，只能用更大的同牌型主牌压
      if (trump && canFormPattern && trumpValue(rep, ctx) > key.value) sameThreat += remain;
      continue;
    }

    // 当前是首家花色副牌领先
    if (!trump) {
      if (face.suit === leadSuit && canFormPattern && normalRankValue(face.rank) > key.value) {
        sameThreat += remain;
      }
    } else if (canFormPattern) {
      // 断门才能毙：先记下外面还有多少张主牌，下面再乘断门概率
      ruffThreat += remain;
    }
  }

  const pSame = probAtLeast(sameThreat, opponentSlots, seen.unseenTotal);
  let pRuff = 0;
  if (leadSuit !== 'TRUMP' && key.tier === 1 && ruffThreat > 0 && seen.unseenTotal > 0) {
    const pHasRuff = probAtLeast(ruffThreat, opponentSlots, seen.unseenTotal);
    // 对手在这门花色越少，断门可能性越高；用剩余该花色牌密度近似
    const density = remainingLeadSuit / seen.unseenTotal;
    const voidChance = Math.max(0, Math.min(1, Math.pow(Math.max(0, 1 - density), Math.max(1, opponentSlots)) * 1.5));
    pRuff = pHasRuff * voidChance;
  }
  return Math.max(0, Math.min(1, 1 - (1 - pSame) * (1 - pRuff)));
}

const TRUMP_COST: Record<string, number> = {
  BIG_JOKER: 260,
  SMALL_JOKER: 200,
  LEVEL_TRUMP_SUIT: 125,
  LEVEL_OTHER_SUIT: 108,
  TWO_TRUMP_SUIT: 88,
  TWO_OTHER_SUIT: 78,
  TRUMP_SUIT_RANK: 56,
};

/**
 * 这手牌现在打出去的"牌力成本"：越小越舍得打。
 * - 副牌按点数递增，主牌按王/级/2/主花色分档大幅加价（别随手把主牌和天王打光）；
 * - 拆对子/三张额外加价，能整组出时拆散不划算。
 * 注意分牌分数不在这里重复计，输墩时单独按丢分惩罚，赢墩时送分给队友会倒赚。
 */
function strengthCost(cards: readonly Card[], hand: readonly Card[], ctx: TrumpContext, endgame: boolean): number {
  let cost = 0;
  for (const card of cards) {
    if (isTrump(card, ctx)) {
      const cls = trumpClass(card, ctx);
      const weight = cls ? TRUMP_COST[cls] ?? 60 : 60;
      const sub = cls === 'TRUMP_SUIT_RANK' ? normalRankValue(card.rank) * 1.2 : 0;
      cost += weight + sub;
    } else {
      cost += 6 + normalRankValue(card.rank) * 2.0;
    }
    const inHand = hand.filter((other) => sameFace(other, card)).length;
    const playing = cards.filter((other) => sameFace(other, card)).length;
    if (inHand >= 2 && playing < inHand) cost += inHand >= 3 ? 28 : 18;
  }
  return endgame ? cost * 0.62 : cost;
}

/** 跟牌/毙牌/垫牌时的收益评估 */
function evaluateFollow(
  cards: readonly Card[],
  hand: readonly Card[],
  lead: LeadInfo,
  info: AutoPlayInfo,
  ctx: TrumpContext,
  seen: SeenState,
  pointsBefore: number,
  playedSeats: Set<Seat>,
  endgame: boolean,
): number {
  const seat = info.seat;
  const partner = opposite(seat);
  const allPlays: TrickPlay[] = [...info.plays, { seat, cards: [...cards] }];
  const result = resolveTrick(allPlays, ctx);
  const winnerSeat = result.winnerSeat;
  const teamWins = teamOf(winnerSeat) === teamOf(seat);
  const winnerPlay = allPlays.find((play) => play.seat === winnerSeat);
  const winnerCards = winnerPlay?.cards ?? cards;

  let opponentSlots = 0;
  for (const other of [0, 1, 2, 3] as Seat[]) {
    if (other === seat || other === partner || playedSeats.has(other)) continue;
    opponentSlots += info.handCounts[other] ?? 0;
  }
  const risk = teamWins ? estimateBeatRisk(winnerCards, lead.suit, ctx, seen, opponentSlots) : 0;
  const probTeam = teamWins ? 1 - risk : 0;

  const ownPoints = cards.reduce((sum, card) => sum + cardPoint(card), 0);
  const totalPoints = pointsBefore + ownPoints;

  let value = probTeam * (totalPoints * 8.0 + 1.5) - (1 - probTeam) * (ownPoints * 11.0);
  value -= strengthCost(cards, hand, ctx, endgame);

  // 最后一墩（这手牌出完自己也空了）：闲家拿最后一墩 = 抠底，底牌分翻倍；庄家守底同样关键
  if (hand.length === cards.length) {
    const isXian = info.dealerSeat !== undefined && teamOf(seat) !== teamOf(info.dealerSeat);
    if (teamWins) value += (isXian ? 150 : 80) * probTeam;
    else value -= 40;
  }
  return value;
}

/** 首家出牌时的收益评估 */
function evaluateLead(
  cards: readonly Card[],
  hand: readonly Card[],
  info: AutoPlayInfo,
  ctx: TrumpContext,
  seen: SeenState,
  endgame: boolean,
): number {
  const seat = info.seat;
  const first = cards[0] as Card;
  const isTrumpLead = isTrump(first, ctx);
  const leadSuit: LeadSuit = isTrumpLead ? 'TRUMP' : (first.suit as Exclude<CardSuit, 'J'>);

  let opponentSlots = 0;
  for (const other of [0, 1, 2, 3] as Seat[]) {
    if (other === seat || other === opposite(seat)) continue;
    opponentSlots += info.handCounts[other] ?? 0;
  }
  const risk = estimateBeatRisk(cards, leadSuit, ctx, seen, opponentSlots);
  const probWin = 1 - risk;
  const ownPoints = cards.reduce((sum, card) => sum + cardPoint(card), 0);

  // 外面还有多少分会被这墩吸进来：按每个对手这墩会跟出的牌数估算（不是整手牌！）
  const unseenPoints = countUnseenPoints(seen);
  const expectedIncoming = seen.unseenTotal > 0
    ? (unseenPoints / seen.unseenTotal) * Math.max(1, cards.length) * 2
    : 0;

  // 领先牌的价值包含从对手/队友跟牌里吸到的分；输了只赔自己垫出去的分
  let value = probWin * (ownPoints * 8.0 + expectedIncoming * 8.0 + 1.5) - (1 - probWin) * (ownPoints * 10.5);
  value -= strengthCost(cards, hand, ctx, endgame);
  // 一次多甩牌（对子/三张）本身价值很高：省手数、快出完
  value += (cards.length - 1) * 38;

  // 同一门花色越长，越值得先出小牌探路/立牌；主牌则要省着用
  if (isTrumpLead) {
    const trumpCount = hand.filter((card) => isTrump(card, ctx)).length;
    if (trumpCount >= 8) value += 20;
    else if (info.trickIndex < 12) value -= 58;
  } else {
    const suitLen = hand.filter((card) => !isTrump(card, ctx) && card.suit === first.suit).length;
    value += Math.min(suitLen, 6) * 5;
  }

  if (hand.length === cards.length) {
    value += 55;
    const isXian = info.dealerSeat !== undefined && teamOf(seat) !== teamOf(info.dealerSeat);
    value += (isXian ? 150 : 80) * probWin;
  }
  return value;
}

function countUnseenPoints(seen: SeenState): number {
  let total = 0;
  for (const face of ALL_FACES) {
    if (face.rank !== '5' && face.rank !== '10' && face.rank !== 'K') continue;
    total += (seen.remaining.get(faceKey(face.suit, face.rank)) ?? 0) * (face.rank === '5' ? 5 : 10);
  }
  return total;
}

function minByStrength(candidates: readonly Card[][], hand: readonly Card[], ctx: TrumpContext): Card[] {
  let best: Card[] | undefined;
  let bestCost = Number.POSITIVE_INFINITY;
  let bestKey = '';
  for (const cards of candidates) {
    const cost = strengthCost(cards, hand, ctx, false);
    const key = cards.map((card) => card.id).sort().join('|');
    if (cost < bestCost - 1e-9 || (Math.abs(cost - bestCost) <= 1e-9 && (best === undefined || key < bestKey))) {
      best = cards;
      bestCost = cost;
      bestKey = key;
    }
  }
  if (!best) throw new AppError('ERR_ILLEGAL_PLAY', 'auto play found no legal cards');
  return best;
}

/**
 * 0.18.0 自动出牌：在合法组合里按牌局局面选最优解。
 * - 首家：优先出小副牌/小对子，保留主牌与大牌；长套先探、单张不硬送分；
 * - 跟牌：比较"拿下这墩能抓多少分"与"浪费多少主牌/大牌"，能压则用最省的牌压；
 * - 队友已经领先时：往队友墩里垫分（10/K/5），不抢队友的牌；
 * - 对手领先且自己压不过时：垫最小、不带分的副牌；
 * - 断门：够分才毙，0 分不拿主牌乱毙；最后一墩按抠底/守底加权。
 * 不使用暗牌；info 缺省时退回"最小合法牌"兜底。
 */
export function chooseAutoPlay(
  hand: readonly Card[],
  lead: LeadInfo | undefined,
  ctx: TrumpContext,
  rules: Ruleset,
  info?: AutoPlayInfo,
): Card[] {
  if (hand.length === 0) throw new AppError('ERR_ILLEGAL_PLAY', 'empty hand');
  const candidates = legalCandidates(hand, lead, ctx, rules);
  if (candidates.length === 0) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'auto play found no legal cards');
  }
  if (!info) return minByStrength(candidates, hand, ctx);

  const seen = buildSeenState(hand, info);
  const endgame = hand.length <= 4;

  if (!lead) {
    let best: Card[] | undefined;
    let bestValue = Number.NEGATIVE_INFINITY;
    let bestKey = '';
    for (const cards of candidates) {
      const value = evaluateLead(cards, hand, info, ctx, seen, endgame);
      const key = cards.map((card) => card.id).sort().join('|');
      if (value > bestValue + 1e-9 || (Math.abs(value - bestValue) <= 1e-9 && (best === undefined || key < bestKey))) {
        best = cards;
        bestValue = value;
        bestKey = key;
      }
    }
    return best as Card[];
  }

  // 跟牌：当前牌墩必须已经有出牌，才能算"谁领先/桌上有多少分"
  const plays = info.plays.filter((play) => play.seat !== info.seat);
  if (plays.length === 0) return minByStrength(candidates, hand, ctx);
  const pointsBefore = plays.reduce(
    (sum, play) => sum + play.cards.reduce((s, card) => s + cardPoint(card), 0),
    0,
  );
  const playedSeats = new Set<Seat>(plays.map((play) => play.seat));

  let best: Card[] | undefined;
  let bestValue = Number.NEGATIVE_INFINITY;
  let bestKey = '';
  // resolveTrick 需要按实际出牌顺序；session 的 info.plays 已按顺序，过滤掉自己的历史占位后仍保持顺序
  const orderedInfo: AutoPlayInfo = { ...info, plays };
  for (const cards of candidates) {
    const value = evaluateFollow(cards, hand, lead, orderedInfo, ctx, seen, pointsBefore, playedSeats, endgame);
    const key = cards.map((card) => card.id).sort().join('|');
    if (value > bestValue + 1e-9 || (Math.abs(value - bestValue) <= 1e-9 && (best === undefined || key < bestKey))) {
      best = cards;
      bestValue = value;
      bestKey = key;
    }
  }
  return best as Card[];
}

/**
 * 埋底托管：优先埋「短门小副牌 / 单张不拆对子」，避开大王、分牌、主牌。
 * 0.18.0：同分时更愿意埋掉孤立短门（造断门好毙牌），尽量不拆对子/三张。
 */
export function chooseAutoBury(
  hand: readonly Card[],
  count: number,
  ctx: TrumpContext,
  opts?: { maxPointCards?: number },
): Card[] {
  const isPoint = (card: Card): boolean =>
    card.rank === '5' || card.rank === '10' || card.rank === 'K';
  const groupCount = new Map<string, number>();
  const suitLen = new Map<string, number>();
  for (const card of hand) {
    const key = faceKey(card.suit, card.rank);
    groupCount.set(key, (groupCount.get(key) ?? 0) + 1);
    if (!isTrump(card, ctx)) suitLen.set(card.suit, (suitLen.get(card.suit) ?? 0) + 1);
  }
  const score = (card: Card): number => {
    let s = 0;
    if (card.rank === 'BJ') s += 100_000;
    if (card.rank === 'SJ') s += 40_000;
    if (isTrump(card, ctx)) s += 20_000;
    s += cardPoint(card) * 1_500;
    const group = groupCount.get(faceKey(card.suit, card.rank)) ?? 1;
    if (group >= 2) s += group >= 3 ? 650 : 350;
    if (!isTrump(card, ctx)) {
      const len = suitLen.get(card.suit) ?? 0;
      if (len <= 1) s -= 220;
      else if (len === 2) s -= 110;
    }
    s += normalRankValue(card.rank) * 4;
    return s;
  };
  const sorted = [...hand].sort((a, b) => {
    const diff = score(a) - score(b);
    if (Math.abs(diff) > 1e-9) return diff;
    return a.id.localeCompare(b.id);
  });
  let picked = sorted.slice(0, count);
  // 速升规则（打 3）：底牌最多埋 maxPointCards 张分牌，超出时用最小的非分牌替换。
  if (opts?.maxPointCards !== undefined) {
    const pickedPoints = picked.filter(isPoint);
    if (pickedPoints.length > opts.maxPointCards) {
      const keepIds = new Set(pickedPoints.slice(0, opts.maxPointCards).map((card) => card.id));
      for (const card of picked) {
        if (!isPoint(card)) keepIds.add(card.id);
      }
      for (const card of sorted) {
        if (keepIds.size >= count) break;
        if (!isPoint(card)) keepIds.add(card.id);
      }
      picked = sorted.filter((card) => keepIds.has(card.id));
    }
  }
  return picked;
}