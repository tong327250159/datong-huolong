import { AppError } from '../protocol/errors';
import { chooseAutoBury, chooseAutoPlay } from './autoplay';
import { cardPoint, isBigJoker, removeCards, takeCards, type Card, type Rank, type Suit } from './cards';
import {
  firstNonJokerSuit,
  pickTrumpAnchorCardId,
  resolveTrumpSuitFromDeclaration,
  validateDeclare,
  type Declare,
  type DeclareReason,
} from './declare';
import { dealCards } from './deal';
import { leadInfoOf, validateFollow, type LeadInfo } from './follow';
import { detectPattern, requireLeadPattern } from './pattern';
import type { Ruleset } from './rules';
import { bottomPoints as bottomPointsOf, isLaodi, trickPoints } from './score';
import { settleRound, type SettleResult } from './settle';
import { resolveTrick, trickCards, type TrickPlay } from './trick';
import type { TrumpContext } from './trump';
import { nextSeat, opposite, teamOf, type Seat, type TeamId } from './types';
import { applyKouwang, bigJokerCount, returnableCount, validateBury } from './zhaixing';

/** 一局内部的阶段；房间层会镜像成 RoomPhase */
export type RoundPhase = 'DECLARE' | 'BURY' | 'KOUWANG' | 'PLAYING' | 'SETTLING' | 'FINISHED';

/** 跨局存续的部分：级别、积分、庄家、主花色 */
export interface MatchState {
  roundNo: number;
  levels: [Rank, Rank];
  scores: [number, number];
  dealerSeat: Seat;
  trumpSuit: Suit | null;
  matchOver: boolean;
  winnerTeam: TeamId | null;
}

export interface SessionDeps {
  now: () => number;
  rules: Ruleset;
  /** 广播（所有人可见） */
  emit: (type: string, data: Record<string, unknown>) => void;
  /** 单播（只发给某个座位，手牌唯一出口） */
  emitTo: (seat: Seat, type: string, data: Record<string, unknown>) => void;
  /** 阶段变化回写给房间 */
  setPhase: (phase: RoundPhase) => void;
  /** 定时器：返回取消函数；测试里可注入假时钟 */
  schedule: (fn: () => void, ms: number) => () => void;
  nicknameOf: (seat: Seat) => string;
  /** 该座位是否处于托管（离线 / 主动托管） */
  isAutoPlay: (seat: Seat) => boolean;
  seed: () => number;
  onSettled: (result: SettleResult, match: MatchState) => void;
}

/** 被托管时多久出一次牌，别让托管把牌局拖成 60 秒一手 */
const AUTO_PLAY_DELAY_MS = 1_500;
const AUTO_BURY_DELAY_MS = 1_000;
/** 发牌过程中每隔多久发下一批（首发主花色沿用局仍瞬时发完） */
const DEAL_BATCH_SIZE = 3;
/** 发牌阶段占亮主总窗口的比例：前 60% 时间逐批发牌，剩余 40% 留给亮主/反主 */
const DEAL_WINDOW_RATIO = 0.6;
/** 全部发完后托管机器人多久自动亮主 */
const AUTO_DECLARE_AFTER_DEAL_MS = 400;
/** 发牌途中机器人拿到能亮/能反的大王后，隔多久出手（留出真人先点的反应时间） */
const AUTO_DECLARE_THINK_MS = 900;
/** 出牌超时兜底（规则文件未配 timers.turnMs 时使用） */
const DEFAULT_TURN_MS = 30_000;
/** 摘星窗口开启后多久，托管的机器人自动表态不扣王 */
const AUTO_KOUWANG_SKIP_DELAY_MS = 800;
/** 整桌无进展后置位，由房间层回收 */
const STALL_WINDOW_MS = 180_000;

export function createMatchState(dealerSeat: Seat, start: Rank): MatchState {
  return {
    roundNo: 0,
    levels: [start, start],
    scores: [0, 0],
    dealerSeat,
    trumpSuit: null,
    matchOver: false,
    winnerTeam: null,
  };
}

export class RoundSession {
  private readonly rules: Ruleset;

  private readonly seats = [0, 1, 2, 3] as Seat[];

  private phaseValue: RoundPhase = 'DECLARE';

  private hands: Card[][] = [[], [], [], []];

  private bottom: Card[] = [];

  private deckOrder: Card[] = [];

  private level: Rank;

  private trumpSuitValue: Suit | null = null;

  private dealerSeatValue: Seat;

  private declares: Declare[] = [];

  private declareAttempt = 0;

  private kouwangIntents = new Map<Seat, string[]>();

  private kouwangMoves: Array<{ seat: Seat; count: number }> = [];

  private currentSeatValue: Seat;

  private lead: LeadInfo | undefined;

  private plays: TrickPlay[] = [];

  /** 本局所有已经亮明打出的牌（按出牌先后），重连同步给客户端做记牌器 */
  private playedHistory: Card[] = [];

  /** 0.16.0 结算帧缓存：SETTLING 期间断线重连/room.sync 时补发，避免客户端永远停在「结算中…」 */
  private settledFrame: Record<string, unknown> | undefined;

  private trickIndexValue = 0;

  private xianPointsValue = 0;

  private dealerPointsValue = 0;

  /** 每人累计抓分（按座位，含本墩分），用于座位旁展示 */
  private seatPoints: number[] = [0, 0, 0, 0];

  /** 有人摘星（大王入底）后底牌对所有人可见 */
  private bottomRevealed = false;

  private lastTrickWinner: Seat | undefined;

  private deadlineValue: number | null = null;

  private cancelTimer: (() => void) | undefined;

  /** 托管的机器人自动亮主 / 自动跳过扣王：独立于主流程计时器 */
  private declareBotTimer: (() => void) | undefined;

  private kouwangBotTimer: (() => void) | undefined;

  /** 第一局发牌过程中亮主：整副手牌先洗好，按批逐步下发给各座位 */
  private dealFullHands: Card[][] = [[], [], [], []];

