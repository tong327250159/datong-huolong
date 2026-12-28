import { AppError } from '../protocol/errors';
import { sameFace, type Card } from './cards';

export type PatternType = 'SINGLE' | 'PAIR' | 'TRIPLE' | 'MIXED';

export interface Pattern {
  type: PatternType;
  size: number;
}

export function detectPattern(cards: readonly Card[]): Pattern {
  const size = cards.length;
  if (size === 1) return { type: 'SINGLE', size };
  if (size === 2) return { type: sameFace(cards) ? 'PAIR' : 'MIXED', size };
  if (size === 3) return { type: sameFace(cards) ? 'TRIPLE' : 'MIXED', size };
  throw new AppError('ERR_ILLEGAL_PLAY', `unsupported card count ${size}`);
}

export function samePattern(a: Pattern, b: Pattern): boolean {
  return a.type === b.type && a.size === b.size;
}

/** 首家必须是合法牌型：单张 / 对子 / 三张，散牌不能带节奏 */
export function requireLeadPattern(cards: readonly Card[]): Pattern {
  const pattern = detectPattern(cards);
  if (pattern.type === 'MIXED') {
    throw new AppError('ERR_ILLEGAL_PLAY', 'lead must be single, pair or triple');
  }
  return pattern;
}