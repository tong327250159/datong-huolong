import { describe, expect, it } from 'vitest';
import type { Card, Rank } from '../src/game/cards';
import { dealCards } from '../src/game/deal';
import { getRules } from '../src/game/rules';
import {
  RoundSession,
  createMatchState,
  type MatchState,
  type SessionDeps,
} from '../src/game/session';
import { teamOf, type Seat } from '../src/game/types';

const RULES = getRules();
const START_SEAT: Seat = 0;
const DEAL_WINDOW = RULES.declare.dealWindowMs;
const KOUWANG_WINDOW = RULES.zhaixing.kouwangWindowMs;

interface TimerRec {
  at: number;
  fn: () => void;
  cancelled: boolean;
}

/** 可推进的假时钟：把 setTimeout 换成本地队列，保证测试完全确定 */
class FakeClock {
  now = 1_700_000_000_000;

  timers: TimerRec[] = [];

  schedule = (fn: () => void, ms: number): (() => void) => {
    const rec: TimerRec = { at: this.now + ms, fn, cancelled: false };
    this.timers.push(rec);
    return () => {
      rec.cancelled = true;
    };
  };

  advance(ms: number): void {
    const target = this.now + ms;
    for (let guard = 0; guard < 1000; guard += 1) {
      const due = this.timers
        .filter((t) => !t.cancelled && t.at <= target)
        .sort((a, b) => a.at - b.at)[0];
      if (!due) break;
      this.now = due.at;
      due.cancelled = true;
      due.fn();
    }
    this.now = target;
  }
}

interface Frame {
  type: string;
  data: Record<string, unknown>;
  to?: Seat;
}

function createHarness(seed = 20261215, auto: boolean | ((seat: Seat) => boolean) = false, advanceDeal = true, startLevel: Rank = '4') {
  const clock = new FakeClock();
  const frames: Frame[] = [];
  const phases: string[] = [];
  const match: MatchState = createMatchState(START_SEAT, startLevel);
  let settledAt: number | undefined;

  const deps: SessionDeps = {
    now: () => clock.now,
    rules: RULES,
    emit: (type, data) => frames.push({ type, data }),
    emitTo: (seat, type, data) => {
      frames.push({ type, data, to: seat });
    },
    setPhase: (phase) => phases.push(phase),
    schedule: clock.schedule,
    nicknameOf: (seat) => `P${seat}`,
    isAutoPlay: (seat) => (typeof auto === 'function' ? auto(seat) : auto),
    seed: () => seed,
    onSettled: () => {
      settledAt = clock.now;
    },
  };

  const session = new RoundSession(deps, match);
  session.start();
  // 第一局发牌为逐批下发（发牌途中可亮主）；老用例默认先把整副发完再断言（窗口仍未到点）
  if (advanceDeal) {
    for (let i = 0; i < 120; i += 1) {
      const last = lastFrame(frames, 'game.dealt');
      if (last && last.data.dealing === false) break;
      clock.advance(150);
    }
  }
  return { clock, frames, phases, match, session, settledAt: () => settledAt };
}

function lastFrame(frames: Frame[], type: string): Frame | undefined {
  for (let i = frames.length - 1; i >= 0; i -= 1) {
    if (frames[i]?.type === type) return frames[i];
  }
  return undefined;
}

function framesOf(frames: Frame[], type: string): Frame[] {
  return frames.filter((f) => f.type === type);
}

/**
 * 从帧流还原某座位当前手牌，等价于客户端视角：
 * 收到 game.dealt 覆盖手牌，收到 game.played 删掉对应牌。
 */
function handOf(frames: Frame[], seat: Seat): Card[] {
  let hand: Card[] = [];
  for (const frame of frames) {
    if (frame.type === 'game.dealt' && frame.to === seat) {
      hand = [...(frame.data.hand as Card[])];
    } else if (frame.type === 'game.played' && frame.data.seat === seat) {
      const drop = new Set((frame.data.cards as Card[]).map((c) => c.id));
      hand = hand.filter((c) => !drop.has(c.id));
    }
  }
  return hand;
}

function seatWithBigJoker(frames: Frame[], exclude: Seat[] = []): { seat: Seat; cards: Card[] } {
  for (const seat of [0, 1, 2, 3] as Seat[]) {
    if (exclude.includes(seat)) continue;
    const hand = handOf(frames, seat);
    const jokers = hand.filter((c) => c.rank === 'BJ');
    if (jokers.length > 0) return { seat, cards: jokers };
  }
  throw new Error('no seat holds a big joker');
}

/** 走到 PLAYING：某家亮主 → 过窗口 → 庄家埋底 → 过摘星窗口 */
function driveToPlaying(h: ReturnType<typeof createHarness>) {
  const declarer = seatWithBigJoker(h.frames);
  h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
  h.clock.advance(DEAL_WINDOW);

  const dealer = h.session.dealerSeat;
  const hand = handOf(h.frames, dealer);
  const picked = hand.filter((c) => c.rank !== 'BJ').slice(0, RULES.table.dealerBurySize);
  h.session.onBury(dealer, picked.map((c) => c.id));
  h.clock.advance(KOUWANG_WINDOW);
}