  private dealTimer: (() => void) | undefined;

  private dealBatchIndex = 0;

  private dealComplete = false;

  private disposed = false;

  private progressAt: number;

  constructor(
    private readonly deps: SessionDeps,
    private readonly match: MatchState,
  ) {
    this.rules = deps.rules;
    this.level = match.levels[teamOf(match.dealerSeat)];
    this.dealerSeatValue = match.dealerSeat;
    this.currentSeatValue = match.dealerSeat;
    this.progressAt = deps.now();
  }

  // ------------------------------------------------------------- getters

  get phase(): RoundPhase {
    return this.phaseValue;
  }

  get dealerSeat(): Seat {
    return this.dealerSeatValue;
  }

  get trumpSuit(): Suit | null {
    return this.trumpSuitValue;
  }

  get roundLevel(): Rank {
    return this.level;
  }

  get currentSeat(): Seat | null {
    return this.phaseValue === 'PLAYING' ? this.currentSeatValue : null;
  }

  get deadline(): number | null {
    return this.deadlineValue;
  }

  get trickIndex(): number {
    return this.trickIndexValue;
  }

  get lastProgressAt(): number {
    return this.progressAt;
  }

  get isStalled(): boolean {
    return this.deps.now() - this.progressAt > STALL_WINDOW_MS;
  }

  get handCounts(): number[] {
    return this.hands.map((hand) => hand.length);
  }

  get bottomJokers(): number {
    return bigJokerCount(this.bottom);
  }

  get bottomRevealedValue(): boolean {
    return this.bottomRevealed;
  }

  /** 只有已公开时才对外给底牌牌面 */
  get bottomCardsView(): Card[] {
    return this.bottomRevealed ? [...this.bottom] : [];
  }

  get seatPointsView(): number[] {
    return [...this.seatPoints];
  }

  get xianPoints(): number {
    return this.xianPointsValue;
  }

  get dealerPoints(): number {
    return this.dealerPointsValue;
  }

  get matchScores(): [number, number] {
    return [this.match.scores[0], this.match.scores[1]];
  }

  get matchLevels(): [Rank, Rank] {
    return [this.match.levels[0], this.match.levels[1]];
  }

  get matchOver(): boolean {
    return this.match.matchOver;
  }

  get matchWinner(): TeamId | null {
    return this.match.winnerTeam;
  }

  get roundNo(): number {
    return this.match.roundNo;
  }

  private get ctx(): TrumpContext {
    if (!this.trumpSuitValue) {
      throw new AppError('ERR_ROOM_STATE', 'trump suit is not decided yet');
    }
    return { level: this.level, trumpSuit: this.trumpSuitValue };
  }

  // ------------------------------------------------------------- 开局

  /** 第一局要先亮主；之后主花色沿用，直接进埋底 */
  start(): void {
    // 非第一局主花色沿用：必须在发牌（emitDealt）之前恢复，否则本局 game.dealt 里
    // trumpSuit 是 null，而且后面没有 game.trumpDecided 帧，客户端/机器人会当无主花色处理
    if (this.match.trumpSuit) {
      this.trumpSuitValue = this.match.trumpSuit;
      this.dealOnce();
      this.beginBury();
      return;
    }
    // 第一局：发牌与亮主同步进行（逐批下发，途中即可亮主/反主）
    this.beginDeclare();
  }

  private dealOnce(): void {
    const dealt = dealCards(this.deps.seed(), {
      decks: this.rules.table.decks,
      players: this.rules.table.players,
      handSize: this.rules.table.handSize,
      bottomSize: this.rules.table.bottomSize,
    });
    this.hands = dealt.hands.map((hand) => [...hand]);
    this.bottom = [...dealt.bottom];
    this.deckOrder = dealt.deckOrder;
    this.emitDealt();
  }

  private emitDealt(reason: 'new' | 'bottom' | 'redeal' = 'new'): void {
    for (const seat of this.seats) {
      this.deps.emitTo(seat, 'game.dealt', {
        reason,
        hand: this.hands[seat] ?? [],
        handCount: (this.hands[seat] ?? []).length,
        level: this.level,
        trumpSuit: this.trumpSuitValue,
        dealerSeat: this.dealerSeatValue,
        bottomSize: this.rules.table.bottomSize,
      });
    }
  }

  // ------------------------------------------------------------- 亮主

  private beginDeclare(): void {
    this.phaseValue = 'DECLARE';
    this.deps.setPhase('DECLARE');
    this.declares = [];
    this.dealComplete = false;
    this.dealBatchIndex = 0;
    this.cancelDeclareBot();
    this.cancelDealTimer();

    // 先洗好并切好整副牌，再按批发给四家；玩家在发牌途中就能亮主/反主
    const dealt = dealCards(this.deps.seed(), {
      decks: this.rules.table.decks,
      players: this.rules.table.players,
      handSize: this.rules.table.handSize,
      bottomSize: this.rules.table.bottomSize,
    });
    this.deckOrder = dealt.deckOrder;
    this.bottom = [...dealt.bottom];
    this.dealFullHands = dealt.hands.map((hand) => [...hand]);
    this.hands = this.seats.map(() => []);
    this.bottom = [...dealt.bottom];

    const windowMs = this.rules.declare.dealWindowMs;
    this.deadlineValue = this.deps.now() + windowMs;
    this.deps.emit('game.declareWindow', {
      deadline: this.deadlineValue,
      windowMs,
      attempt: this.declareAttempt,
      mode: 'duringDeal',
      rule: '发牌过程中可随时用大王亮主，两张大王反主',
    });
    this.scheduleAction(windowMs, () => {
      this.finishDeclare();
    });

    // 立即发第一批，剩余批次按间隔持续下发
    this.dealNextBatch();
    const batchCount = Math.ceil(this.rules.table.handSize / DEAL_BATCH_SIZE);
    const dealDuration = Math.floor(windowMs * DEAL_WINDOW_RATIO);
    const interval = Math.max(50, Math.floor(dealDuration / Math.max(1, batchCount - 1)));
    this.scheduleDealStep(interval);
    this.touch();
  }

