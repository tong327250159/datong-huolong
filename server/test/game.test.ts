import { describe, expect, it } from 'vitest';
import {
  buildDeck,
  dealCards,
  detectPattern,
  isTrump,
  loadRuleset,
  mulberry32,
  pickTrumpAnchorCardId,
  resolveDeclaration,
  resolveTrick,
  settleRound,
  sumPoints,
  trumpValue,
  validateFollow,
  validateDeclare,
  leadInfoOf,
  applyKouwang,
  pickReturnCards,
  bigJokerCount,
  validateBury,
  chooseAutoBury,
  withRuleMode,
  type Card,
  type CardSuit,
  type Rank,
  type Seat,
  type TrumpContext,
} from '../src/game';

const rules = loadRuleset();
const DECK = buildDeck(3);

function card(suit: CardSuit, rank: Rank, deck = 0): Card {
  const found = DECK.find((c) => c.suit === suit && c.rank === rank && c.deck === deck);
  if (!found) throw new Error(`missing card ${suit}${rank}#${deck}`);
  return found;
}

const ctx: TrumpContext = { level: '5', trumpSuit: 'S' };

describe('牌张与发牌', () => {
  it('三副牌 162 张、3 大王 3 小王、总分 300', () => {
    expect(DECK).toHaveLength(162);
    expect(DECK.filter((c) => c.rank === 'BJ')).toHaveLength(3);
    expect(DECK.filter((c) => c.rank === 'SJ')).toHaveLength(3);
    expect(sumPoints(DECK)).toBe(300);
    expect(new Set(DECK.map((c) => c.id)).size).toBe(162);
  });

  it('发牌 39×4 + 底 6，无重复无遗漏', () => {
    const dealt = dealCards(20261215);
    expect(dealt.hands.map((h) => h.length)).toEqual([39, 39, 39, 39]);
    expect(dealt.bottom).toHaveLength(6);
    expect(dealt.deckOrder).toHaveLength(162);

    const all = [...dealt.hands.flat(), ...dealt.bottom];
    expect(all).toHaveLength(162);
    expect(new Set(all.map((c) => c.id)).size).toBe(162);
  });

  it('同种子发牌可复现，不同种子结果不同', () => {
    const a = dealCards(42).hands.flat().map((c) => c.id);
    const b = dealCards(42).hands.flat().map((c) => c.id);
    const c = dealCards(43).hands.flat().map((c) => c.id);
    expect(a).toEqual(b);
    expect(a).not.toEqual(c);
    expect(mulberry32(1)()).toBe(mulberry32(1)());
  });
});

describe('主牌体系', () => {
  it('2 与大小王恒为主，级牌全域为主', () => {
    expect(isTrump(card('J', 'BJ'), ctx)).toBe(true);
    expect(isTrump(card('J', 'SJ'), ctx)).toBe(true);
    expect(isTrump(card('D', '2'), ctx)).toBe(true);
    expect(isTrump(card('H', '5'), ctx)).toBe(true);
    expect(isTrump(card('S', '3'), ctx)).toBe(true);
    expect(isTrump(card('D', 'A'), ctx)).toBe(false);
    expect(isTrump(card('H', 'K'), ctx)).toBe(false);
  });

  it('主牌大小：大王 > 小王 > 正级牌 > 副级牌 > 正2 > 副2 > 主A > 主K > 主3', () => {
    const chain = [
      card('J', 'BJ'),
      card('J', 'SJ'),
      card('S', '5'),
      card('H', '5'),
      card('S', '2'),
      card('H', '2'),
      card('S', 'A'),
      card('S', 'K'),
      card('S', '3'),
    ];
    for (let i = 0; i < chain.length - 1; i += 1) {
      const high = trumpValue(chain[i] as Card, ctx);
      const low = trumpValue(chain[i + 1] as Card, ctx);
      expect(high).toBeGreaterThan(low);
    }
  });

  it('同级牌一样大：九张副级牌彼此相等', () => {
    expect(trumpValue(card('H', '5', 0), ctx)).toBe(trumpValue(card('D', '5', 2), ctx));
    expect(trumpValue(card('C', '2', 1), ctx)).toBe(trumpValue(card('D', '2', 0), ctx));
  });

  it('主花色牌按点数排，级牌与 2 已被抽走', () => {
    expect(trumpValue(card('S', 'A'), ctx)).toBeGreaterThan(trumpValue(card('S', 'K'), ctx));
    expect(trumpValue(card('S', '4'), ctx)).toBeGreaterThan(trumpValue(card('S', '3'), ctx));
    // ♠5 是正级牌（大类 5），远大于 ♠A（大类 1）
    expect(trumpValue(card('S', '5'), ctx)).toBeGreaterThan(trumpValue(card('S', 'A'), ctx));
  });
});