describe('阶段3 · 发牌与亮主', () => {
  it('四家各 39 张、牌不重复，底牌 6 张不下发（逐批发完）', () => {
    const h = createHarness();
    // 每家最早一批只有 3 张，最终覆盖成 39 张
    const firstBatch = framesOf(h.frames, 'game.dealt').filter((f) => f.data.reason === 'new');
    expect(firstBatch).toHaveLength(4);
    expect(firstBatch.every((f) => (f.data.hand as Card[]).length === 3)).toBe(true);

    const ids = new Set<string>();
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      const seatFrames = framesOf(h.frames, 'game.dealt').filter((f) => f.to === seat);
      const last = seatFrames[seatFrames.length - 1]!;
      const hand = last.data.hand as Card[];
      expect(hand).toHaveLength(39);
      for (const card of hand) ids.add(card.id);
    }
    expect(ids.size).toBe(156);
    expect(h.session.phase).toBe('DECLARE');
  });

  it('发牌过程中就能亮主：只发了部分牌时持有大王也可提交并生效', () => {
    const h = createHarness(20261215, false, false);
    // 发第一批 3 张后先停住
    expect(h.session.phase).toBe('DECLARE');
    const dealt1 = framesOf(h.frames, 'game.dealt').find((f) => f.to === 0 && f.data.reason === 'new');
    expect((dealt1!.data.hand as Card[]).length).toBe(3);
    // 继续发几批，直到某家手里出现大王（但远未发满 39 张）
    let target: { seat: Seat; bj: Card } | undefined;
    for (let step = 0; step < 12 && !target; step += 1) {
      h.clock.advance(750);
      for (const seat of [0, 1, 2, 3] as Seat[]) {
        const hand = handOf(h.frames, seat);
        const bj = hand.find((c) => c.rank === 'BJ');
        if (bj) {
          target = { seat, bj };
          break;
        }
      }
    }
    expect(target).toBeDefined();
    const partialHand = handOf(h.frames, target!.seat);
    h.session.onDeclare(target!.seat, [target!.bj.id]);
    const declared = lastFrame(h.frames, 'game.declared');
    expect(declared).toBeDefined();
    expect(declared!.data.seat).toBe(target!.seat);
    expect(partialHand.length).toBeLessThan(39);
    h.clock.advance(DEAL_WINDOW);
    const decided = lastFrame(h.frames, 'game.trumpDecided');
    expect(decided).toBeDefined();
    expect(decided!.data.dealerSeat).toBe(target!.seat);
    expect(h.session.phase).toBe('BURY');
  });

  it('亮主后主花色 = 该大王之后第一张非王牌的花色', () => {
    const h = createHarness();
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);

    const decided = lastFrame(h.frames, 'game.trumpDecided');
    expect(decided).toBeDefined();
    expect(decided!.data.dealerSeat).toBe(declarer.seat);

    const dealt = dealCards(20261215);
    const index = dealt.deckOrder.findIndex((c) => c.id === declarer.cards[0]!.id);
    const expected = dealt.deckOrder
      .slice(index + 1, 39 * 4)
      .find((c) => c.rank !== 'BJ' && c.rank !== 'SJ');
    expect(decided!.data.trumpSuit).toBe(expected?.suit);
    expect(decided!.data.reason).toBe('declare');
    expect(h.session.phase).toBe('BURY');
  });

  it('两张大王可以反一张大王，庄家归反主方', () => {
    let seed = 1;
    let seats: { single: Seat; double: Seat } | undefined;
    for (; seed < 5000; seed += 1) {
      const dealt = dealCards(seed);
      const doubleSeat = dealt.hands.findIndex(
        (hand) => hand.filter((c) => c.rank === 'BJ').length >= 2,
      );
      const singleSeat = dealt.hands.findIndex(
        (hand, i) => i !== doubleSeat && hand.some((c) => c.rank === 'BJ'),
      );
      if (doubleSeat >= 0 && singleSeat >= 0) {
        seats = { single: singleSeat as Seat, double: doubleSeat as Seat };
        break;
      }
    }
    expect(seats).toBeDefined();

    const h = createHarness(seed);
    const single = handOf(h.frames, seats!.single).filter((c) => c.rank === 'BJ');
    const double = handOf(h.frames, seats!.double).filter((c) => c.rank === 'BJ');
    const jokerIds = double.slice(0, 2).map((c) => c.id);

    h.session.onDeclare(seats!.single, [single[0]!.id]);
    // 故意倒序提交：花色应按发牌顺序里最后一张大王（而不是数组最后一张）来定
    h.session.onDeclare(seats!.double, [...jokerIds].reverse());
    h.clock.advance(DEAL_WINDOW);

    const decided = lastFrame(h.frames, 'game.trumpDecided');
    expect(decided!.data.dealerSeat).toBe(seats!.double);
    expect(decided!.data.reason).toBe('counter');
    expect(decided!.data.bigJokerCount).toBe(2);

    const dealt = dealCards(seed);
    const anchorIndex = Math.max(...jokerIds.map((id) => dealt.deckOrder.findIndex((c) => c.id === id)));
    const expected = dealt.deckOrder
      .slice(anchorIndex + 1, 39 * 4)
      .find((c) => c.rank !== 'BJ' && c.rank !== 'SJ');
    if (expected) expect(decided!.data.trumpSuit).toBe(expected.suit);
  });

  it('无人亮主要重新发牌', () => {
    const h = createHarness();
    expect(h.session.phase).toBe('DECLARE');
    h.clock.advance(DEAL_WINDOW);

    expect(lastFrame(h.frames, 'game.redeal')).toBeDefined();
    expect(h.session.phase).toBe('DECLARE');
  });

  it('连续无人亮主超过上限时用底牌第一张非王牌兜底', () => {
    const h = createHarness();
    for (let i = 0; i <= RULES.declare.maxRedealAttempts; i += 1) {
      h.clock.advance(DEAL_WINDOW);
    }
    const decided = lastFrame(h.frames, 'game.trumpDecided');
    expect(decided).toBeDefined();
    expect(decided!.data.reason).toBe('fallback');
    expect(h.session.phase).toBe('BURY');
  });

  it('非第一局沿用第一局主花色：开局 game.dealt 就带 trumpSuit，且直接进埋底', () => {
    const h = createHarness();
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);
    const suit = h.match.trumpSuit;
    expect(suit).not.toBeNull();

    // 房间层开下一局：同一个 match 上 new 一个 RoundSession（主花色沿用、不再亮主）
    const clock2 = new FakeClock();
    const frames2: Frame[] = [];
    h.match.roundNo += 1;
    const deps2: SessionDeps = {
      now: () => clock2.now,
      rules: RULES,
      emit: (type, data) => frames2.push({ type, data }),
      emitTo: (seat, type, data) => {
        frames2.push({ type, data, to: seat });
      },
      setPhase: () => undefined,
      schedule: clock2.schedule,
      nicknameOf: (seat) => `P${seat}`,
      isAutoPlay: () => false,
      seed: () => 20261216,
      onSettled: () => undefined,
    };
    const session2 = new RoundSession(deps2, h.match);
    session2.start();

    // 4 帧「新发牌」都必须已经带上沿用的主花色（否则客户端/机器人这局会当成无主花色）
    const dealtNew = framesOf(frames2, 'game.dealt').filter((f) => f.data.reason === 'new');
    expect(dealtNew).toHaveLength(4);
    for (const frame of dealtNew) expect(frame.data.trumpSuit).toBe(suit);
    expect(frames2.some((f) => f.type === 'game.declareWindow')).toBe(false);
    expect(lastFrame(frames2, 'game.bottomTaken')).toBeDefined();
    expect(session2.phase).toBe('BURY');
  });
});