  private dealNextBatch(): void {
    const batchSize = this.dealBatchSize();
    let changed = false;
    for (const seat of this.seats) {
      const full = this.dealFullHands[seat] ?? [];
      const current = this.hands[seat] ?? [];
      if (current.length >= full.length) continue;
      const next = full.slice(current.length, current.length + batchSize);
      this.hands[seat] = [...current, ...next];
      changed = true;
    }
    if (!changed) {
      this.dealComplete = true;
      return;
    }
    const handsDone = this.seats.every(
      (seat) => (this.hands[seat]?.length ?? 0) >= (this.dealFullHands[seat]?.length ?? 0),
    );
    const reason = this.dealBatchIndex === 0 ? 'new' : 'deal';
    for (const seat of this.seats) {
      const hand = this.hands[seat] ?? [];
      this.deps.emitTo(seat, 'game.dealt', {
        reason,
        hand,
        handCount: hand.length,
        dealing: !handsDone,
        progress: `${hand.length}/${this.rules.table.handSize}`,
        level: this.level,
        trumpSuit: null,
        dealerSeat: this.dealerSeatValue,
        bottomSize: this.rules.table.bottomSize,
      });
    }
    this.dealBatchIndex += 1;
    if (handsDone) {
      this.dealComplete = true;
      // 发完最后一批：给机器人（以及还没点的真人）留一小段收尾时间
      this.cancelDeclareBot();
      this.declareBotTimer = this.deps.schedule(() => {
        this.declareBotTimer = undefined;
        if (this.disposed || this.phaseValue !== 'DECLARE') return;
        this.botDeclareNow(false);
      }, AUTO_DECLARE_AFTER_DEAL_MS);
    } else {
      // 发牌途中：机器人拿到能亮/能反的大王就会出手（真人手里有更大的牌时先让真人）
      this.scheduleBotDeclareThink(AUTO_DECLARE_THINK_MS);
    }
    this.touch();
  }

  private dealBatchSize(): number {
    return Math.max(1, Math.min(DEAL_BATCH_SIZE, this.rules.table.handSize));
  }

  private scheduleDealStep(intervalMs: number): void {
    if (this.disposed) return;
    this.cancelDealTimer();
    this.dealTimer = this.deps.schedule(() => {
      this.dealTimer = undefined;
      if (this.disposed || this.phaseValue !== 'DECLARE' || this.dealComplete) return;
      this.dealNextBatch();
      if (!this.dealComplete) this.scheduleDealStep(intervalMs);
    }, intervalMs);
  }

  /** 到点收尾时若还有未发完的牌，一次性补齐（防御性兜底） */
  private flushRemainingDeal(): void {
    if (this.dealComplete) return;
    this.cancelDealTimer();
    for (const seat of this.seats) {
      this.hands[seat] = [...(this.dealFullHands[seat] ?? [])];
    }
    this.dealComplete = true;
    for (const seat of this.seats) {
      const hand = this.hands[seat] ?? [];
      this.deps.emitTo(seat, 'game.dealt', {
        reason: 'deal',
        hand,
        handCount: hand.length,
        dealing: false,
        progress: `${hand.length}/${this.rules.table.handSize}`,
        level: this.level,
        trumpSuit: null,
        dealerSeat: this.dealerSeatValue,
        bottomSize: this.rules.table.bottomSize,
      });
    }
  }

  private cancelDealTimer(): void {
    if (this.dealTimer) {
      this.dealTimer();
      this.dealTimer = undefined;
    }
  }

  /**
   * 托管座位（内置机器人 / 离线托管）亮主/反主，发牌途中也会出手：
   * - 只要手里的大王能压过当前最高（没人亮 1 张就能亮；反主必须比当前张数多）就出手，
   *   出手时把手里能拿的大王一次全亮（同张数后亮不算反主，所以多亮不吃亏）；
   * - 非托管真人手里已有能亮/能反的大王时先让真人出手（force=false）；
   * - force=true 只在亮主窗口收尾时用：真人一直没点，就让机器人接一手，避免白白重发。
   * 返回是否真的亮了出去。
   */
  private botDeclareNow(force: boolean): boolean {
    if (this.phaseValue !== 'DECLARE' || this.disposed) return false;
    const top = this.declares[this.declares.length - 1];
    const topCount = top?.count ?? 0;
    const bjsOf = (seat: Seat): Card[] => (this.hands[seat] ?? []).filter((card) => card.rank === 'BJ');
    const eligible = this.seats.filter((seat) => {
      if (seat === top?.seat) return false;
      if (!this.deps.isAutoPlay(seat)) return false;
      return bjsOf(seat).length > topCount;
    });
    if (eligible.length === 0) return false;
    if (!force) {
      const humanAble = this.seats.some(
        (seat) => !this.deps.isAutoPlay(seat) && bjsOf(seat).length > topCount,
      );
      if (humanAble) return false;
    }
    // 挑手里大王最多的托管座位（一样多取座位号小的），一次全亮
    let pick: Seat | undefined;
    let pickCount = 0;
    for (const seat of eligible) {
      const n = bjsOf(seat).length;
      if (n > pickCount) {
        pick = seat;
        pickCount = n;
      }
    }
    if (pick === undefined) return false;
    const ids = bjsOf(pick).map((card) => card.id);
    try {
      this.onDeclare(pick, ids);
      return true;
    } catch {
      return false;
    }
  }

  /** 安排一次「机器人想一想」：已有待执行的思考定时器就不重复排（发牌批次比思考间隔密） */
  private scheduleBotDeclareThink(delayMs: number): void {
    if (this.declareBotTimer || this.disposed || this.phaseValue !== 'DECLARE') return;
    this.declareBotTimer = this.deps.schedule(() => {
      this.declareBotTimer = undefined;
      if (this.disposed || this.phaseValue !== 'DECLARE') return;
      this.botDeclareNow(false);
    }, delayMs);
  }