describe('牌型', () => {
  it('同花色同点数才是对子/三张', () => {
    expect(detectPattern([card('H', 'A', 0), card('H', 'A', 1)]).type).toBe('PAIR');
    expect(detectPattern([card('H', 'A', 0), card('S', 'A', 0)]).type).toBe('MIXED');
    expect(
      detectPattern([card('H', 'A', 0), card('H', 'A', 1), card('H', 'A', 2)]).type,
    ).toBe('TRIPLE');
    expect(detectPattern([card('H', 'A', 0), card('H', 'A', 1), card('H', 'K', 0)]).type).toBe(
      'MIXED',
    );
    expect(detectPattern([card('H', 'A', 0)]).type).toBe('SINGLE');
  });
});

describe('跟牌校验', () => {
  const hand = [card('H', '3'), card('H', '4'), card('S', '3'), card('C', '7')];

  it('有首家花色必须跟，张数相同', () => {
    const lead = leadInfoOf([card('H', '9'), card('H', '8')], ctx);
    expect(lead.suit).toBe('H');
    expect(() =>
      validateFollow(hand, [card('H', '3'), card('H', '4')], lead, ctx, rules),
    ).not.toThrow();
    expect(() =>
      validateFollow(hand, [card('H', '3'), card('S', '3')], lead, ctx, rules),
    ).toThrow();
  });

  it('不要求同牌型：可以拆对子出散牌', () => {
    const lead = leadInfoOf([card('H', 'A', 0), card('H', 'A', 1)], ctx);
    // 手上有两张红桃散牌，跟出去合法
    expect(() =>
      validateFollow(hand, [card('H', '3'), card('H', '4')], lead, ctx, rules),
    ).not.toThrow();
  });

  it('该花色不足时必须先出光该花色', () => {
    const lead = leadInfoOf([card('H', '9'), card('H', '8'), card('H', '7')], ctx);
    expect(() =>
      validateFollow(hand, [card('H', '3'), card('H', '4'), card('C', '7')], lead, ctx, rules),
    ).not.toThrow();
    expect(() =>
      validateFollow(hand, [card('H', '3'), card('C', '7'), card('S', '3')], lead, ctx, rules),
    ).toThrow();
  });

  it('断门可垫主牌（v1.2 确认）', () => {
    const voidHand = [card('S', '3'), card('C', '7'), card('C', '8')];
    const lead = leadInfoOf([card('H', '9'), card('H', '8')], ctx);
    expect(() =>
      validateFollow(voidHand, [card('S', '3'), card('C', '7')], lead, ctx, rules),
    ).not.toThrow();
  });

  it('主牌不够时必须把主牌全出光', () => {
    const trumpLead = leadInfoOf([card('S', 'A'), card('S', 'K'), card('S', 'Q')], ctx);
    const shortHand = [card('S', '4'), card('H', '9')];
    expect(() =>
      validateFollow(shortHand, [card('S', '4'), card('H', '9')], trumpLead, ctx, rules),
    ).toThrow(/3 cards/);

    const three = [card('S', '4'), card('H', '9'), card('C', '2')];
    expect(() =>
      validateFollow(three, [card('S', '4'), card('H', '9'), card('C', '2')], trumpLead, ctx, rules),
    ).not.toThrow();
  });
});