describe('阶段3 · 埋底与摘星', () => {
  it('庄家收底 45 张，埋 6 张后剩 39 张', () => {
    const h = createHarness();
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);

    const dealer = h.session.dealerSeat;
    const hand = handOf(h.frames, dealer);
    expect(hand).toHaveLength(45);
    expect(h.session.phase).toBe('BURY');

    const picked = hand.filter((c) => c.rank !== 'BJ').slice(0, 6);
    h.session.onBury(dealer, picked.map((c) => c.id));

    expect(h.session.handCounts[dealer]).toBe(39);
    expect(h.session.phase).toBe('KOUWANG');
    expect(lastFrame(h.frames, 'game.buried')?.data.bigJokers).toBe(0);
  });

  it('埋了大王要公告「XX扣了x个大王」并计入摘星', () => {
    const h = createHarness();
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);

    const dealer = h.session.dealerSeat;
    const hand = handOf(h.frames, dealer);
    const joker = hand.find((c) => c.rank === 'BJ')!;
    const picked = [joker, ...hand.filter((c) => c.id !== joker.id).slice(0, 5)];
    h.session.onBury(dealer, picked.map((c) => c.id));

    const notice = lastFrame(h.frames, 'game.buryNotice');
    expect(notice).toBeDefined();
    expect(notice!.data.count).toBe(1);
    expect(notice!.data.text).toBe(`P${dealer}扣了1个大王`);
    expect(h.session.bottomJokers).toBe(1);
  });

  it('闲家摘星：手牌张数不变，底牌大王 +1，退回来的是非王牌', () => {
    const h = createHarness();
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);

    const dealer = h.session.dealerSeat;
    const hand = handOf(h.frames, dealer);
    h.session.onBury(
      dealer,
      hand.filter((c) => c.rank !== 'BJ').slice(0, 6).map((c) => c.id),
    );

    const xianSeat = ([0, 1, 2, 3] as Seat[]).find(
      (seat) => teamOf(seat) !== teamOf(dealer) && handOf(h.frames, seat).some((c) => c.rank === 'BJ'),
    );
    expect(xianSeat).toBeDefined();

    const joker = handOf(h.frames, xianSeat!).find((c) => c.rank === 'BJ')!;
    h.session.onZhaixing(xianSeat!, [joker.id]);
    h.clock.advance(KOUWANG_WINDOW);

    const result = lastFrame(h.frames, 'game.zhaixingResult');
    expect(result).toBeDefined();
    expect(result!.data.bigJokerInBottom).toBe(1);
    expect((result!.data.moves as Array<{ seat: Seat; count: number }>)[0]).toEqual({
      seat: xianSeat,
      count: 1,
    });
    expect(h.session.handCounts[xianSeat!]).toBe(39);

    const zhaixingFrame = framesOf(h.frames, 'game.dealt').find(
      (f) => f.to === xianSeat && f.data.reason === 'zhaixing',
    );
    const returned = zhaixingFrame?.data.returned as Card[];
    expect(returned).toHaveLength(1);
    expect(returned[0]!.rank).not.toBe('BJ');
    expect(['5', '10', 'K']).not.toContain(returned[0]!.rank);
    // 有人摘星：底牌对所有人公开
    expect(result!.data.bottomRevealed).toBe(true);
    const revealed = result!.data.bottomCards as Card[];
    expect(revealed).toHaveLength(6);
    expect(revealed.filter((c) => c.rank === 'BJ')).toHaveLength(1);
  });

  it('摘星超时等于不扣，且不能重复提交', () => {
    const h = createHarness();
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);

    const dealer = h.session.dealerSeat;
    h.session.onBury(
      dealer,
      handOf(h.frames, dealer).filter((c) => c.rank !== 'BJ').slice(0, 6).map((c) => c.id),
    );

    const xianSeat = ([0, 1, 2, 3] as Seat[]).find((seat) => teamOf(seat) !== teamOf(dealer))!;
    h.session.onSkipZhaixing(xianSeat);
    expect(() => h.session.onZhaixing(xianSeat, [handOf(h.frames, xianSeat)[0]!.id])).toThrow(
      /already submitted/,
    );

    h.clock.advance(KOUWANG_WINDOW);
    expect((lastFrame(h.frames, 'game.zhaixingResult')!.data.moves as unknown[]).length).toBe(0);
    expect(h.session.phase).toBe('PLAYING');
  });
});