  onDeclare(seat: Seat, cardIds: readonly string[]): void {
    this.requirePhase('DECLARE');
    const hand = this.hands[seat] ?? [];
    const current = this.declares[this.declares.length - 1];
    const count = validateDeclare(hand, cardIds, current, this.rules);
    // 反主时用「发牌顺序里最后一张大王」定花色（不是客户端数组顺序，用户 2026-12-16 口径）
    const cardId =
      this.rules.declare.trumpAnchorForCounter === 'lastSubmitted'
        ? (cardIds[cardIds.length - 1] as string)
        : pickTrumpAnchorCardId(this.deckOrder, cardIds);

    const declare: Declare = { seat, count, cardId };
    this.declares.push(declare);

    this.deps.emit('game.declared', {
      seat,
      bigJokerCount: count,
      isCounter: this.declares.length > 1,
      nick: this.deps.nicknameOf(seat),
    });
    this.touch();
  }

  private finishDeclare(): void {
    if (this.phaseValue !== 'DECLARE') return;
    this.cancelDeclareBot();
    this.cancelDealTimer();
    this.flushRemainingDeal();

    // 窗口到点还无人亮主：先让手里有大王的机器人/托管位兜底接一手（真人一直没点）
    if (this.declares.length === 0) this.botDeclareNow(true);
    const winning = this.pickWinningDeclare();
    if (!winning) {
      this.redealOrFallback();
      return;
    }

    const dealtCount = this.rules.table.players * this.rules.table.handSize;
    const direct = resolveTrumpSuitFromDeclaration(this.deckOrder, dealtCount, winning.cardId);
    const fallbackSuit = firstNonJokerSuit(this.bottom);
    const suit = direct ?? fallbackSuit ?? this.rules.trump.suitOrderDesc[0];
    const reason: DeclareReason =
      direct !== undefined
        ? this.declares.length > 1
          ? 'counter'
          : 'declare'
        : 'bottom';

    this.trumpSuitValue = suit;
    this.dealerSeatValue = winning.seat;
    // 庄家换人后，级牌要跟着庄家方的级别走
    this.level = this.match.levels[teamOf(winning.seat)];
    this.match.trumpSuit = suit;
    this.match.dealerSeat = winning.seat;

    this.deps.emit('game.trumpDecided', {
      trumpSuit: suit,
      dealerSeat: winning.seat,
      reason,
      bigJokerCount: winning.count,
    });
    this.touch();
    this.beginBury();
  }

  /** 张数最多者胜；同张数取最后一次（后亮压先亮） */
  private pickWinningDeclare(): Declare | undefined {
    let best: Declare | undefined;
    for (const declare of this.declares) {
      if (!best || declare.count >= best.count) best = declare;
    }
    return best;
  }

  private redealOrFallback(): void {
    this.declareAttempt += 1;
    if (this.declareAttempt > this.rules.declare.maxRedealAttempts) {
      // 兜底：底牌第一张非王牌定花色，庄家由房主（座位最小者）担任，保证牌局能继续
      const suit = firstNonJokerSuit(this.bottom) ?? this.rules.trump.suitOrderDesc[0];
      this.trumpSuitValue = suit;
      this.dealerSeatValue = 0;
      this.level = this.match.levels[teamOf(0)];
      this.match.trumpSuit = suit;
      this.match.dealerSeat = 0;
      this.deps.emit('game.trumpDecided', {
        trumpSuit: suit,
        dealerSeat: 0,
        reason: 'fallback',
        bigJokerCount: 0,
      });
      this.touch();
      this.beginBury();
      return;
    }

    this.deps.emit('game.redeal', { attempt: this.declareAttempt });
    this.beginDeclare();
  }

  // ------------------------------------------------------------- 埋底

  private beginBury(): void {
    this.phaseValue = 'BURY';
    this.deps.setPhase('BURY');

    // 庄家收底：手牌 39 + 6 = 45
    const hand = [...(this.hands[this.dealerSeatValue] ?? []), ...this.bottom];
    this.hands[this.dealerSeatValue] = hand;
    this.bottom = [];

    this.deps.emitTo(this.dealerSeatValue, 'game.dealt', {
      reason: 'bottom',
      hand,
      handCount: hand.length,
      level: this.level,
      trumpSuit: this.trumpSuitValue,
      dealerSeat: this.dealerSeatValue,
      mustBury: this.rules.table.dealerBurySize,
    });
    this.deps.emit('game.bottomTaken', {
      seat: this.dealerSeatValue,
      handCount: hand.length,
      buryCount: this.rules.table.dealerBurySize,
    });

    const windowMs = 30_000;
    this.deadlineValue = this.deps.now() + windowMs;
    this.scheduleAction(this.deps.isAutoPlay(this.dealerSeatValue) ? AUTO_BURY_DELAY_MS : windowMs, () => {
      this.autoBury();
    });
    this.touch();
  }