describe('一墩结算', () => {
  const pairA = [card('H', 'A', 0), card('H', 'A', 1)];
  const pairK = [card('H', 'K', 0), card('H', 'K', 1)];
  const pairTrump3 = [card('S', '3', 0), card('S', '3', 1)];

  it('大对子压小对子', () => {
    const result = resolveTrick(
      [
        { seat: 0, cards: pairA },
        { seat: 1, cards: pairK },
      ],
      ctx,
    );
    expect(result.winnerSeat).toBe(0);
    expect(result.pattern.type).toBe('PAIR');
  });

  it('主牌对子毙掉副牌对子', () => {
    const result = resolveTrick(
      [
        { seat: 0, cards: pairA },
        { seat: 1, cards: pairK },
        { seat: 2, cards: pairTrump3 },
      ],
      ctx,
    );
    expect(result.winnerSeat).toBe(2);
  });

  it('牌型不同不能大过：两散牌压不了对子', () => {
    const result = resolveTrick(
      [
        { seat: 0, cards: pairA },
        { seat: 1, cards: [card('S', '2', 0), card('S', '3', 0)] },
      ],
      ctx,
    );
    expect(result.winnerSeat).toBe(0);
  });

  it('同等大小先出者大', () => {
    const result = resolveTrick(
      [
        { seat: 0, cards: [card('H', '9', 0)] },
        { seat: 1, cards: [card('H', '9', 1)] },
      ],
      ctx,
    );
    expect(result.winnerSeat).toBe(0);
  });

  it('主牌单张压副牌单张', () => {
    const result = resolveTrick(
      [
        { seat: 0, cards: [card('H', 'A')] },
        { seat: 1, cards: [card('S', '3')] },
      ],
      ctx,
    );
    expect(result.winnerSeat).toBe(1);
  });
});

describe('亮主与定花色', () => {
  it('大王之后第一张非王牌定花色', () => {
    const deckOrder = [
      card('C', '3'),
      card('J', 'BJ'),
      card('S', '7'),
      card('H', '4'),
    ];
    const bottom = [card('D', '6')];
    const outcome = resolveDeclaration(
      deckOrder,
      4,
      bottom,
      [{ seat: 1 as Seat, count: 1, cardId: card('J', 'BJ').id }],
      rules,
    );
    expect(outcome?.trumpSuit).toBe('S');
    expect(outcome?.dealerSeat).toBe(1);
  });

  it('大王后面连续是王则继续顺延', () => {
    const deckOrder = [
      card('J', 'BJ'),
      card('J', 'SJ'),
      card('D', '9'),
    ];
    const outcome = resolveDeclaration(
      deckOrder,
      3,
      [card('C', '3')],
      [{ seat: 0 as Seat, count: 1, cardId: card('J', 'BJ').id }],
      rules,
    );
    expect(outcome?.trumpSuit).toBe('D');
  });

  it('亮牌后已无牌则用底牌第一张非王牌', () => {
    const deckOrder = [card('C', '3'), card('H', '4'), card('J', 'BJ')];
    const outcome = resolveDeclaration(
      deckOrder,
      3,
      [card('J', 'SJ'), card('D', '6')],
      [{ seat: 2 as Seat, count: 1, cardId: card('J', 'BJ').id }],
      rules,
    );
    expect(outcome?.trumpSuit).toBe('D');
    expect(outcome?.reason).toBe('bottom');
  });

  it('完全无人亮主 → 重新发牌', () => {
    const outcome = resolveDeclaration([card('C', '3')], 1, [card('H', '3')], [], rules);
    expect(outcome).toBeUndefined();
  });

  it('反主必须张数更多', () => {
    const hand = [card('J', 'BJ', 0), card('J', 'BJ', 1)];
    expect(() =>
      validateDeclare(hand, [card('J', 'BJ', 0).id], { seat: 0, count: 1, cardId: 'x' }, rules),
    ).toThrow();
    expect(
      validateDeclare(
        hand,
        [card('J', 'BJ', 0).id, card('J', 'BJ', 1).id],
        { seat: 0, count: 1, cardId: 'x' },
        rules,
      ),
    ).toBe(2);
  });

  it('反主锚点 = 发牌顺序里最后一张大王（与提交数组顺序无关）', () => {
    const bj0 = card('J', 'BJ', 0);
    const bj1 = card('J', 'BJ', 1);
    const deckOrder = [
      card('C', '3'),
      bj0,
      card('H', '4'),
      bj1,
      card('D', '9'),
      card('S', '8'),
    ];
    // 正序、倒序提交都应锚定到发牌更靠后的 bj1
    expect(pickTrumpAnchorCardId(deckOrder, [bj0.id, bj1.id])).toBe(bj1.id);
    expect(pickTrumpAnchorCardId(deckOrder, [bj1.id, bj0.id])).toBe(bj1.id);
    // 单张亮主就是这张本身
    expect(pickTrumpAnchorCardId(deckOrder, [bj0.id])).toBe(bj0.id);

    const anchor = pickTrumpAnchorCardId(deckOrder, [bj1.id, bj0.id]);
    const outcome = resolveDeclaration(
      deckOrder,
      deckOrder.length,
      [card('C', '6')],
      [
        { seat: 1 as Seat, count: 1, cardId: bj0.id },
        { seat: 3 as Seat, count: 2, cardId: anchor },
      ],
      rules,
    );
    expect(outcome?.trumpSuit).toBe('D');
    expect(outcome?.dealerSeat).toBe(3);
    expect(outcome?.reason).toBe('counter');
  });

  it('最后一张大王后面是王则继续顺延到非王', () => {
    const bj0 = card('J', 'BJ', 0);
    const bj1 = card('J', 'BJ', 1);
    const sj0 = card('J', 'SJ', 0);
    const deckOrder = [bj0, card('H', '7'), bj1, sj0, card('C', '5')];
    const anchor = pickTrumpAnchorCardId(deckOrder, [bj1.id, bj0.id]);
    expect(anchor).toBe(bj1.id);
    const outcome = resolveDeclaration(
      deckOrder,
      deckOrder.length,
      [card('D', '6')],
      [
        { seat: 1 as Seat, count: 1, cardId: bj0.id },
        { seat: 2 as Seat, count: 2, cardId: anchor },
      ],
      rules,
    );
    expect(outcome?.trumpSuit).toBe('C');
  });
});

