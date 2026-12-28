import { AppError } from '../protocol/errors';
import { rankValue, type Card, type Rank, type Suit } from './cards';

export interface TrumpContext {
  /** 当局级牌 */
  level: Rank;
  /** 本场固定主花色 */
  trumpSuit: Suit;
}

export type TrumpClass =
  | 'BIG_JOKER'
  | 'SMALL_JOKER'
  | 'LEVEL_TRUMP_SUIT'
  | 'LEVEL_OTHER_SUIT'
  | 'TWO_TRUMP_SUIT'
  | 'TWO_OTHER_SUIT'
  | 'TRUMP_SUIT_RANK';

const CLASS_WEIGHT: Record<TrumpClass, number> = {
  BIG_JOKER: 7,
  SMALL_JOKER: 6,
  LEVEL_TRUMP_SUIT: 5,
  LEVEL_OTHER_SUIT: 4,
  TWO_TRUMP_SUIT: 3,
  TWO_OTHER_SUIT: 2,
  TRUMP_SUIT_RANK: 1,
};

/** 2 与大小王恒为主牌，不随级牌变化 */
export function isTrump(card: Card, ctx: TrumpContext): boolean {
  if (card.rank === 'BJ' || card.rank === 'SJ') return true;
  if (card.rank === '2') return true;
  if (card.rank === ctx.level) return true;
  return card.suit === ctx.trumpSuit;
}

export function trumpClass(card: Card, ctx: TrumpContext): TrumpClass | undefined {
  if (card.rank === 'BJ') return 'BIG_JOKER';
  if (card.rank === 'SJ') return 'SMALL_JOKER';

  const inTrumpSuit = card.suit === ctx.trumpSuit;

  if (card.rank === ctx.level) {
    return inTrumpSuit ? 'LEVEL_TRUMP_SUIT' : 'LEVEL_OTHER_SUIT';
  }
  if (card.rank === '2') {
    return inTrumpSuit ? 'TWO_TRUMP_SUIT' : 'TWO_OTHER_SUIT';
  }
  if (inTrumpSuit) return 'TRUMP_SUIT_RANK';
  return undefined;
}

/**
 * 主牌内部可比较数值：大类 7..1，主花色牌再用点数细分。
 * 同一大类内（如 9 张副级牌）数值相同，即"一样大"。
 */
export function trumpValue(card: Card, ctx: TrumpContext): number {
  const cls = trumpClass(card, ctx);
  if (!cls) {
    throw new AppError('ERR_ILLEGAL_PLAY', `card ${card.id} is not a trump`);
  }
  const weight = CLASS_WEIGHT[cls];
  const sub = cls === 'TRUMP_SUIT_RANK' ? rankValue(card.rank) : 0;
  return weight * 100 + sub;
}

export function compareTrump(a: Card, b: Card, ctx: TrumpContext): number {
  return trumpValue(a, ctx) - trumpValue(b, ctx);
}

/** 同花色副牌比点数 */
export function compareOffSuit(a: Card, b: Card): number {
  if (a.suit !== b.suit) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'different off-suits are not comparable');
  }
  return rankValue(a.rank) - rankValue(b.rank);
}

export interface TrickKey {
  /** 2=主牌，1=首家花色副牌，0=不能参与比大小 */
  tier: 0 | 1 | 2;
  value: number;
}

/**
 * 一手牌在本墩中的可比权重。
 * 只有与首家牌型相同的牌才需要调用它，牌型不同直接出局。
 */
export function trickKeyOf(
  cards: readonly Card[],
  leadSuit: Suit | 'TRUMP',
  ctx: TrumpContext,
): TrickKey {
  const allTrump = cards.every((card) => isTrump(card, ctx));

  if (leadSuit === 'TRUMP') {
    if (!allTrump) return { tier: 0, value: 0 };
    return { tier: 2, value: trumpValue(cards[0] as Card, ctx) };
  }

  if (allTrump) {
    return { tier: 2, value: trumpValue(cards[0] as Card, ctx) };
  }

  const sameAsLead = cards.every((card) => card.suit === leadSuit && !isTrump(card, ctx));
  if (sameAsLead) {
    return { tier: 1, value: rankValue((cards[0] as Card).rank) };
  }

  return { tier: 0, value: 0 };
}

export function describeTrumpOrder(ctx: TrumpContext, cards: readonly Card[]): Card[] {
  return [...cards].sort((a, b) => {
    const aTrump = isTrump(a, ctx);
    const bTrump = isTrump(b, ctx);
    if (aTrump && bTrump) return trumpValue(b, ctx) - trumpValue(a, ctx);
    if (aTrump) return -1;
    if (bTrump) return 1;
    return rankValue(b.rank) - rankValue(a.rank);
  });
}