  onBury(seat: Seat, cardIds: readonly string[]): void {
    this.requirePhase('BURY');
    if (seat !== this.dealerSeatValue) {
      throw new AppError('ERR_ROOM_STATE', 'only dealer can bury');
    }
    const hand = this.hands[seat] ?? [];
    const cards = takeCards(hand, cardIds);
    validateBury(
      hand,
      cards,
      this.rules.table.dealerBurySize,
      this.isForcedBigJokerLevel()
        ? { maxPointCards: this.rules.table.dealerBurySize - this.rules.table.decks }
        : undefined,
    );

    this.hands[seat] = removeCards(hand, cardIds);
    this.bottom = cards;

    const jokers = bigJokerCount(cards);
    // 手牌从 45 变回 39，必须重新下发一次，否则客户端还留着埋掉的牌
    this.deps.emitTo(seat, 'game.dealt', {
      reason: 'bury',
      hand: this.hands[seat] ?? [],
      handCount: this.hands[seat]?.length ?? 0,
      level: this.level,
      trumpSuit: this.trumpSuitValue,
      dealerSeat: this.dealerSeatValue,
    });
    const notifyReveal = this.rules.zhaixing.revealBottomOnZhaixing !== false;
    if (jokers > 0 && notifyReveal) this.bottomRevealed = true;
    this.deps.emit('game.buried', {
      seat,
      bigJokers: jokers,
      handCount: this.hands[seat]?.length ?? 0,
      bottomRevealed: this.bottomRevealed,
      ...(this.bottomRevealed ? { bottomCards: this.bottom } : {}),
    });
    if (jokers > 0 && this.rules.zhaixing.notifyOnBury) {
      this.deps.emit('game.buryNotice', {
        seat,
        count: jokers,
        text: `${this.deps.nicknameOf(seat)}扣了${jokers}个大王`,
      });
    }
    this.touch();
    this.beginKouwang();
  }

  private autoBury(): void {
    if (this.phaseValue !== 'BURY') return;
    const seat = this.dealerSeatValue;
    const hand = this.hands[seat] ?? [];
    const cards = chooseAutoBury(
      hand,
      this.rules.table.dealerBurySize,
      this.ctx,
      this.isForcedBigJokerLevel()
        ? { maxPointCards: this.rules.table.dealerBurySize - this.rules.table.decks }
        : undefined,
    );
    this.onBury(seat, cards.map((card) => card.id));
  }

  // ------------------------------------------------------------- 摘星

  /** 速升规则（打 3）：所有大王必须扣入底牌 */
  private isForcedBigJokerLevel(): boolean {
    const fast = this.rules.fastLevel;
    return fast?.enabled === true && !!fast?.forceAllBigJokersAtLevel && this.level === fast.forceAllBigJokersAtLevel;
  }

  private beginKouwang(): void {
    this.phaseValue = 'KOUWANG';
    this.deps.setPhase('KOUWANG');
    this.kouwangIntents = new Map();
    this.kouwangMoves = [];

    const windowMs = this.kouwangWindowMs();
    this.deadlineValue = this.deps.now() + windowMs;
    this.deps.emit('game.zhaixingWindow', {
      deadline: this.deadlineValue,
      windowMs,
      bigJokerInBottom: bigJokerCount(this.bottom),
      hint: this.isForcedBigJokerLevel()
        ? '速升规则·打3：手里的大王必须全部扣入底牌（必须点「全扣」才能开始；超时不会代扣），系统退还同张数非分牌；3 王入底赢方直接升 J'
        : '手上大王可扣入底牌，系统按从小到大退还同样张数的非分牌（不换 5/10/K）；有人扣王时底牌公开；超时视为不扣',
    });
    this.scheduleAction(windowMs, () => {
      this.onKouwangTimeout();
    });
    // 托管的机器人/离线座位自动表态：打 3 时强制执行全部大王，其余级别跳过扣王
    this.cancelKouwangBot();
    this.kouwangBotTimer = this.deps.schedule(() => {
      this.kouwangBotTimer = undefined;
      if (this.disposed || this.phaseValue !== 'KOUWANG') return;
      const forced = this.isForcedBigJokerLevel();
      for (const seat of this.seats) {
        if (this.phaseValue !== 'KOUWANG') break;
        if (!this.deps.isAutoPlay(seat) || this.kouwangIntents.has(seat)) continue;
        if (forced) {
          const bjIds = (this.hands[seat] ?? []).filter(isBigJoker).map((card) => card.id);
          if (bjIds.length > 0) this.onZhaixing(seat, bjIds);
          else this.onSkipZhaixing(seat);
        } else {
          this.onSkipZhaixing(seat);
        }
      }
    }, AUTO_KOUWANG_SKIP_DELAY_MS);
    this.touch();
  }

  onZhaixing(seat: Seat, cardIds: readonly string[]): void {
    this.requirePhase('KOUWANG');
    if (this.kouwangIntents.has(seat)) {
      throw new AppError('ERR_ROOM_STATE', 'zhaixing already submitted');
    }
    const hand = this.hands[seat] ?? [];
    if (this.isForcedBigJokerLevel()) {
      const handBjIds = hand.filter(isBigJoker).map((card) => card.id);
      if (handBjIds.length > 0) {
        const want = new Set(handBjIds);
        const seen = new Set(cardIds);
        if (
          cardIds.length !== handBjIds.length ||
          seen.size !== cardIds.length ||
          cardIds.some((id) => !want.has(id))
        ) {
          throw new AppError(
            'ERR_ILLEGAL_PLAY',
            `level 3 requires burying all ${handBjIds.length} big joker(s) in hand`,
          );
        }
      }
    }
    if (cardIds.length === 0) {
      this.kouwangIntents.set(seat, []);
      this.maybeCloseKouwang();
      return;
    }
    if (cardIds.length > this.rules.zhaixing.maxBigJokersPerPlayer) {
      throw new AppError('ERR_ILLEGAL_PLAY', 'too many big jokers');
    }

    const cards = takeCards(hand, cardIds);
    for (const card of cards) {
      if (card.rank !== 'BJ') {
        throw new AppError('ERR_UNSUPPORTED_RULE', 'only big joker can be buried');
      }
    }
    // 底牌里必须有足够的非王牌、非分牌可以退回来，否则手牌会变少或换走分牌
    const returnable = returnableCount(this.bottom);
    if (returnable < cardIds.length) {
      throw new AppError('ERR_ILLEGAL_PLAY', 'bottom has not enough non-point cards to return');
    }

    this.kouwangIntents.set(seat, [...cardIds]);
    this.deps.emit('game.zhaixingSubmitted', {
      seat,
      count: cardIds.length,
      nick: this.deps.nicknameOf(seat),
    });
    this.touch();
    this.maybeCloseKouwang();
  }

