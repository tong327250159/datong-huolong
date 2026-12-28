import { AppError } from '../protocol/errors';
import { isBigJoker, removeCards, takeCards, type Card } from './cards';
import type { Ruleset } from './rules';

export function bigJokerCount(cards: readonly Card[]): number {
  return cards.filter(isBigJoker).length;
}

/**
 * 埋底校验：庄家收底后手牌 45 张，必须正好埋 6 张，可以埋大王（算摘星并公告）。
 */
export function validateBury(
  hand: readonly Card[],
  cards: readonly Card[],
  required: number,
  opts?: { maxPointCards?: number },
): void {
  if (cards.length !== required) {
    throw new AppError('ERR_ILLEGAL_PLAY', `must bury exactly ${required} cards`);
  }
  const owned = new Set(hand.map((card) => card.id));
  const seen = new Set<string>();
  for (const card of cards) {
    if (!owned.has(card.id)) {
      throw new AppError('ERR_CARD_NOT_OWNED', `card ${card.id} not in hand`);
    }
    if (seen.has(card.id)) {
      throw new AppError('ERR_ILLEGAL_PLAY', `duplicated card ${card.id}`);
    }
    seen.add(card.id);
  }
  // 速升规则（打 3）：底牌必须给未埋入的大王留出足够的非分牌退回，等价于底牌最多埋 (required - 大王总数) 张分牌。
  if (opts?.maxPointCards !== undefined) {
    const pointCards = cards.filter(isPointCard).length;
    if (pointCards > opts.maxPointCards) {
      throw new AppError(
        'ERR_ILLEGAL_PLAY',
        `level 3 must bury all big jokers: at most ${opts.maxPointCards} point cards can be buried (got ${pointCards})`,
      );
    }
  }
}

/** 分牌：5=5 分，10/K=10 分；摘星换牌只能换非分牌 */
export function isPointCard(card: Card): boolean {
  return card.rank === '5' || card.rank === '10' || card.rank === 'K';
}

/** 底牌里可作为摘星退还的牌（非大王、且非分牌） */
export function returnableCount(bottom: readonly Card[]): number {
  return bottom.filter((card) => !isBigJoker(card) && !isPointCard(card)).length;
}

function smallness(card: Card, rules: Ruleset): number {
  const rankIndex = rules.zhaixing.returnRankAsc.indexOf(card.rank);
  const suitOrder = rules.zhaixing.returnSuitTiebreakAsc;
  const suitIndex = card.suit === 'J' ? suitOrder.length : suitOrder.indexOf(card.suit as never);
  return (rankIndex < 0 ? 99 : rankIndex) * 100 + (suitIndex < 0 ? 9 : suitIndex);
}

/**
 * 从底牌里按"由小到大"挑出要退还的牌。
 * 只会退非大王、非分牌：扣进去的大王留在底里，5/10/K 分牌也不退还。
 */
export function pickReturnCards(
  bottom: readonly Card[],
  count: number,
  rules: Ruleset,
  excludeIds: readonly string[] = [],
): Card[] {
  if (count <= 0) return [];
  const exclude = new Set(excludeIds);
  const candidates = bottom
    .filter((card) => !exclude.has(card.id))
    .filter((card) => !(rules.zhaixing.returnExcludeBigJoker && isBigJoker(card)))
    .filter((card) => !(rules.zhaixing.returnExcludePointCards !== false && isPointCard(card)))
    .sort((a, b) => smallness(a, rules) - smallness(b, rules));

  return candidates.slice(0, count);
}

export interface KouwangResult {
  hand: Card[];
  bottom: Card[];
  returned: Card[];
}

/**
 * 扣王：把手上的 N 张大王塞进底牌，系统自动退还 N 张最小的非王牌（不换分牌）。
 * 手牌张数与底牌张数都保持不变。
 */
export function applyKouwang(
  hand: readonly Card[],
  jokerIds: readonly string[],
  bottom: readonly Card[],
  rules: Ruleset,
): KouwangResult {
  if (jokerIds.length === 0) {
    return { hand: [...hand], bottom: [...bottom], returned: [] };
  }
  if (jokerIds.length > rules.zhaixing.maxBigJokersPerPlayer) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'too many big jokers to bury');
  }

  const jokers = takeCards(hand, jokerIds);
  if (!jokers.every(isBigJoker)) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'only big joker can be buried');
  }

  const bottomWithJokers = [...bottom, ...jokers];
  const returned = pickReturnCards(bottomWithJokers, jokers.length, rules, jokerIds);
  const returnedIds = returned.map((card) => card.id);
  const returnedSet = new Set(returnedIds);

  const handAfter = [...removeCards(hand, jokerIds), ...returned];
  const bottomAfter = bottomWithJokers.filter((card) => !returnedSet.has(card.id));

  return { hand: handAfter, bottom: bottomAfter, returned };
}