describe('速升规则 · 打3必扣3个大王', () => {
  it('打3时持王者必须全扣、不能跳过；全部持王者扣完后底牌3个大王、三人手牌无大王', () => {
    const h = createHarness(20261215, false, true, '3');
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);

    const dealer = h.session.dealerSeat;
    const hand = handOf(h.frames, dealer);
    const isPoint = (c: Card): boolean => c.rank === '5' || c.rank === '10' || c.rank === 'K';
    // 埋底避开大王，且优先埋非分牌（打3底牌最多埋3张分牌）
    const picked = [...hand]
      .filter((c) => c.rank !== 'BJ')
      .sort((a, b) => Number(isPoint(a)) - Number(isPoint(b)))
      .slice(0, 6);
    h.session.onBury(dealer, picked.map((c) => c.id));
    expect(h.session.phase).toBe('KOUWANG');

    const holder = seatWithBigJoker(h.frames);
    expect(() => h.session.onSkipZhaixing(holder.seat)).toThrow(/level 3 requires burying all/);
    const holderBjs = handOf(h.frames, holder.seat).filter((c) => c.rank === 'BJ');
    expect(holderBjs.length).toBeGreaterThan(0);
    if (holderBjs.length >= 2) {
      expect(() => h.session.onZhaixing(holder.seat, [holderBjs[0]!.id])).toThrow(
        /level 3 requires burying all/,
      );
    }
    h.session.onZhaixing(holder.seat, holderBjs.map((c) => c.id));

    // 其余在线持王者必须各自手动点全扣，服务端不代扣
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      if (seat === holder.seat) continue;
      const bjs = handOf(h.frames, seat).filter((c) => c.rank === 'BJ');
      if (bjs.length > 0) h.session.onZhaixing(seat, bjs.map((c) => c.id));
    }

    h.clock.advance(KOUWANG_WINDOW);
    expect(h.session.phase).toBe('PLAYING');
    const zr = lastFrame(h.frames, 'game.zhaixingResult')!;
    expect(zr.data.bigJokerInBottom).toBe(3);
    const bottom = zr.data.bottomCards as Card[];
    expect(bottom.filter((c) => c.rank === 'BJ')).toHaveLength(3);
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      expect(handOf(h.frames, seat).filter((c) => c.rank === 'BJ')).toHaveLength(0);
    }
  });

  it('0.12.1 打3在线真人拿3大王没点全扣：超时不代扣、不开局；点全扣后才进入出牌', () => {
    const isPoint = (c: Card): boolean => c.rank === '5' || c.rank === '10' || c.rank === 'K';
    let h: ReturnType<typeof createHarness> | undefined;
    let dealerWithThree: Seat | undefined;
    for (let seed = 1; seed <= 300 && !h; seed += 1) {
      const probe = createHarness(seed, false, true, '3');
      const owner = ([0, 1, 2, 3] as Seat[]).find(
        (seat) => handOf(probe.frames, seat).filter((c) => c.rank === 'BJ').length === 3,
      );
      if (owner !== undefined) {
        h = probe;
        dealerWithThree = owner;
      }
    }
    expect(h).toBeDefined();
    expect(dealerWithThree).toBeDefined();

    const declarerHand = handOf(h!.frames, dealerWithThree!);
    const declarerBj = declarerHand.find((c) => c.rank === 'BJ')!;
    h!.session.onDeclare(dealerWithThree!, [declarerBj.id]);
    h!.clock.advance(DEAL_WINDOW);
    expect(h!.session.dealerSeat).toBe(dealerWithThree);

    // 庄家拿 3 大王：埋 6 张不含大王的牌（优先非分牌，最多 3 分牌）
    const dealerHand = handOf(h!.frames, dealerWithThree!);
    const picked = [...dealerHand]
      .filter((c) => c.rank !== 'BJ')
      .sort((a, b) => Number(isPoint(a)) - Number(isPoint(b)))
      .slice(0, 6);
    h!.session.onBury(dealerWithThree!, picked.map((c) => c.id));
    expect(h!.session.phase).toBe('KOUWANG');
    expect(handOf(h!.frames, dealerWithThree!).filter((c) => c.rank === 'BJ')).toHaveLength(3);

    // 连续三个扣王窗口都不点：必须一直停在 KOUWANG，不能代扣、不能进入 PLAYING
    h!.clock.advance(KOUWANG_WINDOW * 3);
    expect(h!.session.phase).toBe('KOUWANG');
    expect(lastFrame(h!.frames, 'game.zhaixingResult')).toBeUndefined();
    expect(lastFrame(h!.frames, 'game.zhaixingSubmitted')).toBeUndefined();
    expect(h!.session.bottomJokers).toBe(0);
    expect(handOf(h!.frames, dealerWithThree!).filter((c) => c.rank === 'BJ')).toHaveLength(3);
    const extended = framesOf(h!.frames, 'game.zhaixingWindow').filter((f) => f.data.extended === true);
    expect(extended.length).toBeGreaterThanOrEqual(3);
    expect(extended.at(-1)!.data.waitingSeats).toContain(dealerWithThree);

    // 房主亲自点「全扣 3 张」后才允许开局
    const allBjIds = handOf(h!.frames, dealerWithThree!)
      .filter((c) => c.rank === 'BJ')
      .map((c) => c.id);
    h!.session.onZhaixing(dealerWithThree!, allBjIds);
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      if (seat !== dealerWithThree) h!.session.onSkipZhaixing(seat);
    }
    expect(h!.session.phase).toBe('PLAYING');
    const zr = lastFrame(h!.frames, 'game.zhaixingResult')!;
    expect(zr.data.bigJokerInBottom).toBe(3);
    expect((zr.data.bottomCards as Card[]).filter((c) => c.rank === 'BJ')).toHaveLength(3);
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      expect(handOf(h!.frames, seat).filter((c) => c.rank === 'BJ')).toHaveLength(0);
    }
  });

  it('打3扣王阶段只有主动托管/离线座位可被服务端代扣全部大王', () => {
    const isPoint = (c: Card): boolean => c.rank === '5' || c.rank === '10' || c.rank === 'K';
    const autoSeats = new Set<Seat>();
    const h = createHarness(20261215, (seat) => autoSeats.has(seat), true, '3');
    const declarer = seatWithBigJoker(h.frames);
    h.session.onDeclare(declarer.seat, [declarer.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);
    const dealer = h.session.dealerSeat;
    const picked = [...handOf(h.frames, dealer)]
      .filter((c) => c.rank !== 'BJ')
      .sort((a, b) => Number(isPoint(a)) - Number(isPoint(b)))
      .slice(0, 6);
    h.session.onBury(dealer, picked.map((c) => c.id));
    expect(h.session.phase).toBe('KOUWANG');

    const holders = ([0, 1, 2, 3] as Seat[]).filter((seat) =>
      handOf(h.frames, seat).some((c) => c.rank === 'BJ'),
    );
    expect(holders.length).toBeGreaterThan(0);
    for (const seat of holders) {
      autoSeats.add(seat);
      h.session.hurryIfAuto(seat);
    }
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      if (!holders.includes(seat)) h.session.onSkipZhaixing(seat);
    }
    expect(h.session.phase).toBe('PLAYING');
    const zr = lastFrame(h.frames, 'game.zhaixingResult')!;
    expect(zr.data.bigJokerInBottom).toBe(3);
    for (const seat of [0, 1, 2, 3] as Seat[]) {
      expect(handOf(h.frames, seat).filter((c) => c.rank === 'BJ')).toHaveLength(0);
    }
  });

  it('打3埋底超过3张分牌会被拒绝（要给扣入的大王留足非分牌退回）', () => {
    let found: { seed: number; pointIds: string[]; fillIds: string[] } | null = null;
    for (let seed = 1; seed <= 40 && !found; seed += 1) {
      const probe = createHarness(seed, false, true, '3');
      const dec = seatWithBigJoker(probe.frames);
      probe.session.onDeclare(dec.seat, [dec.cards[0]!.id]);
      probe.clock.advance(DEAL_WINDOW);
      const dealerHand = handOf(probe.frames, probe.session.dealerSeat);
      const pts = dealerHand.filter((c) => ['5', '10', 'K'].includes(c.rank));
      const fill = dealerHand.filter((c) => c.rank !== 'BJ' && !['5', '10', 'K'].includes(c.rank));
      if (pts.length >= 4 && fill.length >= 2) {
        found = {
          seed,
          pointIds: pts.slice(0, 4).map((c) => c.id),
          fillIds: fill.slice(0, 2).map((c) => c.id),
        };
      }
    }
    expect(found).not.toBeNull();
    const h = createHarness(found!.seed, false, true, '3');
    const dec = seatWithBigJoker(h.frames);
    h.session.onDeclare(dec.seat, [dec.cards[0]!.id]);
    h.clock.advance(DEAL_WINDOW);
    expect(() =>
      h.session.onBury(h.session.dealerSeat, [...found!.pointIds, ...found!.fillIds]),
    ).toThrow(/at most 3 point cards/);
    expect(h.session.phase).toBe('BURY');
  });
});

