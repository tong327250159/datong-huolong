import { AppError } from '../protocol/errors';
import { type Card, type Suit } from './cards';
import { detectPattern, type Pattern } from './pattern';
import type { Ruleset } from './rules';
import { isTrump, type TrumpContext } from './trump';

export type LeadSuit = Suit | 'TRUMP';

export interface LeadInfo {
  suit: LeadSuit;
  count: number;
  pattern: Pattern;
}

export function isTrumpSuitCard(card: Card, ctx: TrumpContext): boolean {
  return isTrump(card, ctx);
}

function matchesLeadSuit(card: Card, suit: LeadSuit, ctx: TrumpContext): boolean {
  if (suit === 'TRUMP') return isTrump(card, ctx);
  // 主花色里的 2 / 级牌属于主牌，不算"该花色副牌"
  return !isTrump(card, ctx) && card.suit === suit;
}

export function countOfSuit(cards: readonly Card[], suit: LeadSuit, ctx: TrumpContext): number {
  return cards.filter((card) => matchesLeadSuit(card, suit, ctx)).length;
}

/** 首家出牌信息：花色、张数、牌型 */
export function leadInfoOf(cards: readonly Card[], ctx: TrumpContext): LeadInfo {
  const first = cards[0];
  if (!first) throw new AppError('ERR_ILLEGAL_PLAY', 'empty lead');
  const suit: LeadSuit = isTrump(first, ctx) ? 'TRUMP' : (first.suit as Suit);
  return { suit, count: cards.length, pattern: detectPattern(cards) };
}

/**
 * 跟牌合法性。按用户规则：
 * 1. 有首家花色必须跟，张数必须相同；
 * 2. 不要求跟相同牌型（可拆对子出散牌）；
 * 3. 断门时可以毙（同样张数主牌），也可以垫牌，包括垫主牌（v1.2 确认）。
 */
export function validateFollow(
  hand: readonly Card[],
  chosen: readonly Card[],
  lead: LeadInfo,
  ctx: TrumpContext,
  rules: Ruleset,
): void {
  if (rules.play.mustMatchCardCount && chosen.length !== lead.count) {
    throw new AppError('ERR_ILLEGAL_PLAY', `must play ${lead.count} cards`);
  }

  const owned = new Set(hand.map((card) => card.id));
  for (const card of chosen) {
    if (!owned.has(card.id)) {
      throw new AppError('ERR_CARD_NOT_OWNED', `card ${card.id} not in hand`);
    }
  }

  if (lead.suit === 'TRUMP') {
    const trumpInHand = hand.filter((card) => isTrump(card, ctx)).length;
    const trumpChosen = chosen.filter((card) => isTrump(card, ctx)).length;

    if (trumpInHand >= lead.count) {
      if (trumpChosen !== chosen.length) {
        throw new AppError('ERR_ILLEGAL_PLAY', 'must follow trump suit');
      }
      return;
    }
    // 主牌不够：必须把手上主牌全交出来，再用别的牌补足
    if (trumpChosen !== trumpInHand) {
      throw new AppError('ERR_ILLEGAL_PLAY', 'must play all remaining trumps');
    }
    return;
  }

  const suitInHand = countOfSuit(hand, lead.suit, ctx);
  const suitChosen = countOfSuit(chosen, lead.suit, ctx);

  if (suitInHand >= lead.count) {
    if (suitChosen !== chosen.length) {
      throw new AppError('ERR_ILLEGAL_PLAY', 'must follow lead suit');
    }
    return;
  }

  if (suitInHand > 0) {
    if (rules.play.partialFollowMustExhaustSuit && suitChosen !== suitInHand) {
      throw new AppError('ERR_ILLEGAL_PLAY', 'must exhaust lead suit first');
    }
    return;
  }

  // 断门：可毙、可垫副、可混垫（含垫主牌）
  const trumpChosen = chosen.filter((card) => isTrump(card, ctx)).length;
  const isPureRuff = trumpChosen === chosen.length;

  if (isPureRuff && rules.play.ruffRequiresExactCount && chosen.length !== lead.count) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'ruff must match lead card count');
  }
}

export interface FollowAssessment {
  /** 纯主牌毙 */
  isRuff: boolean;
  /** 与首家同牌型，才有资格比大小 */
  matchesPattern: boolean;
  /** 参与比大小时用的花色 */
  leadSuit: LeadSuit;
}

export function assessFollow(
  hand: readonly Card[],
  chosen: readonly Card[],
  lead: LeadInfo,
  ctx: TrumpContext,
): FollowAssessment {
  const voidInLeadSuit = lead.suit !== 'TRUMP' && countOfSuit(hand, lead.suit, ctx) === 0;
  const allTrump = chosen.every((card) => isTrump(card, ctx));
  return {
    isRuff: voidInLeadSuit && allTrump,
    matchesPattern: detectPattern(chosen).type === lead.pattern.type
      && chosen.length === lead.pattern.size,
    leadSuit: lead.suit,
  };
}