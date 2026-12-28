import { cardPoint, sumPoints, type Card } from './cards';
import { teamOf, type Seat } from './types';

export { cardPoint };

export function trickPoints(cards: readonly Card[]): number {
  return sumPoints(cards);
}

export function bottomPoints(cards: readonly Card[]): number {
  return sumPoints(cards);
}

/**
 * 抠底：最后一墩由抓分方（闲家）赢得。
 * 只翻一倍，与出牌张数无关（用户规则明确）。
 */
export function isLaodi(lastTrickWinner: Seat, dealerSeat: Seat): boolean {
  return teamOf(lastTrickWinner) !== teamOf(dealerSeat);
}

export function xianFinalScore(
  xianTrickPoints: number,
  laodi: boolean,
  bottomPointsValue: number,
  bottomMultiplier: number,
): number {
  return xianTrickPoints + (laodi ? bottomPointsValue * bottomMultiplier : 0);
}

export function handPoints(hand: readonly Card[]): number {
  let total = 0;
  for (const card of hand) total += cardPoint(card);
  return total;
}