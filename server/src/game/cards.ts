import { AppError } from '../protocol/errors';

export type Suit = 'S' | 'H' | 'D' | 'C';
export type CardSuit = Suit | 'J';
export type Rank =
  | '2'
  | '3'
  | '4'
  | '5'
  | '6'
  | '7'
  | '8'
  | '9'
  | '10'
  | 'J'
  | 'Q'
  | 'K'
  | 'A'
  | 'SJ'
  | 'BJ';

/** 一副牌的 13 个普通点数（不含王） */
export const NORMAL_RANKS: readonly Rank[] = [
  '2',
  '3',
  '4',
  '5',
  '6',
  '7',
  '8',
  '9',
  '10',
  'J',
  'Q',
  'K',
  'A',
];

/** 副牌/主花色牌的点数从小到大（不含 2，2 永远是常主） */
export const RANK_ASC: readonly Rank[] = ['3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K', 'A'];

export const SUITS: readonly Suit[] = ['S', 'H', 'D', 'C'];

export interface Card {
  /** 全局唯一：`${deck}-${suit}-${rank}` */
  id: string;
  /** 第几副牌 0..2，用来区分三张一模一样的牌 */
  deck: number;
  suit: CardSuit;
  rank: Rank;
}

const RANK_INDEX = new Map<Rank, number>(RANK_ASC.map((rank, index) => [rank, index]));

/** 副牌点数比较值：3=0 … A=11；2/王 不参与该序列 */
export function rankValue(rank: Rank): number {
  const value = RANK_INDEX.get(rank);
  if (value === undefined) {
    throw new AppError('ERR_ILLEGAL_PLAY', `rank ${rank} has no suit value`);
  }
  return value;
}

export function isJoker(card: Card): boolean {
  return card.rank === 'BJ' || card.rank === 'SJ';
}

export function isBigJoker(card: Card): boolean {
  return card.rank === 'BJ';
}

export function buildDeck(decks = 3): Card[] {
  const cards: Card[] = [];
  for (let deck = 0; deck < decks; deck += 1) {
    for (const suit of SUITS) {
      for (const rank of NORMAL_RANKS) {
        cards.push({ id: `${deck}-${suit}-${rank}`, deck, suit, rank });
      }
    }
    cards.push({ id: `${deck}-J-SJ`, deck, suit: 'J', rank: 'SJ' });
    cards.push({ id: `${deck}-J-BJ`, deck, suit: 'J', rank: 'BJ' });
  }
  return cards;
}

/** 5=5 分，10=10 分，K=10 分 */
export function cardPoint(card: Card): number {
  if (card.rank === '5') return 5;
  if (card.rank === '10') return 10;
  if (card.rank === 'K') return 10;
  return 0;
}

export function sumPoints(cards: readonly Card[]): number {
  let total = 0;
  for (const card of cards) total += cardPoint(card);
  return total;
}

export function indexById(cards: readonly Card[]): Map<string, Card> {
  const map = new Map<string, Card>();
  for (const card of cards) map.set(card.id, card);
  return map;
}

/**
 * 按 cardId 从手牌取牌。任何一张不在手上、或同一个 id 出现两次，都直接拒绝。
 * 这是防伪造出牌的第一道闸。
 */
export function takeCards(hand: readonly Card[], ids: readonly string[]): Card[] {
  if (ids.length === 0) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'no cards selected');
  }
  const seen = new Set<string>();
  const map = indexById(hand);
  const picked: Card[] = [];
  for (const id of ids) {
    if (seen.has(id)) {
      throw new AppError('ERR_CARD_NOT_OWNED', `duplicated card ${id}`);
    }
    seen.add(id);
    const card = map.get(id);
    if (!card) {
      throw new AppError('ERR_CARD_NOT_OWNED', `card ${id} not in hand`);
    }
    picked.push(card);
  }
  return picked;
}

export function removeCards(hand: readonly Card[], ids: readonly string[]): Card[] {
  const drop = new Set(ids);
  return hand.filter((card) => !drop.has(card.id));
}

/** 同花色同点数才算对子/三张，三副牌里最多 3 张一样 */
export function sameFace(cards: readonly Card[]): boolean {
  if (cards.length === 0) return false;
  const first = cards[0] as Card;
  return cards.every((card) => card.suit === first.suit && card.rank === first.rank);
}