describe('升级与积分', () => {
  const base = {
    bottomPoints: 20,
    bigJokersInBottom: 0,
    dealerSeat: 0 as Seat,
    levels: ['3', '3'] as [Rank, Rank],
  };

  it('闲家<120 且未抠底：庄家升1级，盟友当庄', () => {
    const r = settleRound({ ...base, xianTrickPoints: 80, laodi: false }, rules);
    expect(r.winnerTeam).toBe(0);
    expect(r.upgradeLevels).toBe(1);
    expect(r.upgradeReason).toBe('normal');
    expect(r.newDealerSeat).toBe(2);
    expect(r.levels).toEqual(['4', '3']);
    expect(r.scoreChanges).toEqual([10, -10]);
  });

  it('闲家<120 且抠底：庄家坐庄不升级', () => {
    const r = settleRound({ ...base, xianTrickPoints: 50, laodi: true }, rules);
    // 50 + 20*2 = 90 < 120
    expect(r.xianFinal).toBe(90);
    expect(r.winnerTeam).toBe(0);
    expect(r.upgradeLevels).toBe(0);
    expect(r.newDealerSeat).toBe(2);
    expect(r.levels).toEqual(['3', '3']);
    expect(r.scoreChanges).toEqual([0, 0]);
  });

  it('闲家≥120 且未抠底：闲家坐庄不升级', () => {
    const r = settleRound({ ...base, xianTrickPoints: 150, laodi: false }, rules);
    expect(r.winnerTeam).toBe(1);
    expect(r.upgradeLevels).toBe(0);
    expect(r.newDealerSeat).toBe(1);
    expect(r.levels).toEqual(['3', '3']);
  });

  it('闲家≥120 且抠底：闲家升1级、换庄', () => {
    const r = settleRound({ ...base, xianTrickPoints: 130, laodi: true }, rules);
    expect(r.winnerTeam).toBe(1);
    expect(r.upgradeLevels).toBe(1);
    expect(r.newDealerSeat).toBe(1);
    expect(r.levels).toEqual(['3', '4']);
    expect(r.scoreChanges).toEqual([-10, 10]);
  });

  it('摘星：底牌 1 个王 = 3 级，覆盖普通 1 级', () => {
    const r = settleRound(
      { ...base, xianTrickPoints: 20, laodi: false, bigJokersInBottom: 1 },
      rules,
    );
    expect(r.upgradeLevels).toBe(3);
    expect(r.upgradeReason).toBe('zhaixing');
    expect(r.levels).toEqual(['6', '3']);
    expect(r.scoreChanges).toEqual([30, -30]);
  });

  it('摘星：底牌 2 个王 = 6 级（闲家抠底成功）', () => {
    const r = settleRound(
      { ...base, xianTrickPoints: 180, laodi: true, bigJokersInBottom: 2 },
      rules,
    );
    expect(r.upgradeLevels).toBe(6);
    expect(r.levels).toEqual(['3', '9']);
  });

  it('打完 A 才获胜：A 级赢下本局即结束', () => {
    const r = settleRound(
      { ...base, xianTrickPoints: 10, laodi: false, levels: ['A', '3'] },
      rules,
    );
    expect(r.matchOver).toBe(true);
    expect(r.matchWinner).toBe(0);
  });

  it('未到 A 不算结束', () => {
    const r = settleRound({ ...base, xianTrickPoints: 10, laodi: false }, rules);
    expect(r.matchOver).toBe(false);
  });

  it('速升：打3底牌3个大王不再升到Q，赢方直接升到J（3→J，升8级/±80）', () => {
    const r = settleRound(
      { ...base, xianTrickPoints: 20, laodi: false, bigJokersInBottom: 3 },
      rules,
    );
    expect(r.upgradeReason).toBe('fast');
    expect(r.upgradeLevels).toBe(8);
    expect(r.levels).toEqual(['J', '3']);
    expect(r.scoreChanges).toEqual([80, -80]);
    expect(r.fastPromotion).toEqual({ team: 0, from: '3', to: 'J', trigger: 'level3-jokers' });
  });

  it('速升：打3闲家≥120抠底+3大王 → 闲家方直接升到J并换庄', () => {
    const r = settleRound(
      { ...base, xianTrickPoints: 130, laodi: true, bigJokersInBottom: 3 },
      rules,
    );
    expect(r.winnerTeam).toBe(1);
    expect(r.upgradeReason).toBe('fast');
    expect(r.upgradeLevels).toBe(8);
    expect(r.levels).toEqual(['3', 'J']);
    expect(r.scoreChanges).toEqual([-80, 80]);
    expect(r.newDealerSeat).toBe(1);
    expect(r.fastPromotion).toEqual({ team: 1, from: '3', to: 'J', trigger: 'level3-jokers' });
  });

  it('速升：打3闲家<120且被抠底不升级，3大王不触发直达J', () => {
    const r = settleRound(
      { ...base, xianTrickPoints: 20, laodi: true, bottomPoints: 20, bigJokersInBottom: 3 },
      rules,
    );
    expect(r.xianFinal).toBe(60);
    expect(r.winnerTeam).toBe(0);
    expect(r.upgradeLevels).toBe(0);
    expect(r.upgradeReason).toBe('none');
    expect(r.levels).toEqual(['3', '3']);
    expect(r.fastPromotion).toBeUndefined();
  });

  it('原规则（速升关闭）：打3三王仍按摘星+9到Q，打J/A不触发回退', () => {
    const standard = withRuleMode(rules, 'standard');
    const r = settleRound(
      { ...base, xianTrickPoints: 20, laodi: false, bigJokersInBottom: 3 },
      standard,
    );
    expect(r.upgradeReason).toBe('zhaixing');
    expect(r.upgradeLevels).toBe(9);
    expect(r.levels).toEqual(['Q', '3']);
    expect(r.fastPromotion).toBeUndefined();
    const rolled = settleRound(
      {
        ...base,
        levels: ['J', '5'],
        xianTrickPoints: 130,
        laodi: true,
        bigJokersInBottom: 1,
        laodiWinningRanks: ['J'],
      },
      standard,
    );
    expect(rolled.levelRollback).toBeUndefined();
    expect(rolled.upgradeReason).toBe('zhaixing');
    expect(rolled.upgradeLevels).toBe(3);
    expect(rolled.levels).toEqual(['J', '8']);
  });

  it('速升：打J闲家用J抠底成功 → 庄家继续坐庄，庄家回3（即使闲家过线也不换庄）', () => {
    const r = settleRound(
      {
        ...base,
        levels: ['J', '5'],
        xianTrickPoints: 130,
        laodi: true,
        bigJokersInBottom: 1,
        laodiWinningRanks: ['J'],
      },
      rules,
    );
    expect(r.winnerTeam).toBe(1);
    expect(r.levelRollback).toEqual({ team: 0, from: 'J', to: '3', card: 'J' });
    expect(r.newDealerSeat).toBe(0);
    expect(r.newDealerTeam).toBe(0);
    expect(r.upgradeLevels).toBe(0);
    expect(r.upgradeReason).toBe('rollback');
    expect(r.levels).toEqual(['3', '5']);
    expect(r.scoreChanges).toEqual([0, 0]);
    expect(r.matchOver).toBe(false);
  });

  it('速升：打J闲家<120用J抠底不触发回退，按常规庄家不升、盟友坐庄', () => {
    const r = settleRound(
      { ...base, levels: ['J', '5'], xianTrickPoints: 10, laodi: true, bottomPoints: 20, laodiWinningRanks: ['J'] },
      rules,
    );
    // 10 + 20*2 = 50 < 120：闲家未过线，不触发速升回退
    expect(r.xianFinal).toBe(50);
    expect(r.winnerTeam).toBe(0);
    expect(r.levelRollback).toBeUndefined();
    expect(r.upgradeReason).toBe('none');
    expect(r.upgradeLevels).toBe(0);
    expect(r.newDealerSeat).toBe(2);
    expect(r.levels).toEqual(['J', '5']);
    expect(r.scoreChanges).toEqual([0, 0]);
  });

  it('速升：打J抠底最后一手不是J不触发回退', () => {
    const r = settleRound(
      { ...base, levels: ['J', '5'], xianTrickPoints: 130, laodi: true, laodiWinningRanks: ['Q'] },
      rules,
    );
    expect(r.levelRollback).toBeUndefined();
    expect(r.upgradeReason).toBe('normal');
    expect(r.upgradeLevels).toBe(1);
    expect(r.levels).toEqual(['J', '6']);
    expect(r.newDealerSeat).toBe(1);
  });

  it('速升：打A闲家<120用A抠底不触发回退，庄家方在A级赢下本局即打过A', () => {
    const r = settleRound(
      {
        ...base,
        levels: ['A', '4'],
        xianTrickPoints: 10,
        bottomPoints: 20,
        laodi: true,
        laodiWinningRanks: ['A'],
      },
      rules,
    );
    expect(r.xianFinal).toBe(50);
    expect(r.winnerTeam).toBe(0);
    expect(r.levelRollback).toBeUndefined();
    expect(r.upgradeReason).toBe('none');
    expect(r.levels).toEqual(['A', '4']);
    expect(r.scoreChanges).toEqual([0, 0]);
    expect(r.matchOver).toBe(true);
    expect(r.matchWinner).toBe(0);
  });

  it('速升：打J闲家≥120且用J抠底 → 庄家继续坐庄，庄家回3，不算整场结束', () => {
    const r = settleRound(
      { ...base, levels: ['J', '8'], xianTrickPoints: 130, laodi: true, laodiWinningRanks: ['J'] },
      rules,
    );
    expect(r.winnerTeam).toBe(1);
    expect(r.levelRollback).toEqual({ team: 0, from: 'J', to: '3', card: 'J' });
    expect(r.newDealerSeat).toBe(0);
    expect(r.levels).toEqual(['3', '8']);
    expect(r.matchOver).toBe(false);
  });

  it('速升：打J/A底牌3大王 + 闲家≥120抠底 → 闲家直接升J，优先于回退', () => {
    const atJ = settleRound(
      {
        ...base,
        levels: ['J', '3'],
        xianTrickPoints: 130,
        laodi: true,
        bigJokersInBottom: 3,
        laodiWinningRanks: ['J'],
      },
      rules,
    );
    expect(atJ.levelRollback).toBeUndefined();
    expect(atJ.winnerTeam).toBe(1);
    expect(atJ.newDealerSeat).toBe(1);
    expect(atJ.upgradeReason).toBe('fast');
    expect(atJ.upgradeLevels).toBe(8);
    expect(atJ.levels).toEqual(['J', 'J']);
    expect(atJ.scoreChanges).toEqual([-80, 80]);
    expect(atJ.matchOver).toBe(false);
    expect(atJ.fastPromotion).toEqual({ team: 1, from: '3', to: 'J', trigger: 'triple-joker-laodi' });

    const atA = settleRound(
      {
        ...base,
        levels: ['A', '4'],
        xianTrickPoints: 130,
        laodi: true,
        bigJokersInBottom: 3,
        laodiWinningRanks: ['A'],
      },
      rules,
    );
    expect(atA.levelRollback).toBeUndefined();
    expect(atA.winnerTeam).toBe(1);
    expect(atA.newDealerSeat).toBe(1);
    expect(atA.upgradeReason).toBe('fast');
    expect(atA.upgradeLevels).toBe(7);
    expect(atA.levels).toEqual(['A', 'J']);
    expect(atA.scoreChanges).toEqual([-70, 70]);
    expect(atA.matchOver).toBe(false);
    expect(atA.fastPromotion).toEqual({ team: 1, from: '4', to: 'J', trigger: 'triple-joker-laodi' });
  });

  it('速升：打J底牌3大王但闲家<120抠底不触发直达J，庄家不升', () => {
    const r = settleRound(
      {
        ...base,
        levels: ['J', '3'],
        xianTrickPoints: 20,
        laodi: true,
        bottomPoints: 20,
        bigJokersInBottom: 3,
        laodiWinningRanks: ['J'],
      },
      rules,
    );
    expect(r.xianFinal).toBe(60);
    expect(r.winnerTeam).toBe(0);
    expect(r.fastPromotion).toBeUndefined();
    expect(r.levelRollback).toBeUndefined();
    expect(r.upgradeLevels).toBe(0);
    expect(r.levels).toEqual(['J', '3']);
  });

  it('速升：打J/A底牌3大王且闲家已≥J，不再回退，按摘星正常升级', () => {
    const r = settleRound(
      {
        ...base,
        levels: ['J', 'Q'],
        xianTrickPoints: 130,
        laodi: true,
        bigJokersInBottom: 3,
        laodiWinningRanks: ['J'],
      },
      rules,
    );
    expect(r.levelRollback).toBeUndefined();
    expect(r.fastPromotion).toBeUndefined();
    expect(r.upgradeReason).toBe('zhaixing');
    expect(r.upgradeLevels).toBe(9);
    expect(r.levels).toEqual(['J', 'A']);
    expect(r.newDealerSeat).toBe(1);
  });

  it('速升：打A闲家过线且用A抠底 → 仍由庄家回J继续打，不算整场结束', () => {
    const r = settleRound(
      { ...base, levels: ['A', '8'], xianTrickPoints: 130, laodi: true, laodiWinningRanks: ['A'] },
      rules,
    );
    expect(r.winnerTeam).toBe(1);
    expect(r.levelRollback).toEqual({ team: 0, from: 'A', to: 'J', card: 'A' });
    expect(r.newDealerSeat).toBe(0);
    expect(r.levels).toEqual(['J', '8']);
    expect(r.matchOver).toBe(false);
    expect(r.matchWinner).toBeUndefined();
  });

  it('速升：打A普通抠底（最后一手不是A）仍按常规算，守方不换庄但闲家过线才换', () => {
    const r = settleRound(
      { ...base, levels: ['A', '8'], xianTrickPoints: 130, laodi: true, laodiWinningRanks: ['K'] },
      rules,
    );
    expect(r.levelRollback).toBeUndefined();
    expect(r.winnerTeam).toBe(1);
    expect(r.levels).toEqual(['A', '9']);
    expect(r.matchOver).toBe(false);
  });

  it('速升：打3底牌最多埋3张分牌校验', () => {
    const hand = [card('H', '3'), card('S', '4'), card('C', '6'), card('D', '7'), card('H', '5'), card('S', '10'), card('D', 'K'), card('D', '5')];
    const withFourPoints = [hand[4]!, hand[5]!, hand[6]!, hand[7]!, hand[0]!, hand[1]!];
    expect(() => validateBury(hand, withFourPoints, 6, { maxPointCards: 3 })).toThrow(/at most 3 point cards/);
    const withThreePoints = [hand[4]!, hand[5]!, hand[6]!, hand[0]!, hand[1]!, hand[2]!];
    expect(() => validateBury(hand, withThreePoints, 6, { maxPointCards: 3 })).not.toThrow();
  });

  it('速升：打3托管埋底自动把分牌限制在3张以内', () => {
    const hand = [
      card('H', '5'), card('H', '10'), card('H', 'K'),
      card('D', '5'), card('D', '10'), card('D', 'K'),
      card('S', '5'), card('S', '2'), card('J', 'BJ'), card('J', 'SJ'),
    ];
    expect(chooseAutoBury(hand, 6, ctx).filter((c) => ['5', '10', 'K'].includes(c.rank)).length).toBeGreaterThan(3);
    const limited = chooseAutoBury(hand, 6, ctx, { maxPointCards: 3 });
    expect(limited).toHaveLength(6);
    expect(limited.filter((c) => ['5', '10', 'K'].includes(c.rank))).toHaveLength(3);
  });
});