describe('阶段3 · 出牌校验', () => {
  it('不是自己的回合直接拒绝', () => {
    const h = createHarness();
    driveToPlaying(h);
    const dealer = h.session.dealerSeat;
    const other = ((dealer + 1) % 4) as Seat;
    const card = handOf(h.frames, other)[0]!;
    expect(() => h.session.onPlay(other, [card.id])).toThrow(/not your turn/);
  });

  it('出不在自己手上的牌被拒绝', () => {
    const h = createHarness();
    driveToPlaying(h);
    const dealer = h.session.dealerSeat;
    const other = ((dealer + 1) % 4) as Seat;
    const foreign = handOf(h.frames, other)[0]!;
    expect(() => h.session.onPlay(dealer, [foreign.id])).toThrow(/not in hand/);
  });

  it('有首家花色时必须跟花色', () => {
    const h = createHarness();
    driveToPlaying(h);
    const dealer = h.session.dealerSeat;
    const trumpSuit = h.session.trumpSuit!;
    const level = h.session.roundLevel;

    const leadCard = handOf(h.frames, dealer).find(
      (c) =>
        c.suit !== trumpSuit &&
        c.suit !== 'J' &&
        c.rank !== '2' &&
        c.rank !== level &&
        c.rank !== 'BJ' &&
        c.rank !== 'SJ',
    )!;
    h.session.onPlay(dealer, [leadCard.id]);

    const follower = ((dealer + 1) % 4) as Seat;
    const hand = handOf(h.frames, follower);
    const sameSuit = hand.filter(
      (c) =>
        c.suit === leadCard.suit &&
        c.rank !== '2' &&
        c.rank !== level,
    );
    const otherSuit = hand.find(
      (c) =>
        c.suit !== leadCard.suit &&
        c.suit !== 'J' &&
        c.rank !== '2' &&
        c.rank !== level,
    );

    // 有该花色却出别的花色 → 报错
    expect(sameSuit.length).toBeGreaterThan(0);
    expect(otherSuit).toBeDefined();
    expect(() => h.session.onPlay(follower, [otherSuit!.id])).toThrow(/follow lead suit/);

    // 乖乖跟同花色（不能用 2/级牌等主牌冒充跟花色）→ 通过
    h.session.onPlay(follower, [sameSuit[0]!.id]);
    expect(lastFrame(h.frames, 'game.played')?.data.seat).toBe(follower);
  });

  it('首家必须出单张/对子/三张，散牌不能领出', () => {
    const h = createHarness();
    driveToPlaying(h);
    const dealer = h.session.dealerSeat;
    const hand = handOf(h.frames, dealer);
    // 找两张不同点数的牌凑成 MIXED
    const first = hand[0]!;
    const second = hand.find((c) => c.rank !== first.rank || c.suit !== first.suit)!;
    expect(() => h.session.onPlay(dealer, [first.id, second.id])).toThrow(/single, pair or triple/);
  });
});

