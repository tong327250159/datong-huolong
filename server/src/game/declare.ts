import { AppError } from '../protocol/errors';
import { isJoker, type Card, type Suit } from './cards';
import type { Ruleset } from './rules';
import type { Seat } from './types';

export interface Declare {
  seat: Seat;
  /** 本家一共亮了几张大王：1 张亮主，2 张反主 */
  count: number;
  /** 用来定位主花色的那张大王（反主时取「发牌顺序里最后一张大王」，见 pickTrumpAnchorCardId） */
  cardId: string;
}

export type DeclareReason = 'declare' | 'counter' | 'bottom';

export interface DeclareOutcome {
  trumpSuit: Suit;
  dealerSeat: Seat;
  reason: DeclareReason;
}

/**
 * 亮主 / 反主校验。
 * - 只能用手上的大王；
 * - 新的一次必须比当前张数更多（1 张亮，2 张反 1 张）。
 * 返回本次亮牌的张数。
 */
export function validateDeclare(
  hand: readonly Card[],
  cardIds: readonly string[],
  current: Declare | undefined,
  rules: Ruleset,
): number {
  if (cardIds.length === 0) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'no cards declared');
  }

  const owned = new Set(hand.map((card) => card.id));
  for (const id of cardIds) {
    if (!owned.has(id)) {
      throw new AppError('ERR_CARD_NOT_OWNED', `card ${id} not in hand`);
    }
  }

  const cards = hand.filter((card) => cardIds.includes(card.id));
  if (!cards.every((card) => card.rank === 'BJ')) {
    throw new AppError('ERR_UNSUPPORTED_RULE', 'only big joker can declare');
  }

  if (rules.declare.counterRequiresStrictlyMore) {
    const currentCount = current?.count ?? 0;
    if (cards.length <= currentCount) {
      throw new AppError('ERR_ILLEGAL_PLAY', 'counter needs more big jokers');
    }
  }

  return cards.length;
}

/**
 * 选出用来定位主花色的那张大王。
 * - 1 张亮主：就是这张；
 * - 反主（2 张及以上）：取「发牌顺序里最后一张大王」，即 deckOrder 下标最大的那张，
 *   与客户端上传的 cardIds 数组顺序无关（用户 2026-12-16 确认：反主用最后一张大王的后一张牌定主花色）。
 * - 若某张在 deckOrder 里找不到（理论上不会发生），退化为取 cardIds 的最后一张。
 */
export function pickTrumpAnchorCardId(deckOrder: readonly Card[], cardIds: readonly string[]): string {
  const last = cardIds[cardIds.length - 1] as string;
  if (cardIds.length <= 1) return last;
  let anchor = last;
  let anchorIndex = deckOrder.findIndex((card) => card.id === anchor);
  for (const id of cardIds) {
    const index = deckOrder.findIndex((card) => card.id === id);
    if (index > anchorIndex) {
      anchorIndex = index;
      anchor = id;
    }
  }
  return anchor;
}

/**
 * 主花色 = 亮出的那张大王在发牌顺序里的下一张非王牌的花色。
 * 只扫已发出的牌（不含底牌）；扫不到则由调用方回退到底牌。
 */
export function resolveTrumpSuitFromDeclaration(
  deckOrder: readonly Card[],
  dealtCount: number,
  cardId: string,
): Suit | undefined {
  const index = deckOrder.findIndex((card) => card.id === cardId);
  if (index < 0) return undefined;

  const limit = Math.min(dealtCount, deckOrder.length);
  for (let i = index + 1; i < limit; i += 1) {
    const card = deckOrder[i] as Card;
    if (!isJoker(card)) return card.suit as Suit;
  }
  return undefined;
}

export function firstNonJokerSuit(cards: readonly Card[]): Suit | undefined {
  for (const card of cards) {
    if (!isJoker(card)) return card.suit as Suit;
  }
  return undefined;
}

/**
 * 结算亮牌结果。
 * - 无人亮牌 → 返回 undefined，由调用方重新发牌；
 * - 亮牌者其后已无牌 → 用底牌第一张非王牌的花色；
 * - 正常 → 用亮牌者的大王定位。
 */
export function resolveDeclaration(
  deckOrder: readonly Card[],
  dealtCount: number,
  bottom: readonly Card[],
  declares: readonly Declare[],
  rules: Ruleset,
): DeclareOutcome | undefined {
  if (declares.length === 0) {
    if (rules.declare.noDeclarePolicy === 'redeal') return undefined;
    const suit = firstNonJokerSuit(bottom);
    if (!suit) return undefined;
    return { trumpSuit: suit, dealerSeat: 0, reason: 'bottom' };
  }

  const last = declares[declares.length - 1] as Declare;
  const direct = resolveTrumpSuitFromDeclaration(deckOrder, dealtCount, last.cardId);
  if (direct) {
    return {
      trumpSuit: direct,
      dealerSeat: last.seat,
      reason: declares.length > 1 ? 'counter' : 'declare',
    };
  }

  const fallback = firstNonJokerSuit(bottom);
  if (fallback) {
    return { trumpSuit: fallback, dealerSeat: last.seat, reason: 'bottom' };
  }
  return undefined;
}