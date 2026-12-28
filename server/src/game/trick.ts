import { AppError } from '../protocol/errors';
import type { Card, Suit } from './cards';
import { detectPattern, samePattern, type Pattern } from './pattern';
import { isTrump, trickKeyOf, type TrumpContext } from './trump';
import type { Seat } from './types';

export interface TrickPlay {
  seat: Seat;
  cards: Card[];
}

export interface TrickResult {
  winnerSeat: Seat;
  pattern: Pattern;
  leadSuit: Suit | 'TRUMP';
}

/**
 * 一墩结算：以首家牌型为准，只有同牌型才参与比大小；
 * 同牌型内主牌压副牌，同级按先出者大。
 */
export function resolveTrick(
  plays: readonly TrickPlay[],
  ctx: TrumpContext,
): TrickResult {
  const lead = plays[0];
  if (!lead || lead.cards.length === 0) {
    throw new AppError('ERR_ILLEGAL_PLAY', 'empty trick');
  }

  const leadCard = lead.cards[0] as Card;
  const leadSuit: Suit | 'TRUMP' = isTrump(leadCard, ctx) ? 'TRUMP' : (leadCard.suit as Suit);
  const pattern = detectPattern(lead.cards);

  let bestIndex = 0;
  let bestKey = trickKeyOf(lead.cards, leadSuit, ctx);

  for (let i = 1; i < plays.length; i += 1) {
    const play = plays[i] as TrickPlay;
    const playPattern = detectPattern(play.cards);
    if (!samePattern(playPattern, pattern)) continue;

    const key = trickKeyOf(play.cards, leadSuit, ctx);
    if (key.tier > bestKey.tier || (key.tier === bestKey.tier && key.value > bestKey.value)) {
      bestIndex = i;
      bestKey = key;
    }
  }

  return {
    winnerSeat: (plays[bestIndex] as TrickPlay).seat,
    pattern,
    leadSuit,
  };
}

/** 一墩里全部打出的牌（算分用） */
export function trickCards(plays: readonly TrickPlay[]): Card[] {
  return plays.flatMap((play) => play.cards);
}