describe('阶段3 · 整局流程', () => {
  it('自动跑完并结算，三方分数守恒 300（允许对子/三张缩短墩数）', () => {
    const h = createHarness();
    driveToPlaying(h);

    let guard = 0;
    while (h.session.phase === 'PLAYING' && guard < 200) {
      h.clock.advance(60_000);
      guard += 1;
    }

    expect(h.session.phase).toBe('SETTLING');
    const tricks = framesOf(h.frames, 'game.trickEnd');
    expect(tricks.length).toBeGreaterThanOrEqual(Math.ceil(RULES.table.handSize / 3));
    expect(tricks.length).toBeLessThanOrEqual(RULES.table.handSize);
    expect(framesOf(h.frames, 'game.played').flatMap((f) => f.data.cards as Card[])).toHaveLength(
      RULES.table.handSize * RULES.table.players,
    );

    const settled = lastFrame(h.frames, 'game.settled');
    expect(settled).toBeDefined();
    const xianTrick = settled!.data.xianTrick as number;
    const dealerTrick = settled!.data.dealerTrick as number;
    const bottomPoints = settled!.data.bottomPoints as number;
    expect(xianTrick + dealerTrick + bottomPoints).toBe(RULES.points.totalPoints);
    expect(h.settledAt()).toBeDefined();
  });

  it('0.16.0 结算后 syncFrames 补发 game.settled（重连能看到结算与准备按钮）', () => {
    const h = createHarness();
    driveToPlaying(h);
    // 对局中同步不含结算帧
    expect(h.session.syncFrames(0).some((f) => f.type === 'game.settled')).toBe(false);

    let guard = 0;
    while (h.session.phase === 'PLAYING' && guard < 200) {
      h.clock.advance(60_000);
      guard += 1;
    }
    expect(h.session.phase).toBe('SETTLING');
    const live = lastFrame(h.frames, 'game.settled')!;
    const frames = h.session.syncFrames(2);
    expect(frames.map((f) => f.type)).toEqual(['game.dealt', 'game.sync', 'game.settled']);
    const replay = frames.find((f) => f.type === 'game.settled')!;
    expect(replay.data).toEqual(live.data);
  });

  it('重连同步 game.sync 带本局全部已出牌（供客户端记牌器还原）', () => {
    const h = createHarness();
    driveToPlaying(h);
    h.clock.advance(60_000);
    h.clock.advance(60_000);

    const playedFrames = framesOf(h.frames, 'game.played');
    expect(playedFrames.length).toBeGreaterThan(0);
    const sync = h.session.syncFrames(0).find((f) => f.type === 'game.sync');
    expect(sync).toBeDefined();
    const ids = (sync!.data.playedCards as Card[]).map((c) => c.id);
    const expected = playedFrames.flatMap((f) => (f.data.cards as Card[]).map((c) => c.id));
    expect(ids).toEqual(expected);

    let guard = 0;
    while (h.session.phase === 'PLAYING' && guard < 200) {
      h.clock.advance(60_000);
      guard += 1;
    }
    const finalSync = h.session.syncFrames(0).find((f) => f.type === 'game.sync')!;
    const all = finalSync.data.playedCards as Card[];
    expect(all).toHaveLength(RULES.table.handSize * RULES.table.players);
    expect(new Set(all.map((c) => c.id)).size).toBe(all.length);
  });

  it('结算按 120 线判胜负，升级只由「赢且未被抠底」触发', () => {
    const h = createHarness();
    driveToPlaying(h);
    let guard = 0;
    while (h.session.phase === 'PLAYING' && guard < 200) {
      h.clock.advance(60_000);
      guard += 1;
    }

    const settled = lastFrame(h.frames, 'game.settled')!.data;
    const xianFinal = settled.xianFinal as number;
    const laodi = settled.laodi as boolean;
    const jokers = settled.bottomJokers as number;
    const upgrade = settled.upgrade as { team: number; levels: number; reason: string };
    const dealerSeat = settled.dealerSeat as Seat; // 这里是下一局的庄家
    const winnerTeam = settled.winnerTeam as number;

    if (xianFinal >= 120) {
      expect(winnerTeam).not.toBe(teamOf(START_SEAT));
    } else {
      expect(winnerTeam).toBe(teamOf(START_SEAT));
    }

    if (laodi && xianFinal >= 120) {
      // 闲家抠底成功：升 3N 级或 1 级
      expect(upgrade.levels).toBe(jokers > 0 ? jokers * RULES.zhaixing.levelsPerBigJoker : 1);
    } else if (!laodi && xianFinal < 120) {
      expect(upgrade.levels).toBe(jokers > 0 ? jokers * RULES.zhaixing.levelsPerBigJoker : 1);
    } else if (laodi && xianFinal < 120) {
      // 庄家被抠底：坐庄不升级
      expect(upgrade.levels).toBe(0);
      expect(dealerSeat).toBe(START_SEAT);
    } else {
      // 闲家上台但没抠底：换庄不升级
      expect(upgrade.levels).toBe(0);
    }
  });

  it('回合内 30 秒不出牌会被托管自动打出最小合法牌', () => {
    expect(RULES.timers.turnMs).toBe(30_000);
    const h = createHarness();
    driveToPlaying(h);
    const before = framesOf(h.frames, 'game.played').length;

    h.clock.advance(29_000);
    expect(framesOf(h.frames, 'game.played').length).toBe(before);

    h.clock.advance(2_000);
    const played = framesOf(h.frames, 'game.played');
    expect(played.length).toBe(before + 1);
    expect(played[played.length - 1]!.data.auto).toBe(true);
  });

  it('整桌长时间没有动作会被判定卡死', () => {
    const h = createHarness();
    driveToPlaying(h);
    expect(h.session.isStalled).toBe(false);
    h.clock.now += 200_000;
    expect(h.session.isStalled).toBe(true);
  });
});