  onSkipZhaixing(seat: Seat): void {
    this.requirePhase('KOUWANG');
    if (this.kouwangIntents.has(seat)) return;
    if (this.isForcedBigJokerLevel()) {
      const bjCount = (this.hands[seat] ?? []).filter(isBigJoker).length;
      if (bjCount > 0) {
        throw new AppError(
          'ERR_ILLEGAL_PLAY',
          `level 3 requires burying all ${bjCount} big joker(s) in hand`,
        );
      }
    }
    this.kouwangIntents.set(seat, []);
    this.touch();
    this.maybeCloseKouwang();
  }

  /** 四人全部表态就提前关窗，不必等满 15 秒 */
  private maybeCloseKouwang(): void {
    if (this.kouwangIntents.size >= this.seats.length) {
      this.closeKouwang();
    }
  }

  private kouwangWindowMs(): number {
    const raw = this.rules.zhaixing.kouwangWindowMs;
    return typeof raw === 'number' && Number.isFinite(raw) && raw > 0 ? raw : 15_000;
  }

  /** 速升打3：尚未表态且手里仍有大王的座位（onlineOnly=true 时排除当前托管/离线座位） */
  private pendingForcedKouwangSeats(onlineOnly: boolean): Seat[] {
    return this.seats.filter((seat) => {
      if (this.kouwangIntents.has(seat)) return false;
      if (!(this.hands[seat] ?? []).some(isBigJoker)) return false;
      return onlineOnly ? !this.deps.isAutoPlay(seat) : true;
    });
  }

  /**
   * 0.12.1 修复：速升打3时，在线真人持王者必须在窗口内亲自点「全扣」。
   * 超时不代扣、不自动开局，而是延长窗口并广播新截止时间；只有托管/离线座位才由服务端代扣。
   */
  private onKouwangTimeout(): void {
    if (this.phaseValue !== 'KOUWANG') return;
    if (this.isForcedBigJokerLevel()) {
      const waiting = this.pendingForcedKouwangSeats(true);
      if (waiting.length > 0) {
        const windowMs = this.kouwangWindowMs();
        this.deadlineValue = this.deps.now() + windowMs;
        this.deps.emit('game.zhaixingWindow', {
          deadline: this.deadlineValue,
          windowMs,
          bigJokerInBottom: bigJokerCount(this.bottom),
          extended: true,
          waitingSeats: waiting,
          hint: '速升规则·打3：还有在线玩家的大王没有扣入底牌，必须点「全扣」后才能开始出牌；本轮不代扣',
        });
        this.touch();
        this.scheduleAction(windowMs, () => {
          this.onKouwangTimeout();
        });
        return;
      }
      // 尚未表态的在线玩家手里已经没有大王：无需其表态，继续结算本次扣王
    }
    this.closeKouwang();
  }

  private closeKouwang(): void {
    if (this.phaseValue !== 'KOUWANG') return;
    // 双重保险：只要还有在线、非托管且未表态的持王玩家，绝不关窗、绝不代扣、绝不进入出牌
    if (this.isForcedBigJokerLevel() && this.pendingForcedKouwangSeats(true).length > 0) {
      this.onKouwangTimeout();
      return;
    }
    this.cancelAction();
    this.cancelKouwangBot();

    // 速升规则（打 3）：只对托管/离线未表态的持王座位代扣全部大王，保证 3 王全部入底。
    if (this.isForcedBigJokerLevel()) {
      for (const seat of this.seats) {
        if (this.kouwangIntents.has(seat)) continue;
        const bjIds = (this.hands[seat] ?? []).filter(isBigJoker).map((card) => card.id);
        if (bjIds.length > 0) {
          this.kouwangIntents.set(seat, bjIds);
          this.deps.emit('game.zhaixingSubmitted', {
            seat,
            count: bjIds.length,
            nick: this.deps.nicknameOf(seat),
          });
        }
      }
    }

    const dealerTeam = teamOf(this.dealerSeatValue);
    const order = [...this.seats].sort((a, b) => {
      const ta = teamOf(a) === dealerTeam ? 1 : 0;
      const tb = teamOf(b) === dealerTeam ? 1 : 0;
      // 闲家先补牌，庄家方后补
      if (ta !== tb) return ta - tb;
      return a - b;
    });

    for (const seat of order) {
      const ids = this.kouwangIntents.get(seat);
      if (!ids || ids.length === 0) continue;
      // 前面的玩家可能已经把可退的非分牌换走，这里再兜一次
      const returnable = returnableCount(this.bottom);
      if (returnable < ids.length) {
        this.deps.emit('game.zhaixingRejected', { seat, reason: 'not_enough_cards' });
        continue;
      }
      this.bottomRevealed = true;
      const hand = this.hands[seat] ?? [];
      const result = applyKouwang(hand, ids, this.bottom, this.rules);
      this.hands[seat] = result.hand;
      this.bottom = result.bottom;
      this.kouwangMoves.push({ seat, count: ids.length });
      this.deps.emitTo(seat, 'game.dealt', {
        reason: 'zhaixing',
        hand: result.hand,
        handCount: result.hand.length,
        returned: result.returned,
        level: this.level,
        trumpSuit: this.trumpSuitValue,
        dealerSeat: this.dealerSeatValue,
      });
    }

    this.deadlineValue = null;
    this.deps.emit('game.zhaixingResult', {
      moves: this.kouwangMoves,
      bigJokerInBottom: bigJokerCount(this.bottom),
      bottomRevealed: this.bottomRevealed,
      ...(this.bottomRevealed ? { bottomCards: this.bottom } : {}),
    });
    this.touch();
    this.beginPlaying();
  }

  // ------------------------------------------------------------- 出牌

  private beginPlaying(): void {
    // 先落 currentSeat 再切阶段：切阶段会触发一次 room.state 广播，
    // 若顺序反过来，这一帧的 game.currentSeat 会是上一阶段的残留值。
    this.trickIndexValue = 0;
    this.plays = [];
    this.lead = undefined;
    this.currentSeatValue = this.dealerSeatValue;
    this.phaseValue = 'PLAYING';
    this.deps.setPhase('PLAYING');
    this.scheduleTurn();
  }