describe('摘星补牌', () => {
  it('从底牌由小到大退还，先点数后花色', () => {
    const bottom = [
      card('S', '5', 0),
      card('H', '3', 0),
      card('D', 'K', 0),
      card('C', '7', 0),
      card('S', 'A', 0),
      card('H', '4', 0),
    ];
    const returned = pickReturnCards(bottom, 2, rules);
    expect(returned.map((c) => `${c.suit}${c.rank}`)).toEqual(['H3', 'H4']);
  });

  it('5/10/K 分牌不退还，即使比非分牌小', () => {
    const bottom = [card('S', '5', 0), card('H', '10', 0), card('D', 'K', 0), card('C', '4', 0), card('S', '9', 0)];
    const returned = pickReturnCards(bottom, 2, rules);
    expect(returned.map((c) => `${c.suit}${c.rank}`)).toEqual(['C4', 'S9']);
  });

  it('大王不退还', () => {
    const bottom = [card('J', 'BJ', 0), card('H', '3', 0), card('C', '4', 0)];
    const returned = pickReturnCards(bottom, 1, rules);
    expect(returned.map((c) => c.rank)).toEqual(['3']);
  });

  it('扣王后手牌与底牌张数都不变', () => {
    const hand = [card('J', 'BJ', 0), card('H', '9'), card('C', '10')];
    const bottom = [
      card('H', '3'),
      card('C', '4'),
      card('D', '6'),
      card('S', '7'),
      card('H', '8'),
      card('D', '9'),
    ];
    const result = applyKouwang(hand, [card('J', 'BJ', 0).id], bottom, rules);

    expect(result.hand).toHaveLength(3);
    expect(result.bottom).toHaveLength(6);
    expect(bigJokerCount(result.bottom)).toBe(1);
    expect(result.returned).toHaveLength(1);
    expect(result.returned[0]?.rank).toBe('3');
    expect(bigJokerCount(result.hand)).toBe(0);
  });

  it('埋 2 个王要退 2 张最小的牌', () => {
    const hand = [card('J', 'BJ', 0), card('J', 'BJ', 1), card('H', '9')];
    const bottom = [card('D', '3'), card('C', '4'), card('S', '6'), card('H', '7')];
    const result = applyKouwang(
      hand,
      [card('J', 'BJ', 0).id, card('J', 'BJ', 1).id],
      bottom,
      rules,
    );
    expect(result.hand).toHaveLength(3);
    expect(result.bottom).toHaveLength(4);
    expect(result.returned.map((c) => c.rank)).toEqual(['3', '4']);
  });
});