describe('托管/内置机器人自动动作', () => {
  it('全托管座位发牌途中就自动亮主，窗口到点自动埋底、自动跳过扣王并进入出牌', () => {
    const h = createHarness(20261215, () => true);
    expect(h.session.phase).toBe('DECLARE');

    // 发牌途中（发完时）托管座位已经出手亮主，不用等 15 秒窗口结束
    const early = lastFrame(h.frames, 'game.declared');
    expect(early).toBeDefined();
    const handBjs = ([0, 1, 2, 3] as Seat[]).map(
      (seat) => handOf(h.frames, seat).filter((c) => c.rank === 'BJ').length,
    );
    expect(early!.data.bigJokerCount).toBe(Math.max(...handBjs));

    // 窗口到点定主后进入埋底（自动埋底还要 1 秒）
    for (let i = 0; i < 120 && h.session.phase === 'DECLARE'; i += 1) h.clock.advance(200);
    expect(h.session.phase).toBe('BURY');
    expect(lastFrame(h.frames, 'game.trumpDecided')).toBeDefined();

    h.clock.advance(1_000);
    expect(lastFrame(h.frames, 'game.buried')).toBeDefined();
    expect(h.session.phase).toBe('KOUWANG');

    h.clock.advance(800);
    expect(h.session.phase).toBe('PLAYING');
    expect(lastFrame(h.frames, 'game.zhaixingResult')).toBeDefined();
  });

  it('发牌途中机器人拿到大王立刻亮主（不等发完、不等窗口结束）', () => {
    let h: ReturnType<typeof createHarness> | undefined;
    for (let seed = 1; seed < 500 && !h; seed += 1) {
      const candidate = createHarness(seed, (seat) => seat !== 0, false);
      const full = dealCards(seed);
      const humanHasBj = full.hands[0]!.some((c) => c.rank === 'BJ');
      const botHasBj = full.hands.some((hand, i) => i !== 0 && hand.some((c) => c.rank === 'BJ'));
      if (!humanHasBj && botHasBj) h = candidate;
    }
    expect(h).toBeDefined();
    expect(lastFrame(h!.frames, 'game.declared')).toBeUndefined();
    for (let i = 0; i < 80 && !lastFrame(h!.frames, 'game.declared'); i += 1) {
      h!.clock.advance(100);
    }
    const declared = lastFrame(h!.frames, 'game.declared');
    expect(declared).toBeDefined();
    // 亮主发生在发牌途中：此刻还有后续批次没发完
    const dealtSoFar = framesOf(h!.frames, 'game.dealt').filter((f) => f.to === 0);
    expect((dealtSoFar[dealtSoFar.length - 1]!.data.hand as Card[]).length).toBeLessThan(39);
    // 提交时手里已经有大王，且只亮了手里的大王
    expect(handOf(h!.frames, declared!.data.seat as Seat).some((c) => c.rank === 'BJ')).toBe(true);
  });

  it('真人座位手里有大王时，托管座位不抢亮主', () => {
    let h: ReturnType<typeof createHarness> | undefined;
    let bjId = '';
    for (let seed = 1; seed < 500; seed += 1) {
      const candidate = createHarness(seed, (seat) => seat !== 0);
      const bj = handOf(candidate.frames, 0).find((c) => c.rank === 'BJ');
      if (bj) {
        h = candidate;
        bjId = bj.id;
        break;
      }
    }
    expect(h).toBeDefined();

    // 发牌已由 createHarness 推进到发完；再等 500ms 让托管机器人的自动亮主定时器触发
    h!.clock.advance(500);
    expect(lastFrame(h!.frames, 'game.declared')).toBeUndefined();

    h!.session.onDeclare(0, [bjId]);
    h!.clock.advance(8_000);
    const decided = lastFrame(h!.frames, 'game.trumpDecided');
    expect(decided).toBeDefined();
    expect(decided!.data.dealerSeat).toBe(0);
  });
});