  onPlay(seat: Seat, cardIds: readonly string[]): void {
    this.requirePhase('PLAYING');
    if (seat !== this.currentSeatValue) {
      throw new AppError('ERR_NOT_YOUR_TURN', 'not your turn');
    }
    if (this.plays.some((play) => play.seat === seat)) {
      throw new AppError('ERR_ROOM_STATE', 'already played this trick');
    }

    const hand = this.hands[seat] ?? [];
    const cards = takeCards(hand, cardIds);
    const ctx = this.ctx;

    if (!this.lead) {
      requireLeadPattern(cards);
    } else {
      validateFollow(hand, cards, this.lead, ctx, this.rules);
    }

    this.applyPlay(seat, cards, false);
  }

  private applyPlay(seat: Seat, cards: readonly Card[], auto: boolean): void {
    this.cancelAction();
    const hand = this.hands[seat] ?? [];
    const ids = cards.map((card) => card.id);
    this.hands[seat] = removeCards(hand, ids);

    if (!this.lead) {
      this.lead = leadInfoOf(cards, this.ctx);
    }

    const playType = detectPattern(cards).type;
    this.plays.push({ seat, cards: [...cards] });
    this.playedHistory.push(...cards);
    const currentLeaderSeat = resolveTrick(this.plays, this.ctx).winnerSeat;
    this.deps.emit('game.played', {
      seat,
      cards,
      handCount: this.hands[seat]?.length ?? 0,
      playType,
      auto,
      trickIndex: this.trickIndexValue,
      currentLeaderSeat,
    });
    this.touch();

    if (this.plays.length < this.seats.length) {
      this.currentSeatValue = nextSeat(seat);
      this.scheduleTurn();
      return;
    }
    this.endTrick();
  }

  private endTrick(): void {
    const ctx = this.ctx;
    const result = resolveTrick(this.plays, ctx);
    const points = trickPoints(trickCards(this.plays));
    const dealerTeam = teamOf(this.dealerSeatValue);

    if (teamOf(result.winnerSeat) === dealerTeam) {
      this.dealerPointsValue += points;
    } else {
      this.xianPointsValue += points;
    }
    this.seatPoints[result.winnerSeat] = (this.seatPoints[result.winnerSeat] ?? 0) + points;

    this.trickIndexValue += 1;
    this.lastTrickWinner = result.winnerSeat;
    const isLast = this.hands.every((hand) => hand.length === 0);

    this.deps.emit('game.trickEnd', {
      winnerSeat: result.winnerSeat,
      points,
      xianTotal: this.xianPointsValue,
      dealerTotal: this.dealerPointsValue,
      trickIndex: this.trickIndexValue,
      isLastTrick: isLast,
      leadSuit: result.leadSuit,
      pattern: result.pattern.type,
      seatPoints: [...this.seatPoints],
    });
    this.touch();

    if (isLast) {
      const winningPlay = this.plays.find((play) => play.seat === result.winnerSeat);
      this.settle(winningPlay?.cards.map((card) => card.rank) ?? []);
      return;
    }

    this.plays = [];
    this.lead = undefined;
    this.currentSeatValue = result.winnerSeat;
    this.scheduleTurn();
  }

  // ------------------------------------------------------------- 结算

  private settle(laodiWinningRanks: readonly Rank[] = []): void {
    this.phaseValue = 'SETTLING';
    this.deps.setPhase('SETTLING');

    const bottomPoints = bottomPointsOf(this.bottom);
    const jokers = bigJokerCount(this.bottom);
    const laodi = this.lastTrickWinner !== undefined
      ? isLaodi(this.lastTrickWinner, this.dealerSeatValue)
      : false;

    const result = settleRound(
      {
        xianTrickPoints: this.xianPointsValue,
        laodi,
        bottomPoints,
        bigJokersInBottom: jokers,
        dealerSeat: this.dealerSeatValue,
        levels: [this.match.levels[0], this.match.levels[1]],
        laodiWinningRanks,
      },
      this.rules,
    );

    this.match.levels = [result.levels[0], result.levels[1]];
    this.match.scores = [
      this.match.scores[0] + result.scoreChanges[0],
      this.match.scores[1] + result.scoreChanges[1],
    ];
    this.match.dealerSeat = result.newDealerSeat;
    this.match.matchOver = result.matchOver || this.match.matchOver;
    if (result.matchWinner !== undefined) this.match.winnerTeam = result.matchWinner;

    const settledFrame: Record<string, unknown> = {
      xianTrick: this.xianPointsValue,
      dealerTrick: this.dealerPointsValue,
      laodi,
      bottomPoints,
      bottomCards: this.bottom,
      bottomJokers: jokers,
      xianFinal: result.xianFinal,
      threshold: this.rules.settle.xianThreshold,
      winnerTeam: result.winnerTeam,
      upgrade: {
        team: result.winnerTeam,
        levels: result.upgradeLevels,
        reason: result.upgradeReason,
        ...(result.levelRollback ? { rollback: result.levelRollback } : {}),
        ...(result.fastPromotion ? { promotion: result.fastPromotion } : {}),
      },
      dealerSeat: result.newDealerSeat,
      levels: this.match.levels,
      scores: this.match.scores,
      scoreChanges: result.scoreChanges,
      matchOver: this.match.matchOver,
      matchWinner: this.match.winnerTeam,
      roundNo: this.match.roundNo,
    };
    this.settledFrame = settledFrame;
    this.deps.emit('game.settled', settledFrame);

    this.deadlineValue = null;
    this.touch();
    this.deps.onSettled(result, this.match);

    if (this.match.matchOver) {
      this.phaseValue = 'FINISHED';
      this.deps.setPhase('FINISHED');
    }
  }

