import { buildDeck, type Card } from './cards';
import type { Seat } from './types';

export interface DealResult {
  /** 洗好的整副牌，下标即发牌顺序；前 156 张发完，最后 6 张是底牌 */
  deckOrder: Card[];
  hands: Card[][];
  bottom: Card[];
}

/** 可复现的伪随机数，测试回放用 */
export function mulberry32(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function shuffle<T>(items: readonly T[], rng: () => number): T[] {
  const result = [...items];
  for (let i = result.length - 1; i > 0; i -= 1) {
    const j = Math.floor(rng() * (i + 1));
    const tmp = result[i] as T;
    result[i] = result[j] as T;
    result[j] = tmp;
  }
  return result;
}

export interface DealOptions {
  decks: number;
  players: number;
  handSize: number;
  bottomSize: number;
}

export const DEFAULT_DEAL: DealOptions = {
  decks: 3,
  players: 4,
  handSize: 39,
  bottomSize: 6,
};

/**
 * 逐张轮发：deckOrder[i] 发给座位 i % players，发满 handSize 轮；
 * 剩下的 bottomSize 张做底牌。发牌顺序是"大王之后第一张牌"判定的唯一依据。
 */
export function dealCards(seed: number, options: Partial<DealOptions> = {}): DealResult {
  const opts: DealOptions = { ...DEFAULT_DEAL, ...options };
  const deck = buildDeck(opts.decks);
  const expected = opts.players * opts.handSize + opts.bottomSize;

  if (deck.length !== expected) {
    throw new Error(`deck size ${deck.length} != players*handSize+bottom (${expected})`);
  }

  const deckOrder = shuffle(deck, mulberry32(seed));
  const hands: Card[][] = Array.from({ length: opts.players }, () => []);
  const dealtCount = opts.players * opts.handSize;

  for (let i = 0; i < dealtCount; i += 1) {
    const seat = (i % opts.players) as Seat;
    (hands[seat] as Card[]).push(deckOrder[i] as Card);
  }

  return {
    deckOrder,
    hands,
    bottom: deckOrder.slice(dealtCount),
  };
}