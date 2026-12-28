import { describe, expect, it } from 'vitest';
import { chooseAutoBury, chooseAutoPlay, type AutoPlayInfo } from '../src/game/autoplay';
import { SUITS, type Card, type Rank, type Suit } from '../src/game/cards';
import { leadInfoOf } from '../src/game/follow';
import { getRules } from '../src/game/rules';
import type { TrumpContext } from '../src/game/trump';
import type { TrickPlay } from '../src/game/trick';
import type { Seat } from '../src/game/types';

const RULES = getRules();

function c(suit: Suit | 'J', rank: Rank, deck = 0): Card {
  return { id: `${deck}-${suit}-${rank}`, deck, suit, rank };
}

const CTX: TrumpContext = { level: '7', trumpSuit: 'S' };

function info(
  seat: Seat,
  over: Partial<AutoPlayInfo> & { plays?: TrickPlay[] } = {},
): AutoPlayInfo {
  return {
    seat,
    plays: [],
    history: [],
    handCounts: [10, 10, 10, 10],
    trickIndex: 3,
    dealerSeat: 1,
    ...over,
  };
}

function ids(cards: readonly Card[]): string[] {
  return cards.map((card) => card.id).sort();
}

describe('0.18.0 自动出牌 AI', () => {
  it('首家优先出小副牌，不随手扔大王/主牌/分牌', () => {
    const hand = [c('J', 'BJ'), c('S', '4'), c('S', '2', 1), c('H', '3'), c('C', '4'), c('D', '10')];
    const picked = chooseAutoPlay(hand, undefined, CTX, RULES, info(0, { handCounts: [6, 6, 6, 6] }));
    expect(picked).toHaveLength(1);
    // 小副牌 3 或 4 都符合预期；绝不能首出大王、主牌或 10 分
    expect(['3', '4']).toContain(picked[0]!.rank);
    expect(picked[0]!.suit).not.toBe('S');
  });

  it('首家愿意一次甩小对子，而不是每次只出一张', () => {
    const hand = [c('C', '4', 0), c('C', '4', 1), c('H', '3'), c('H', '10'), c('D', 'A')];
    const picked = chooseAutoPlay(hand, undefined, CTX, RULES, info(0, { handCounts: [5, 10, 10, 10] }));
    expect(picked).toHaveLength(2);
    expect(picked.every((card) => card.suit === 'C' && card.rank === '4')).toBe(true);
  });

  it('队友领先时往队友墩里垫分：先垫 K（10 分）而不是小牌', () => {
    const lead = leadInfoOf([c('D', '4', 0)], CTX);
    const plays: TrickPlay[] = [
      { seat: 1, cards: [c('D', '4', 0)] },
      { seat: 2, cards: [c('D', 'A', 0)] },
      { seat: 3, cards: [c('D', '6', 0)] },
    ];
    const hand = [c('D', 'K', 0), c('D', '5', 0), c('D', '3', 0), c('H', '4', 0)];
    const picked = chooseAutoPlay(
      hand,
      lead,
      CTX,
      RULES,
      info(0, { plays, history: plays.flatMap((p) => p.cards), handCounts: [4, 38, 38, 38] }),
    );
    expect(ids(picked)).toEqual(['0-D-K']);
  });

  it('队友领先时用大牌抢队友的牌不划算：跟小牌让队友继续领', () => {
    const lead = leadInfoOf([c('D', '4', 0)], CTX);
    const plays: TrickPlay[] = [
      { seat: 1, cards: [c('D', '4', 0)] },
      { seat: 2, cards: [c('D', 'Q', 0)] },
      { seat: 3, cards: [c('D', '5', 0)] },
    ];
    const hand = [c('D', 'A', 0), c('D', '3', 0), c('H', '4', 0)];
    const picked = chooseAutoPlay(
      hand,
      lead,
      CTX,
      RULES,
      info(0, { plays, history: plays.flatMap((p) => p.cards), handCounts: [3, 38, 38, 38] }),
    );
    expect(ids(picked)).toEqual(['0-D-3']);
  });

  it('对手领先且有分时用同花色大牌抢下，而不是垫小牌', () => {
    const lead = leadInfoOf([c('H', '10', 0)], CTX);
    const plays: TrickPlay[] = [
      { seat: 1, cards: [c('H', '10', 0)] },
      { seat: 2, cards: [c('H', '4', 0)] },
      { seat: 3, cards: [c('H', '9', 0)] },
    ];
    const hand = [c('H', 'A', 0), c('H', '3', 0), c('S', '4', 0)];
    const picked = chooseAutoPlay(
      hand,
      lead,
      CTX,
      RULES,
      info(0, { plays, history: plays.flatMap((p) => p.cards), handCounts: [3, 38, 38, 38] }),
    );
    expect(ids(picked)).toEqual(['0-H-A']);
  });

  it('断门面对 5 分小墩不拿主牌乱毙；遇到 20 分大墩才用主牌毙', () => {
    // 5 分小墩：对手 H9 领先，桌上只有一张 5
    const smallLead = leadInfoOf([c('H', '5', 0)], CTX);
    const smallPlays: TrickPlay[] = [
      { seat: 1, cards: [c('H', '5', 0)] },
      { seat: 2, cards: [c('H', '8', 0)] },
      { seat: 3, cards: [c('H', '9', 0)] },
    ];
    const hand = [c('S', '4', 0), c('C', '3', 0), c('D', '6', 0), c('D', '7', 0), c('C', '8', 0), c('D', '9', 0), c('C', '9', 1), c('D', 'J', 0)];
    const small = chooseAutoPlay(
      hand,
      smallLead,
      CTX,
      RULES,
      info(0, { plays: smallPlays, history: smallPlays.flatMap((p) => p.cards), handCounts: [8, 36, 36, 36] }),
    );
    expect(small).toHaveLength(1);
    expect(small[0]!.rank).toBe('3');
    expect(small[0]!.suit).toBe('C');

    // 20 分大墩：H10 + 对手 HK 领先（共 20 分），我们毙下来就是 20 分
    const bigLead = leadInfoOf([c('H', '10', 0)], CTX);
    const bigPlays: TrickPlay[] = [
      { seat: 1, cards: [c('H', '10', 0)] },
      { seat: 2, cards: [c('H', '4', 0)] },
      { seat: 3, cards: [c('H', 'K', 0)] },
    ];
    const big = chooseAutoPlay(
      hand,
      bigLead,
      CTX,
      RULES,
      info(0, { plays: bigPlays, history: bigPlays.flatMap((p) => p.cards), handCounts: [8, 36, 36, 36] }),
    );
    expect(ids(big)).toEqual(['0-S-4']);
  });

  it('能用小主牌毙时不会浪费大王', () => {
    const lead = leadInfoOf([c('H', '10', 0)], CTX);
    const plays: TrickPlay[] = [
      { seat: 1, cards: [c('H', '10', 0)] },
      { seat: 2, cards: [c('H', '5', 0)] },
      { seat: 3, cards: [c('H', 'K', 0)] },
    ];
    const hand = [c('J', 'BJ', 0), c('S', '4', 0), c('C', '3', 0)];
    const picked = chooseAutoPlay(
      hand,
      lead,
      CTX,
      RULES,
      info(0, { plays, history: plays.flatMap((p) => p.cards), handCounts: [3, 36, 36, 36] }),
    );
    expect(ids(picked)).toEqual(['0-S-4']);
  });

  it('断门时不拿主牌抢队友已经领先的 A，而是垫副牌（有 5 分先垫 5 分给队友）', () => {
    const lead = leadInfoOf([c('D', '9', 0)], CTX);
    const plays: TrickPlay[] = [
      { seat: 1, cards: [c('D', '9', 0)] },
      { seat: 2, cards: [c('D', 'A', 0)] },
      { seat: 3, cards: [c('D', '4', 0)] },
    ];
    const hand = [c('S', '6', 0), c('C', '3', 0), c('H', '5', 0)];
    const picked = chooseAutoPlay(
      hand,
      lead,
      CTX,
      RULES,
      info(0, { plays, history: plays.flatMap((p) => p.cards), handCounts: [3, 36, 36, 36] }),
    );
    // 队手 A 已经赢定：不能拿主牌 S6 抢队友，垫 5 分副牌给队友收益最大
    expect(ids(picked)).toEqual(['0-H-5']);
  });

  it('托管的埋底不会埋大王/分牌/主牌（有足够杂副牌时）', () => {
    const hand = [
      c('J', 'BJ', 0), c('S', '2', 0), c('H', '5', 0), c('D', '10', 0),
      c('C', '3', 0), c('C', '4', 0), c('D', '6', 0), c('H', '8', 0), c('C', '9', 0), c('D', 'J', 0),
    ];
    const buried = chooseAutoBury(hand, 6, CTX);
    expect(buried).toHaveLength(6);
    expect(buried.some((card) => card.rank === 'BJ')).toBe(false);
    expect(buried.some((card) => card.rank === '2' && card.suit === 'S')).toBe(false);
    expect(buried.some((card) => card.rank === '5' || card.rank === '10')).toBe(false);
  });

  it('不读取暗牌：其余三家手牌数变化只影响概率，不会返回别人手里的牌', () => {
    const hand = [c('D', 'K', 0), c('D', '3', 0), c('C', '4', 0)];
    const picked = chooseAutoPlay(hand, undefined, CTX, RULES, info(0, { handCounts: [3, 3, 3, 3] }));
    expect(picked.length).toBeGreaterThan(0);
    for (const card of picked) {
      expect(hand.some((h) => h.id === card.id)).toBe(true);
    }
  });

  it('全牌堆随机组合下永远返回合法出牌', () => {
    const all: Card[] = [];
    for (const suit of SUITS) {
      for (const rank of ['2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K', 'A'] as Rank[]) {
        for (let d = 0; d < 3; d += 1) all.push(c(suit, rank, d));
      }
    }
    for (const rank of ['SJ', 'BJ'] as Rank[]) {
      for (let d = 0; d < 3; d += 1) all.push(c('J', rank, d));
    }
    let seed = 1234567;
    const rand = (): number => {
      seed = (seed * 1103515245 + 12345) & 0x7fffffff;
      return seed / 0x7fffffff;
    };
    for (let round = 0; round < 200; round += 1) {
      const pool = [...all];
      const hands: Card[][] = [];
      for (let s = 0; s < 4; s += 1) {
        const hand: Card[] = [];
        for (let i = 0; i < 8; i += 1) {
          const idx = Math.floor(rand() * pool.length);
          hand.push(...pool.splice(idx, 1));
        }
        hands.push(hand);
      }
      const seat = round % 4 as Seat;
      const leadCards = [hands[(seat + 1) % 4]![0]!];
      if (round % 2 === 0) {
        // 首家
        const picked = chooseAutoPlay(hands[seat]!, undefined, CTX, RULES, info(seat, { handCounts: [8, 8, 8, 8] }));
        expect(picked.length).toBeGreaterThanOrEqual(1);
        expect(picked.length).toBeLessThanOrEqual(3);
        for (const card of picked) expect(hands[seat]!.some((h) => h.id === card.id)).toBe(true);
      } else {
        // 跟首家单张
        const lead = leadInfoOf(leadCards, CTX);
        const plays: TrickPlay[] = [{ seat: ((seat + 1) % 4) as Seat, cards: leadCards }];
        const picked = chooseAutoPlay(
          hands[seat]!,
          lead,
          CTX,
          RULES,
          info(seat, { plays, history: leadCards, handCounts: [8, 8, 8, 8] }),
        );
        expect(picked).toHaveLength(1);
        expect(hands[seat]!.some((h) => h.id === picked[0]!.id)).toBe(true);
      }
    }
  });
});