  // ------------------------------------------------------------- 重连同步

  /** 玩家显式开启托管时，如果正好轮到他出牌，立刻改用托管快出计时 */
  hurryIfAuto(seat: Seat): void {
    if (
      this.phaseValue === 'KOUWANG' &&
      this.isForcedBigJokerLevel() &&
      !this.kouwangIntents.has(seat) &&
      this.deps.isAutoPlay(seat)
    ) {
      // 0.12.1：玩家主动托管（或离线进入托管）时才代扣全部大王；在线真人不会被自动代扣
      const bjIds = (this.hands[seat] ?? []).filter(isBigJoker).map((card) => card.id);
      if (bjIds.length > 0) this.onZhaixing(seat, bjIds);
      else this.onSkipZhaixing(seat);
      return;
    }
    if (this.phaseValue === 'PLAYING' && this.currentSeatValue === seat && this.deps.isAutoPlay(seat)) {
      this.scheduleTurn();
    }
  }

  /** 重连/同步时按座位裁剪的全量帧，覆盖式重建客户端 */
  syncFrames(seat: Seat): Array<{ type: string; data: Record<string, unknown> }> {
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [
      {
        type: 'game.dealt',
        data: {
          reason: 'sync',
          hand: this.hands[seat] ?? [],
          handCount: (this.hands[seat] ?? []).length,
          level: this.level,
          trumpSuit: this.trumpSuitValue,
          dealerSeat: this.dealerSeatValue,
        },
      },
      {
        type: 'game.sync',
        data: {
          phase: this.phaseValue,
          handCounts: this.handCounts,
          currentSeat: this.currentSeat,
          deadline: this.deadlineValue,
          trickIndex: this.trickIndexValue,
          plays: this.plays,
          // 本局已经打出的全部牌（公开信息，仅用于客户端记牌器；不包含任何手牌）
          playedCards: this.playedHistory,
          leadSuit: this.lead?.suit ?? null,
          leadCount: this.lead?.count ?? null,
          leadType: this.lead?.pattern.type ?? null,
          xianTotal: this.xianPointsValue,
          dealerTotal: this.dealerPointsValue,
          bigJokerInBottom: bigJokerCount(this.bottom),
          seatPoints: [...this.seatPoints],
          bottomRevealed: this.bottomRevealed,
          ...(this.bottomRevealed ? { bottomCards: this.bottom } : {}),
        },
      },
    ];
    // 0.16.0：已结算（SETTLING）时重连/room.sync 补发结算帧，客户端才能显示结算页与「准备」按钮
    if (this.settledFrame) {
      frames.push({ type: 'game.settled', data: this.settledFrame });
    }
    return frames;
  }

  // ------------------------------------------------------------- 内部

  /** 出牌倒计时：读规则文件 timers.turnMs（当前 30 秒），缺省 30 秒 */
  private get turnMs(): number {
    const raw = (this.rules.timers as Record<string, unknown> | undefined)?.turnMs;
    return typeof raw === 'number' && Number.isFinite(raw) && raw > 0 ? raw : DEFAULT_TURN_MS;
  }

  private scheduleTurn(): void {
    const turnMs = this.turnMs;
    this.deadlineValue = this.deps.now() + turnMs;
    this.deps.emit('game.turn', {
      seat: this.currentSeatValue,
      deadline: this.deadlineValue,
      trickIndex: this.trickIndexValue,
      leadSuit: this.lead?.suit ?? null,
      leadCount: this.lead?.count ?? null,
      leadType: this.lead?.pattern.type ?? null,
      handCount: this.hands[this.currentSeatValue]?.length ?? 0,
    });
    const delay = this.deps.isAutoPlay(this.currentSeatValue) ? AUTO_PLAY_DELAY_MS : turnMs;
    this.scheduleAction(delay, () => {
      this.autoPlayCurrent();
    });
  }

  private autoPlayCurrent(): void {
    if (this.phaseValue !== 'PLAYING') return;
    const seat = this.currentSeatValue;
    const hand = this.hands[seat] ?? [];
    if (hand.length === 0) return;
    // 0.18.0：内置机器人与玩家托管共用同一套局面 AI，传入当前牌墩/已出牌/各家手牌数/最后一墩信息；
    // 只使用公开信息，不读取其他三家的暗牌。
    const cards = chooseAutoPlay(hand, this.lead, this.ctx, this.rules, {
      seat,
      plays: this.plays,
      history: this.playedHistory,
      handCounts: this.handCounts,
      trickIndex: this.trickIndexValue,
      dealerSeat: this.dealerSeatValue,
      bottomRevealed: this.bottomRevealed ? this.bottom : undefined,
    });
    this.applyPlay(seat, cards, true);
  }

  private scheduleAction(ms: number, fn: () => void): void {
    this.cancelAction();
    if (this.disposed) return;
    this.cancelTimer = this.deps.schedule(() => {
      this.cancelTimer = undefined;
      if (this.disposed) return;
      fn();
    }, ms);
  }

  private cancelAction(): void {
    if (this.cancelTimer) {
      this.cancelTimer();
      this.cancelTimer = undefined;
    }
  }

  private cancelDeclareBot(): void {
    if (this.declareBotTimer) {
      this.declareBotTimer();
      this.declareBotTimer = undefined;
    }
  }

  private cancelKouwangBot(): void {
    if (this.kouwangBotTimer) {
      this.kouwangBotTimer();
      this.kouwangBotTimer = undefined;
    }
  }

  private requirePhase(...allowed: RoundPhase[]): void {
    if (!allowed.includes(this.phaseValue)) {
      throw new AppError('ERR_ROOM_STATE', `round phase is ${this.phaseValue}`);
    }
  }

  private touch(): void {
    this.progressAt = this.deps.now();
  }

  dispose(): void {
    this.disposed = true;
    this.cancelAction();
    this.cancelDeclareBot();
    this.cancelKouwangBot();
    this.cancelDealTimer();
  }
}