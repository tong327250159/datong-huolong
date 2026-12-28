import type { Card, Rank, Suit } from '../game/cards';
import { withRuleMode, type RuleMode, type Ruleset } from '../game/rules';
import {
  RoundSession,
  createMatchState,
  type MatchState,
  type RoundPhase,
  type SessionDeps,
} from '../game/session';
import type { SettleResult } from '../game/settle';
import { teamOf, type TeamId } from '../game/types';
import { PROTOCOL_VERSION, type Envelope } from '../protocol/envelope';
import { AppError } from '../protocol/errors';
import type { RoomRecord } from '../db/sqlite';
import type { Logger } from '../log/logger';
import { newPlayerId, newToken, verifyPassword } from '../security/crypto';

export const SEATS = [0, 1, 2, 3] as const;
export type Seat = (typeof SEATS)[number];

export function isSeat(value: unknown): value is Seat {
  return value === 0 || value === 1 || value === 2 || value === 3;
}

export type RoomPhase =
  | 'WAITING'
  | 'DEALING'
  | 'DECLARE'
  | 'BURY'
  | 'KOUWANG'
  | 'PLAYING'
  | 'SETTLING'
  | 'FINISHED'
  | 'DISSOLVED';

/** 对局阶段：这几个阶段里的房间不接受新人、不换座位 */
const IN_ROUND: ReadonlySet<RoomPhase> = new Set<RoomPhase>([
  'DEALING',
  'DECLARE',
  'BURY',
  'KOUWANG',
  'PLAYING',
  'SETTLING',
]);

/** 结算页等玩家点「准备」的最长停留：超过 5 分钟无人再点准备就收回等待室，避免房间被永久占住 */
const SETTLING_IDLE_TIMEOUT_MS = 300_000;

/** 0.14.1 公共牌桌断线让座宽限：等待/结算阶段掉线超过 45 秒即移出，避免僵尸座位把 10 张公共桌占满 */
const PUBLIC_OFFLINE_GRACE_MS = 45_000;

/** 0.16.0 结算页「准备」宽限：到点仍未准备的在线座位自动准备，避免一人发呆全桌死等 */
const DEFAULT_SETTLING_READY_TIMEOUT_MS = 20_000;
/** 0.16.0 房主开启「自动续局」后，结算页停留多久自动开下一局 */
const DEFAULT_AUTO_NEXT_DELAY_MS = 12_000;

export function isInRound(phase: RoomPhase): boolean {
  return IN_ROUND.has(phase);
}

export interface PlayerState {
  playerId: string;
  seat: Seat;
  nickname: string;
  token: string;
  connected: boolean;
  ready: boolean;
  /** 服务端内置机器人：无真实连接，自动准备、自动亮主/埋底/出牌 */
  isBot?: boolean;
  joinedAt: number;
  lastSeen: number;
}

export interface RoomSnapshot {
  phase: RoomPhase;
  hostSeat: Seat;
  round: number;
  createdAt: number;
  updatedAt: number;
  players: PlayerState[];
  match?: MatchState;
  /** 0.16.0 房主是否开启「自动续局」（结算倒计时后自动开下一局） */
  autoNext?: boolean;
  /** 0.20.0 房主选择的玩法：standard = 原规则；fast = 速升规则（旧快照缺省按 fast 兼容） */
  ruleMode?: RuleMode;
  /** 0.14.0 公共牌桌：无密码、不可解散、空桌后自动重置复用 */
  public?: boolean;
  publicName?: string;
}

export interface RoomDeps {
  now: () => number;
  logger: Logger;
  persist: (room: Room) => void;
  maxPlayers: number;
  rules: Ruleset;
  /** 定时器注入：测试里换成手动推进，生产用 setTimeout */
  schedule: (fn: () => void, ms: number) => () => void;
  /** 整桌无进展多久判死 */
  stallTimeoutMs: number;
  /** 离线多久自动托管 */
  offlineAutoAfterMs: number;
  /** 一局结束后多久自动开下一局 */
  nextRoundDelayMs: number;
  /** 0.16.0 结算页等待手动准备的宽限（兜底自动准备） */
  settlingReadyTimeoutMs?: number;
  /** 0.16.0 房主开启「自动续局」后自动开下一局的倒计时 */
  autoNextDelayMs?: number;
  seed: () => number;
  /** 阶段1 遗留钩子，保留兼容 */
  onGameStart?: (room: Room) => void;
}

export type SeatSender = (frame: Envelope) => void;

export interface SeatView {
  seat: Seat;
  occupied: boolean;
  playerId?: string;
  nickname?: string;
  ready?: boolean;
  connected?: boolean;
  isHost?: boolean;
  handCount?: number;
  autoPlay?: boolean;
  isBot?: boolean;
  [key: string]: unknown;
}

export interface GameView {
  roundNo: number;
  level: Rank;
  levels: [Rank, Rank];
  trumpSuit: Suit | null;
  dealerSeat: Seat;
  mySeat: Seat;
  myHandCount: number;
  handCounts: number[];
  autoPlay: boolean[];
  xianPoints: number;
  dealerPoints: number;
  bottomJokers: number;
  /** 有人摘星后底牌公开 */
  bottomRevealed?: boolean;
  bottomCards?: Card[];
  seatPoints?: number[];
  currentSeat: Seat | null;
  deadline: number | null;
  trickIndex: number;
  scores: [number, number];
  matchOver: boolean;
  winnerTeam: TeamId | null;
  [key: string]: unknown;
}

export interface RoomStateView {
  roomCode: string;
  phase: RoomPhase;
  hostSeat: Seat;
  mySeat: Seat;
  round: number;
  ruleset: string;
  configVersion: string;
  seats: SeatView[];
  game: GameView;
  /** 0.16.0 房主「自动续局」开关 */
  autoNext: boolean;
  /** 0.20.0 房主选择的玩法：standard = 原规则；fast = 速升规则 */
  ruleMode: RuleMode;
  /** 0.16.0 结算页兜底自动准备的时间戳（毫秒）；仅 SETTLING 阶段有值 */
  readyDeadline: number | null;
  /** 0.16.0 开启自动续局时下一局自动开始的时间戳（毫秒） */
  autoNextDeadline: number | null;
  /** 0.14.0 公共牌桌标记与名称 */
  public: boolean;
  publicName?: string;
  /** 0.14.0 当前正在实时连麦的座位 */
  liveSeats: Seat[];
  [key: string]: unknown;
}

export class Room {
  readonly code: string;

  private readonly passwordHash: string;

  private phaseValue: RoomPhase = 'WAITING';

  private hostSeatValue: Seat = 0;

  private roundValue = 0;

  private createdAt: number;

  private updatedAt: number;

  private seq = 0;

  private readonly players = new Map<Seat, PlayerState>();

  private readonly senders = new Map<Seat, SeatSender>();

  /** 主动托管的座位（离线超过阈值的也按托管处理） */
  private readonly autoPlaySeats = new Set<Seat>();

  /** 0.16.0 结算页/离线兜底时被自动转入 AI 代打的座位：本人重连或取消托管即归还控制权 */
  private readonly awayAutoSeats = new Set<Seat>();

  /** 0.23.0 局内语音限速：最近 30 秒内的成功发送时间戳 */
  private readonly voiceTimes: number[] = [];

  /** 0.14.0 实时连麦：当前加入连麦的座位（仅内存，不落库） */
  private readonly liveSeats = new Set<Seat>();

  /** 0.14.0 实时连麦：每座位最近 1 秒的 PCM 帧时间戳，防刷屏 */
  private readonly liveFrameTimes = new Map<Seat, number[]>();

  /** 0.14.0 是否为公共牌桌 */
  private readonly publicValue: boolean;

  private readonly publicNameValue: string | undefined;

  /** 0.16.0 房主「自动续局」开关（随房间快照持久化） */
  private autoNextValue = false;

  /** 0.20.0 房主选择的玩法（随房间快照持久化；缺省 fast 兼容 0.19 及以前） */
  private ruleModeValue: RuleMode = 'fast';

  /** 0.16.0 结算页兜底自动准备 / 自动续局的截止时间与定时器 */
  private readyDeadlineValue: number | undefined;

  private autoNextDeadlineValue: number | undefined;

  private readyTimer: (() => void) | undefined;

  private autoNextTimer: (() => void) | undefined;

  /** 0.16.0 进入结算页的时间：5 分钟闲置回收以它为准，不被自动准备等动作重新计时 */
  private settlingStartedAtValue: number | undefined;

  private match: MatchState;

  private round: RoundSession | undefined;

  /** 重启/异常导致上一局作废，等玩家回连时告知一次 */
  private abortNotice: string | undefined;

  constructor(
    private readonly deps: RoomDeps,
    code: string,
    passwordHash: string,
    snapshot?: RoomSnapshot,
    options?: { public?: boolean; publicName?: string },
  ) {
    this.code = code;
    this.passwordHash = passwordHash;
    this.publicValue = snapshot?.public === true || options?.public === true;
    this.publicNameValue = options?.publicName ?? snapshot?.publicName;
    const now = deps.now();
    this.createdAt = snapshot?.createdAt ?? now;
    this.updatedAt = snapshot?.updatedAt ?? now;
    this.match = snapshot?.match ?? createMatchState(0, (deps.rules.levels.start as Rank));
    this.autoNextValue = snapshot?.autoNext === true;
    this.ruleModeValue = snapshot?.ruleMode === 'standard' ? 'standard' : 'fast';

    if (snapshot) {
      this.phaseValue = snapshot.phase;
      this.hostSeatValue = snapshot.hostSeat;
      this.roundValue = snapshot.round;
      for (const player of snapshot.players) {
        // 服务重启后真人连接都断了，统一标记离线，等客户端带 token 重连；
        // 机器人没有真实连接，始终保持在线且准备就绪
        const isBot = player.isBot === true;
        this.players.set(player.seat, {
          ...player,
          connected: isBot,
          ready: isBot ? true : player.ready,
        });
      }
      // 手牌不落盘：重启后不恢复进行中的一局，直接作废回等待
      if (isInRound(this.phaseValue)) {
        this.phaseValue = 'WAITING';
        this.abortNotice = 'server_restart';
        for (const player of this.players.values()) {
          player.ready = player.isBot === true;
        }
      }
    }
  }

  static fromRecord(deps: RoomDeps, record: RoomRecord): Room {
    let snapshot: RoomSnapshot | undefined;
    try {
      snapshot = JSON.parse(record.snapshot) as RoomSnapshot;
    } catch {
      snapshot = undefined;
    }
    return new Room(deps, record.code, record.passwordHash, snapshot);
  }

  toRecord(): RoomRecord {
    const snapshot: RoomSnapshot = {
      phase: this.phaseValue,
      hostSeat: this.hostSeatValue,
      round: this.roundValue,
      createdAt: this.createdAt,
      updatedAt: this.updatedAt,
      players: [...this.players.values()],
      match: this.match,
      autoNext: this.autoNextValue,
      ruleMode: this.ruleModeValue,
      public: this.publicValue,
      ...(this.publicNameValue ? { publicName: this.publicNameValue } : {}),
    };
    return {
      code: this.code,
      passwordHash: this.passwordHash,
      hostSeat: this.hostSeatValue,
      phase: this.phaseValue,
      snapshot: JSON.stringify(snapshot),
      createdAt: this.createdAt,
      updatedAt: this.updatedAt,
    };
  }

  // ---------------------------------------------------------------- getters

  get phase(): RoomPhase {
    return this.phaseValue;
  }

  get hostSeat(): Seat {
    return this.hostSeatValue;
  }

  get playerCount(): number {
    return this.players.size;
  }

  get roundNo(): number {
    return this.roundValue;
  }

  get lastActivityAt(): number {
    return this.updatedAt;
  }

  get isFull(): boolean {
    return this.players.size >= this.deps.maxPlayers;
  }

  get isPublic(): boolean {
    return this.publicValue;
  }

  get publicName(): string {
    return this.publicNameValue ?? '自由牌桌';
  }

  get humanPlayerCount(): number {
    let count = 0;
    for (const player of this.players.values()) {
      if (player.isBot !== true) count += 1;
    }
    return count;
  }

  /** 0.14.0 空公共牌桌重置：清空玩家/连麦/对局，保留房号和公共标记供下一桌复用 */
  resetEmpty(): void {
    if (!this.publicValue) {
      throw new AppError('ERR_ROOM_STATE', 'not a public room');
    }
    this.clearSettlingTimers();
    this.round?.dispose();
    this.round = undefined;
    this.players.clear();
    this.senders.clear();
    this.autoPlaySeats.clear();
    this.awayAutoSeats.clear();
    this.liveSeats.clear();
    this.liveFrameTimes.clear();
    this.voiceTimes.length = 0;
    this.phaseValue = 'WAITING';
    this.hostSeatValue = 0;
    this.roundValue = 0;
    this.abortNotice = undefined;
    this.updatedAt = this.deps.now();
    this.persist();
  }

  get matchState(): MatchState {
    return this.match;
  }

  get currentRound(): RoundSession | undefined {
    return this.round;
  }

  listPlayers(): PlayerState[] {
    return [...this.players.values()].sort((a, b) => a.seat - b.seat);
  }

  getPlayer(seat: Seat): PlayerState | undefined {
    return this.players.get(seat);
  }

  requirePlayer(seat: Seat): PlayerState {
    const player = this.players.get(seat);
    if (!player) throw new AppError('ERR_ROOM_STATE', 'seat is empty');
    return player;
  }

  findByToken(token: string): PlayerState | undefined {
    for (const player of this.players.values()) {
      if (player.token === token) return player;
    }
    return undefined;
  }

  findByPlayerId(playerId: string): PlayerState | undefined {
    for (const player of this.players.values()) {
      if (player.playerId === playerId) return player;
    }
    return undefined;
  }

  checkPassword(password: string): boolean {
    return verifyPassword(password, this.passwordHash);
  }

  // ---------------------------------------------------------------- lifecycle

  addPlayer(input: { nickname: string; playerId: string; token: string }): PlayerState {
    if (this.phaseValue !== 'WAITING' && this.phaseValue !== 'FINISHED') {
      throw new AppError('ERR_ROOM_STATE', 'room is not accepting players');
    }
    if (this.isFull) {
      throw new AppError('ERR_ROOM_FULL', 'room is full');
    }
    if (this.findByPlayerId(input.playerId)) {
      throw new AppError('ERR_ROOM_STATE', 'player already in room');
    }

    const seat = this.allocateSeat();
    const now = this.deps.now();
    const player: PlayerState = {
      playerId: input.playerId,
      seat,
      nickname: input.nickname,
      token: input.token,
      connected: true,
      ready: false,
      joinedAt: now,
      lastSeen: now,
    };
    this.players.set(seat, player);
    if (this.players.size === 1) {
      this.hostSeatValue = seat;
    }
    this.touch();
    this.deps.logger.info('room.player.joined', { roomCode: this.code, seat });
    return player;
  }

  removePlayer(seat: Seat): void {
    const player = this.players.get(seat);
    if (!player) return;

    this.players.delete(seat);
    this.senders.delete(seat);
    this.autoPlaySeats.delete(seat);
    this.awayAutoSeats.delete(seat);
    this.liveSeats.delete(seat);
    this.liveFrameTimes.delete(seat);
    this.deps.logger.info('room.player.left', { roomCode: this.code, seat });

    if (this.players.size === 0) {
      this.abortRound('empty');
      if (this.publicValue) {
        // 公共牌桌不销毁：清空后回到等待态，后续玩家可继续自由加入
        this.resetEmpty();
        return;
      }
      this.phaseValue = 'DISSOLVED';
      this.touch();
      return;
    }

    // 房主离开：交给座位号最小的在线真人，没有在线真人就给座位号最小的真人；
    // 机器人不能当房主（否则真人全走光后没人能开局/解散）
    if (this.hostSeatValue === seat) {
      const candidates = this.listPlayers().filter((p) => p.isBot !== true);
      const online = candidates.find((p) => p.connected);
      const nextHost = online ?? candidates[0] ?? this.listPlayers()[0];
      if (nextHost) this.hostSeatValue = nextHost.seat;
    }

    this.touch();
  }

  /**
   * 房主补位内置机器人：count 缺省补满所有空位，最多补到满 4 人。
   * 机器人自动准备、自动亮主/埋底/出牌，不需要真实连接；房主仍可用 kick 把它移出换真人。
   */
  fillBots(bySeat: Seat, count?: number): PlayerState[] {
    this.requirePhase('WAITING', 'FINISHED');
    this.requireHost(bySeat);
    const free = this.deps.maxPlayers - this.players.size;
    if (free <= 0) {
      throw new AppError('ERR_ROOM_FULL', 'room is full');
    }
    const want = Math.min(count ?? free, free);
    if (want <= 0) {
      throw new AppError('ERR_ROOM_STATE', 'nothing to fill');
    }

    const added: PlayerState[] = [];
    const now = this.deps.now();
    for (let i = 0; i < want; i += 1) {
      const seat = this.allocateSeat();
      const player: PlayerState = {
        playerId: `bot_${newPlayerId()}`,
        seat,
        nickname: this.nextBotNickname(),
        token: `bot_${newToken()}`,
        connected: true,
        ready: true,
        isBot: true,
        joinedAt: now,
        lastSeen: now,
      };
      this.players.set(seat, player);
      added.push(player);
    }
    this.touch();
    this.deps.logger.info('room.bots.added', {
      roomCode: this.code,
      seats: added.map((p) => p.seat),
    });
    this.broadcastState();
    return added;
  }

  /** 房间里是否还有真人（全是机器人时房间应被销毁/停止自动下一局） */
  hasHumanPlayers(): boolean {
    for (const player of this.players.values()) {
      if (player.isBot !== true) return true;
    }
    return false;
  }

  /** 房间里是否有机器人在座 */
  hasBots(): boolean {
    for (const player of this.players.values()) {
      if (player.isBot === true) return true;
    }
    return false;
  }

  private nextBotNickname(): string {
    const used = new Set([...this.players.values()].map((p) => p.nickname));
    for (let n = 1; n < 100; n += 1) {
      const name = `机器人${n}`;
      if (!used.has(name)) return name;
    }
    return `机器人${this.players.size + 1}`;
  }

  /**
   * 准备 / 取消准备。
   * - WAITING / FINISHED：开局前的准备（原玩法，房主等全员准备后点开始）；
   * - SETTLING（上一局结算页）：只支持「准备」（true），取消无效；四家全部准备后立刻开下一局，
   *   机器人自动算已准备，真人每家都要在结算页点一次准备；
   * - WAITING 且已打过至少一局（异常作废兜底）：同样按准备处理，全员准备后直接续开。
   */
  setReady(seat: Seat, ready: boolean): void {
    const player = this.requirePlayer(seat);

    if (this.phaseValue === 'SETTLING' && this.round) {
      if (this.match.matchOver) {
        throw new AppError('ERR_ROOM_STATE', 'match is over');
      }
      if (!ready) return;
      if (player.ready) {
        // 已准备（例如离线/托管被服务端自动准备）：仍尝试立即开下一局，避免状态与开局脱节
        this.maybeStartFromReady();
        return;
      }
      player.ready = true;
      player.lastSeen = this.deps.now();
      this.touch();
      this.broadcastState();
      this.maybeStartFromReady();
      return;
    }

    this.requirePhase('WAITING', 'FINISHED');
    player.ready = ready;
    player.lastSeen = this.deps.now();
    this.touch();
    this.broadcastState();

    // 打过至少一局被异常打回 WAITING：玩家点准备即视为续局，全员准备直接开下一局
    if (
      ready &&
      this.phaseValue === 'WAITING' &&
      this.match.roundNo > 0 &&
      !this.round &&
      !this.match.matchOver &&
      this.allSeatsReady()
    ) {
      this.abortNotice = undefined;
      this.beginRound();
    }
  }

  /** 是否四家都在座且全部已准备 */
  private allSeatsReady(): boolean {
    if (this.players.size !== this.deps.maxPlayers) return false;
    for (const player of this.players.values()) {
      if (!player.ready) return false;
    }
    return true;
  }

  /** 结算页四家全部准备 → 立即开下一局（要求至少一个在线真人，避免机器人空转） */
  private maybeStartFromReady(): void {
    if (this.phaseValue !== 'SETTLING' || !this.round || this.match.matchOver) return;
    if (!this.allSeatsReady()) return;
    const humans = [...this.players.values()].filter((p) => p.isBot !== true);
    if (humans.length === 0) return;
    if (!humans.some((p) => p.connected)) return;
    this.startNextRound();
  }

  kick(bySeat: Seat, targetSeat: Seat): void {
    this.requirePhase('WAITING', 'FINISHED');
    this.requireHost(bySeat);
    if (bySeat === targetSeat) {
      throw new AppError('ERR_ROOM_STATE', 'host cannot kick self');
    }
    const target = this.players.get(targetSeat);
    if (!target) throw new AppError('ERR_ROOM_STATE', 'seat is empty');

    this.sendTo(targetSeat, 'room.kicked', { reason: 'kicked_by_host' });
    this.removePlayer(targetSeat);
    this.broadcastState();
  }

  dissolve(bySeat: Seat): void {
    this.requireHost(bySeat);
    if (this.publicValue) {
      throw new AppError('ERR_ROOM_STATE', 'public room cannot be dissolved');
    }
    if (this.phaseValue === 'DISSOLVED') return;
    this.abortRound('dissolved');
    this.phaseValue = 'DISSOLVED';
    this.touch();
    this.broadcast('room.dissolved', { reason: 'host_dissolved' });
    this.senders.clear();
    this.deps.logger.info('room.dissolved', { roomCode: this.code });
  }

  start(bySeat: Seat): void {
    this.requirePhase('WAITING', 'FINISHED');
    this.requireHost(bySeat);

    if (this.players.size !== this.deps.maxPlayers) {
      throw new AppError('ERR_ROOM_STATE', 'players not enough');
    }
    for (const player of this.players.values()) {
      if (!player.ready) {
        throw new AppError('ERR_ROOM_STATE', 'players not ready');
      }
    }

    // 上一场已经打完 A：重置整场，重新从 3 开始
    if (this.match.matchOver) {
      this.match = createMatchState(this.hostSeatValue, this.deps.rules.levels.start as Rank);
    }

    this.clearSettlingTimers();
    this.awayAutoSeats.clear();
    for (const player of this.players.values()) {
      // 机器人不点准备，开局后仍保持已准备，方便打完一场后直接再开
      player.ready = player.isBot === true;
    }
    this.autoPlaySeats.clear();
    this.announceStart();
  }

  /**
   * 结算页「准备」的旧入口（客户端 room.nextRound 兼容保留）：
   * - SETTLING 且当前局已结算（matchover 之前）：等价于点准备，四家都准备才开下一局；
   * - WAITING 且已打过至少一局（异常作废后的兜底恢复），四人仍在座：同样按准备处理。
   */
  nextRound(bySeat: Seat): void {
    this.requirePlayer(bySeat);
    if (this.match.matchOver) {
      throw new AppError('ERR_ROOM_STATE', 'match is over');
    }
    if (this.phaseValue === 'SETTLING' && this.round) {
      this.setReady(bySeat, true);
      return;
    }
    if (
      this.phaseValue === 'WAITING' &&
      this.match.roundNo > 0 &&
      !this.round &&
      this.players.size === this.deps.maxPlayers
    ) {
      this.setReady(bySeat, true);
      return;
    }
    throw new AppError('ERR_ROOM_STATE', 'no settled round to continue');
  }

  /** 仅开发调试：把牌局打回等待态 */
  resetToWaiting(): void {
    if (this.phaseValue === 'DISSOLVED') return;
    this.abortRound('dev_reset');
    this.phaseValue = 'WAITING';
    for (const player of this.players.values()) {
      player.ready = player.isBot === true;
    }
    this.touch();
    this.broadcastState();
  }

  // ---------------------------------------------------------------- 对局

  /** 快捷短语：只广播给同桌，不落库 */
  chat(seat: Seat, text: string): void {
    const trimmed = text.trim().slice(0, 40);
    if (!trimmed) return;
    const nick = this.players.get(seat)?.nickname ?? `座位${seat}`;
    this.broadcast('game.chat', { seat, nick, text: trimmed });
    this.touch();
  }

  /**
   * 0.23.0 局内语音：仅转发给同桌、不落库。
   * 只接受 Android 端录的 AMR-NB（#!AMR\n 头），限制体积/时长并做两级限速（间隔 900ms、30 秒最多 6 条）。
   */
  voice(seat: Seat, mimeRaw: string, dataRaw: string, durationRaw: number): void {
    this.requirePlayer(seat);
    if (this.phaseValue === 'DISSOLVED') {
      throw new AppError('ERR_ROOM_STATE', 'room is dissolved');
    }
    const mime = mimeRaw.trim().toLowerCase();
    if (mime !== 'audio/amr') {
      throw new AppError('ERR_BAD_REQUEST', 'unsupported voice format');
    }
    const durationMs = Math.round(Number(durationRaw));
    if (!Number.isFinite(durationMs) || durationMs < 300 || durationMs > 10_000) {
      throw new AppError('ERR_BAD_REQUEST', 'invalid voice duration');
    }
    if (
      typeof dataRaw !== 'string' ||
      dataRaw.length === 0 ||
      dataRaw.length > 40_000 ||
      dataRaw.length % 4 !== 0 ||
      !/^[A-Za-z0-9+/]+={0,2}$/.test(dataRaw)
    ) {
      throw new AppError('ERR_BAD_REQUEST', 'invalid voice data');
    }
    const buf = Buffer.from(dataRaw, 'base64');
    if (buf.length < 25 || buf.length > 30_000 || buf.subarray(0, 6).toString('ascii') !== '#!AMR\n') {
      throw new AppError('ERR_BAD_REQUEST', 'invalid voice payload');
    }
    const now = this.deps.now();
    while (this.voiceTimes.length > 0 && now - this.voiceTimes[0] > 30_000) {
      this.voiceTimes.shift();
    }
    const last = this.voiceTimes[this.voiceTimes.length - 1];
    if ((last !== undefined && now - last < 900) || this.voiceTimes.length >= 6) {
      throw new AppError('ERR_RATE_LIMIT', 'voice too frequent');
    }
    this.voiceTimes.push(now);
    const nick = this.players.get(seat)?.nickname ?? `座位${seat}`;
    this.broadcast('game.voice', { seat, nick, mime, data: dataRaw, durationMs, ts: now });
    this.touch();
  }

  // ---------------------------------------------------------------- 0.14.0 实时连麦（4 人 PCM 流中继）

  /** 加入实时连麦：广播 room.state 让同桌看到连麦人数；重复加入幂等 */
  joinLive(seat: Seat): void {
    this.requirePlayer(seat);
    if (this.phaseValue === 'DISSOLVED') {
      throw new AppError('ERR_ROOM_STATE', 'room is dissolved');
    }
    if (this.liveSeats.has(seat)) return;
    if (this.liveSeats.size >= this.deps.maxPlayers) {
      throw new AppError('ERR_ROOM_FULL', 'live voice is full');
    }
    this.liveSeats.add(seat);
    this.broadcastState();
  }

  /** 退出实时连麦（关闭开关/离开/断线时调用） */
  leaveLive(seat: Seat): void {
    if (!this.liveSeats.delete(seat)) return;
    this.liveFrameTimes.delete(seat);
    if (this.phaseValue !== 'DISSOLVED') this.broadcastState();
  }

  get liveVoiceSeats(): Seat[] {
    return [...this.liveSeats].sort((a, b) => a - b);
  }

  /**
   * 转发一帧 8kHz 单声道 PCM16（每帧建议 40ms = 640 字节，base64 后约 856 字符）。
   * 只转发给同桌其他座位、不落库；每座位最多 30 帧/秒，防止刷爆服务器带宽。
   */
  liveFrame(seat: Seat, pcmRaw: string): void {
    this.requirePlayer(seat);
    if (this.phaseValue === 'DISSOLVED') {
      throw new AppError('ERR_ROOM_STATE', 'room is dissolved');
    }
    if (!this.liveSeats.has(seat)) {
      throw new AppError('ERR_ROOM_STATE', 'not in live voice');
    }
    if (
      typeof pcmRaw !== 'string' ||
      pcmRaw.length === 0 ||
      pcmRaw.length > 2400 ||
      pcmRaw.length % 4 !== 0 ||
      !/^[A-Za-z0-9+/]+={0,2}$/.test(pcmRaw)
    ) {
      throw new AppError('ERR_BAD_REQUEST', 'invalid live voice frame');
    }
    const buf = Buffer.from(pcmRaw, 'base64');
    if (buf.length < 160 || buf.length > 1280 || buf.length % 2 !== 0) {
      throw new AppError('ERR_BAD_REQUEST', 'invalid live voice pcm');
    }
    const now = this.deps.now();
    const times = this.liveFrameTimes.get(seat) ?? [];
    while (times.length > 0 && now - times[0] > 1000) times.shift();
    if (times.length >= 32) {
      throw new AppError('ERR_RATE_LIMIT', 'live voice too fast');
    }
    times.push(now);
    this.liveFrameTimes.set(seat, times);
    const nick = this.players.get(seat)?.nickname ?? `座位${seat}`;
    this.broadcastExcept(seat, 'voice.live.frame', { seat, nick, pcm: pcmRaw, ts: now });
  }

  declare(seat: Seat, cardIds: readonly string[]): void {
    const round = this.requireRound();
    round.onDeclare(seat, cardIds);
    this.touch();
  }

  bury(seat: Seat, cardIds: readonly string[]): void {
    const round = this.requireRound();
    round.onBury(seat, cardIds);
    this.touch();
  }

  zhaixing(seat: Seat, cardIds: readonly string[]): void {
    const round = this.requireRound();
    round.onZhaixing(seat, cardIds);
    this.touch();
  }

  skipZhaixing(seat: Seat): void {
    const round = this.requireRound();
    round.onSkipZhaixing(seat);
    this.touch();
  }

  play(seat: Seat, cardIds: readonly string[]): void {
    const round = this.requireRound();
    round.onPlay(seat, cardIds);
    this.touch();
  }

  /** 0.16.0 房主切换「自动续局」：开启后每次进结算页倒计时自动开下一局，点「准备/立即继续」可提前 */
  setAutoNext(seat: Seat, on: boolean): void {
    this.requirePlayer(seat);
    this.requireHost(seat);
    if (this.phaseValue === 'DISSOLVED') {
      throw new AppError('ERR_ROOM_STATE', 'room is dissolved');
    }
    if (this.autoNextValue === on) return;
    this.autoNextValue = on;
    this.touch();
    if (this.phaseValue === 'SETTLING' && this.round && !this.match.matchOver) {
      if (on) {
        this.scheduleAutoNext(this.autoNextDelayMs);
      } else {
        this.cancelAutoNext();
      }
    }
    this.broadcastState();
  }

  get autoNext(): boolean {
    return this.autoNextValue;
  }

  /** 0.20.0 房主选择玩法：standard = 原规则；fast = 速升规则；仅未开局（WAITING / FINISHED）可切换 */
  setRuleMode(seat: Seat, mode: RuleMode): void {
    if (mode !== 'standard' && mode !== 'fast') {
      throw new AppError('ERR_BAD_REQUEST', 'invalid rule mode');
    }
    this.requirePlayer(seat);
    this.requireHost(seat);
    this.requirePhase('WAITING', 'FINISHED');
    if (this.ruleModeValue === mode) return;
    this.ruleModeValue = mode;
    this.touch();
    this.broadcastState();
  }

  get ruleMode(): RuleMode {
    return this.ruleModeValue;
  }

  /** 对局中主动离开：转托管；若已进入结算页则直接算已准备，不拖累其余玩家 */
  leaveDuringRound(seat: Seat): void {
    const player = this.players.get(seat);
    if (!player) return;
    this.autoPlaySeats.add(seat);
    this.awayAutoSeats.delete(seat);
    this.liveSeats.delete(seat);
    this.liveFrameTimes.delete(seat);
    player.connected = false;
    this.broadcast('game.playerAuto', {
      seat,
      nick: player.nickname,
      reason: 'left_during_round',
    });
    if (this.phaseValue === 'SETTLING' && this.round && !this.match.matchOver) {
      // 0.16.0：结算页离开的人不再永远占着「未准备」，直接算已准备（席位由 AI 代打，房主可补机器人）
      player.ready = true;
      this.touch();
      this.broadcastState();
      this.maybeStartFromReady();
      return;
    }
    this.touch();
    this.broadcastState();
  }

  setAutoPlay(seat: Seat, on: boolean): void {
    if (on) {
      this.autoPlaySeats.add(seat);
      this.awayAutoSeats.delete(seat);
    } else {
      this.autoPlaySeats.delete(seat);
      this.awayAutoSeats.delete(seat);
    }
    this.touch();
    const player = this.players.get(seat);
    const nick = player?.nickname ?? `座位${seat}`;
    if (on) {
      this.broadcast('game.playerAuto', { seat, nick, reason: 'auto_on' });
      this.round?.hurryIfAuto(seat);
    } else {
      this.broadcast('game.playerAuto', { seat, nick, reason: 'auto_off', cancel: true });
    }
    this.broadcastState();
  }

  /** 当前该座位是否按托管走（主动托管 / 内置机器人 / 离线超过阈值） */
  isAutoPlay(seat: Seat): boolean {
    if (this.autoPlaySeats.has(seat)) return true;
    const player = this.players.get(seat);
    if (!player) return true;
    if (player.isBot === true) return true;
    if (player.connected) return false;
    return this.deps.now() - player.lastSeen > this.deps.offlineAutoAfterMs;
  }

  // ---------------------------------------------------------------- 0.16.0 结算页兜底与自动续局

  private get settlingReadyTimeoutMs(): number {
    return this.deps.settlingReadyTimeoutMs ?? DEFAULT_SETTLING_READY_TIMEOUT_MS;
  }

  private get autoNextDelayMs(): number {
    return this.deps.autoNextDelayMs ?? DEFAULT_AUTO_NEXT_DELAY_MS;
  }

  private clearSettlingTimers(): void {
    if (this.readyTimer) {
      this.readyTimer();
      this.readyTimer = undefined;
    }
    this.cancelAutoNext();
    this.readyDeadlineValue = undefined;
    this.settlingStartedAtValue = undefined;
  }

  private cancelAutoNext(): void {
    if (this.autoNextTimer) {
      this.autoNextTimer();
      this.autoNextTimer = undefined;
    }
    this.autoNextDeadlineValue = undefined;
  }

  /** 进入结算页：清空准备 → 离线/机器人自动准备 → 开 20s 准备宽限（需要时同时开自动续局倒计时） */
  private enterSettlingWindow(): void {
    this.clearSettlingTimers();
    const now = this.deps.now();
    this.settlingStartedAtValue = now;
    for (const player of this.players.values()) {
      if (player.isBot === true) {
        player.ready = true;
        continue;
      }
      player.ready = false;
      if (!player.connected) {
        // 结算瞬间已离线的真人：自动准备并转 AI 代打，本人重连即归还控制权
        player.ready = true;
        this.autoPlaySeats.add(player.seat);
        this.awayAutoSeats.add(player.seat);
      }
    }
    const wait = Math.max(0, this.settlingReadyTimeoutMs);
    this.readyDeadlineValue = now + wait;
    this.readyTimer = this.deps.schedule(() => {
      this.readyTimer = undefined;
      this.onReadyDeadlineDue();
    }, wait);
    if (this.autoNextValue) this.scheduleAutoNext(this.autoNextDelayMs);
  }

  /** 所有未准备的座位一律自动准备；离线者同时交 AI 代打 */
  private autoReadyAllPending(): void {
    const now = this.deps.now();
    for (const player of this.players.values()) {
      if (player.ready) continue;
      player.ready = true;
      player.lastSeen = now;
      if (player.isBot !== true && !player.connected) {
        this.autoPlaySeats.add(player.seat);
        this.awayAutoSeats.add(player.seat);
      }
    }
  }

  private onReadyDeadlineDue(): void {
    if (this.phaseValue !== 'SETTLING' || !this.round || this.match.matchOver) return;
    this.readyDeadlineValue = undefined;
    this.autoReadyAllPending();
    this.touch();
    this.broadcastState();
    this.maybeStartFromReady();
  }

  private scheduleAutoNext(delayMs: number): void {
    this.cancelAutoNext();
    const wait = Math.max(0, delayMs);
    this.autoNextDeadlineValue = this.deps.now() + wait;
    this.autoNextTimer = this.deps.schedule(() => {
      this.autoNextTimer = undefined;
      this.onAutoNextDue();
    }, wait);
  }

  private onAutoNextDue(): void {
    this.autoNextDeadlineValue = undefined;
    if (this.phaseValue !== 'SETTLING' || !this.round || this.match.matchOver) return;
    if (this.readyTimer) {
      this.readyTimer();
      this.readyTimer = undefined;
    }
    this.readyDeadlineValue = undefined;
    this.autoReadyAllPending();
    this.touch();
    this.broadcastState();
    this.maybeStartFromReady();
  }

  /** 周期性巡检：整桌长时间没有任何成功动作就判死，避免僵尸局 */
  tick(): void {
    // 0.14.1 公共牌桌不能永远留着掉线玩家：等待/整场结束后，离线超过宽限期就移出并把座位释放出来
    if (this.publicValue && (this.phaseValue === 'WAITING' || this.phaseValue === 'FINISHED')) {
      const now = this.deps.now();
      const stale = this.listPlayers().filter(
        (p) => p.isBot !== true && !p.connected && now - p.lastSeen > PUBLIC_OFFLINE_GRACE_MS,
      );
      if (stale.length > 0) {
        for (const p of stale) {
          if (this.players.has(p.seat)) this.removePlayer(p.seat);
        }
        if (this.players.size > 0) this.broadcastState();
      }
    }
    if (!this.round) return;
    // 结算页等玩家点「准备」不算卡死；超时太久（SETTLING_IDLE_TIMEOUT_MS）才收回等待室，避免房间被永久占住
    if (this.phaseValue === 'SETTLING') {
      const settledAt = this.settlingStartedAtValue ?? this.updatedAt;
      if (!this.match.matchOver && this.deps.now() - settledAt > SETTLING_IDLE_TIMEOUT_MS) {
        this.deps.logger.warn('room.settling.timeout', { roomCode: this.code, round: this.roundValue });
        this.abortRound('ready_timeout');
        for (const player of this.players.values()) player.ready = player.isBot === true;
        this.touch();
        this.broadcastState();
      }
      return;
    }
    if (this.round.isStalled) {
      this.deps.logger.warn('room.stalled', { roomCode: this.code, phase: this.phaseValue });
      this.abortRound('stalled');
      this.phaseValue = 'WAITING';
      for (const player of this.players.values()) player.ready = player.isBot === true;
      this.touch();
      this.broadcastState();
    }
  }

  private announceStart(): void {
    this.beginRound();
  }

  private beginRound(): void {
    this.match.roundNo += 1;
    this.roundValue = this.match.roundNo;
    this.phaseValue = 'DEALING';
    this.updatedAt = this.deps.now();

    const deps: SessionDeps = {
      now: this.deps.now,
      rules: withRuleMode(this.deps.rules, this.ruleModeValue),
      emit: (type, data) => {
        this.broadcast(type, data);
      },
      emitTo: (seat, type, data) => {
        this.sendTo(seat, type, data);
      },
      setPhase: (phase: RoundPhase) => {
        this.phaseValue = phase;
        if (phase === 'SETTLING') {
          // 0.16.0：进入结算页先清空四家准备，再给离线/托管/机器人自动准备并开启倒计时兜底
          this.enterSettlingWindow();
        }
        this.touch();
        this.broadcastState();
      },
      schedule: this.deps.schedule,
      nicknameOf: (seat) => this.players.get(seat)?.nickname ?? `座位${seat}`,
      isAutoPlay: (seat) => this.isAutoPlay(seat),
      seed: this.deps.seed,
      onSettled: (result, match) => {
        this.handleSettled(result, match);
      },
    };

    this.round = new RoundSession(deps, this.match);
    this.deps.logger.info('room.round.started', {
      roomCode: this.code,
      round: this.match.roundNo,
      dealerSeat: this.match.dealerSeat,
      level: this.match.levels[teamOf(this.match.dealerSeat)],
    });
    this.broadcastState();
    this.deps.onGameStart?.(this);
    this.round.start();
  }

  private handleSettled(result: SettleResult, match: MatchState): void {
    this.touch();
    this.deps.logger.info('room.round.settled', {
      roomCode: this.code,
      round: this.roundValue,
      winnerTeam: result.winnerTeam,
      upgradeLevels: result.upgradeLevels,
      laodi: result.upgradeReason,
    });

    if (match.matchOver) {
      this.clearSettlingTimers();
      this.broadcast('room.finished', {
        winnerTeam: match.winnerTeam,
        scores: match.scores,
        levels: match.levels,
        roundNo: this.roundValue,
      });
      this.broadcastState();
      this.round?.dispose();
      this.round = undefined;
      return;
    }

    // 不自动开下一局：结算页等四家都点「准备」后由 setReady → maybeStartFromReady 触发续局
  }

  private startNextRound(): void {
    if (!this.players.size || this.phaseValue === 'DISSOLVED') return;
    if (this.match.matchOver) return;
    if (!this.allSeatsReady()) return;
    // 至少有一个真人在线才续局（机器人不能自己跟自己空转）
    const humans = [...this.players.values()].filter((p) => p.isBot !== true);
    if (humans.length === 0 || !humans.some((p) => p.connected)) return;
    // 准备状态清零：机器人自动准备好，真人下次结算后还要重新点准备
    this.clearSettlingTimers();
    for (const player of this.players.values()) player.ready = player.isBot === true;
    this.round?.dispose();
    this.round = undefined;
    this.beginRound();
  }

  private abortRound(reason: string): void {
    this.clearSettlingTimers();
    this.awayAutoSeats.clear();
    if (!this.round) {
      if (this.phaseValue !== 'DISSOLVED') this.phaseValue = 'WAITING';
      return;
    }
    this.round.dispose();
    this.round = undefined;
    this.phaseValue = 'WAITING';
    this.abortNotice = reason;
    this.broadcast('game.aborted', { reason });
    this.broadcastState();
  }

  /** 房间被销毁时清掉所有挂起的定时器 */
  dispose(): void {
    this.clearSettlingTimers();
    this.awayAutoSeats.clear();
    this.round?.dispose();
    this.round = undefined;
    this.liveSeats.clear();
    this.liveFrameTimes.clear();
    this.senders.clear();
  }

  private requireRound(): RoundSession {
    if (!this.round) {
      throw new AppError('ERR_ROOM_STATE', 'no round in progress');
    }
    return this.round;
  }

  // ---------------------------------------------------------------- presence

  bind(seat: Seat, sender: SeatSender): void {
    this.senders.set(seat, sender);
  }

  unbind(seat: Seat): void {
    this.senders.delete(seat);
  }

  hasSender(seat: Seat): boolean {
    return this.senders.has(seat);
  }

  markConnected(seat: Seat): void {
    const player = this.players.get(seat);
    if (!player) return;
    player.connected = true;
    player.lastSeen = this.deps.now();
    // 0.16.0：此前因离线被自动准备/代打的座位，本人回来即归还控制权（不再 AI 代打）
    if (this.awayAutoSeats.delete(seat)) {
      this.autoPlaySeats.delete(seat);
    }
    this.touch();
    if (this.abortNotice) {
      this.sendTo(seat, 'game.aborted', { reason: this.abortNotice });
      this.abortNotice = undefined;
    }
    this.broadcastState();
    // 重连即全量：把自己的手牌和当前墩补回去
    if (this.round) {
      for (const frame of this.round.syncFrames(seat)) {
        this.sendTo(seat, frame.type, frame.data);
      }
    }
    // 结算页已全部准备（比如点完准备后短时断线又重连）：重连回来直接续局
    this.maybeStartFromReady();
  }

  markDisconnected(seat: Seat): void {
    const player = this.players.get(seat);
    if (!player) return;
    player.connected = false;
    player.lastSeen = this.deps.now();
    this.liveSeats.delete(seat);
    this.liveFrameTimes.delete(seat);
    this.touch();
    this.broadcastState();
  }

  // ---------------------------------------------------------------- transport

  stateView(seat: Seat): RoomStateView {
    const round = this.round;
    const seats: SeatView[] = SEATS.map((s) => {
      const player = this.players.get(s);
      if (!player) return { seat: s, occupied: false };
      const view: SeatView = {
        seat: s,
        occupied: true,
        playerId: player.playerId,
        nickname: player.nickname,
        ready: player.ready,
        connected: player.connected,
        isHost: s === this.hostSeatValue,
        autoPlay: this.isAutoPlay(s),
        isBot: player.isBot === true,
      };
      if (round) view.handCount = round.handCounts[s] ?? 0;
      return view;
    });

    const dealerSeat = round ? round.dealerSeat : this.match.dealerSeat;
    const game: GameView = {
      roundNo: this.match.roundNo,
      level: round ? round.roundLevel : this.match.levels[teamOf(dealerSeat)],
      levels: round ? round.matchLevels : this.match.levels,
      trumpSuit: round ? round.trumpSuit : this.match.trumpSuit,
      dealerSeat,
      mySeat: seat,
      myHandCount: round ? (round.handCounts[seat] ?? 0) : 0,
      handCounts: round ? round.handCounts : [0, 0, 0, 0],
      autoPlay: SEATS.map((s) => this.isAutoPlay(s)),
      xianPoints: round ? round.xianPoints : 0,
      dealerPoints: round ? round.dealerPoints : 0,
      bottomJokers: round ? round.bottomJokers : 0,
      bottomRevealed: round ? round.bottomRevealedValue : false,
      ...(round && round.bottomRevealedValue ? { bottomCards: round.bottomCardsView } : {}),
      seatPoints: round ? round.seatPointsView : [0, 0, 0, 0],
      currentSeat: round ? round.currentSeat : null,
      deadline: round ? round.deadline : null,
      trickIndex: round ? round.trickIndex : 0,
      scores: round ? round.matchScores : this.match.scores,
      matchOver: round ? round.matchOver : this.match.matchOver,
      winnerTeam: round ? round.matchWinner : this.match.winnerTeam,
    };

    return {
      roomCode: this.code,
      phase: this.phaseValue,
      hostSeat: this.hostSeatValue,
      mySeat: seat,
      round: this.roundValue,
      ruleset: this.deps.rules.ruleset,
      configVersion: this.deps.rules.configVersion,
      ruleMode: this.ruleModeValue,
      seats,
      game,
      autoNext: this.autoNextValue,
      readyDeadline: this.phaseValue === 'SETTLING' ? (this.readyDeadlineValue ?? null) : null,
      autoNextDeadline: this.phaseValue === 'SETTLING' ? (this.autoNextDeadlineValue ?? null) : null,
      public: this.publicValue,
      ...(this.publicNameValue ? { publicName: this.publicNameValue } : {}),
      liveSeats: [...this.liveSeats].sort((a, b) => a - b),
    };
  }

  sendTo(seat: Seat, type: string, data: Record<string, unknown>): void {
    const sender = this.senders.get(seat);
    if (!sender) return;
    this.seq += 1;
    sender({
      v: PROTOCOL_VERSION,
      type,
      seq: this.seq,
      ts: this.deps.now(),
      roomCode: this.code,
      data,
    });
  }

  broadcast(type: string, data: Record<string, unknown>): void {
    const senderSeats = [...this.senders.keys()];
    if (senderSeats.length === 0) return;
    this.seq += 1;
    const frame: Envelope = {
      v: PROTOCOL_VERSION,
      type,
      seq: this.seq,
      ts: this.deps.now(),
      roomCode: this.code,
      data,
    };
    for (const seat of senderSeats) {
      this.senders.get(seat)?.(frame);
    }
  }

  /** 0.14.0 只发给除某个座位外的其他在座玩家（实时连麦不回放给自己） */
  broadcastExcept(exceptSeat: Seat, type: string, data: Record<string, unknown>): void {
    const senderSeats = [...this.senders.keys()];
    if (senderSeats.length === 0) return;
    this.seq += 1;
    const frame: Envelope = {
      v: PROTOCOL_VERSION,
      type,
      seq: this.seq,
      ts: this.deps.now(),
      roomCode: this.code,
      data,
    };
    for (const seat of senderSeats) {
      if (seat === exceptSeat) continue;
      this.senders.get(seat)?.(frame);
    }
  }

  broadcastState(): void {
    const senderSeats = [...this.senders.keys()];
    if (senderSeats.length === 0) return;
    this.seq += 1;
    const seq = this.seq;
    const ts = this.deps.now();
    for (const seat of senderSeats) {
      const sender = this.senders.get(seat);
      if (!sender) continue;
      sender({
        v: PROTOCOL_VERSION,
        type: 'room.state',
        seq,
        ts,
        roomCode: this.code,
        data: this.stateView(seat),
      });
    }
  }

  // ---------------------------------------------------------------- internal

  persist(): void {
    this.deps.persist(this);
  }

  private touch(): void {
    this.updatedAt = this.deps.now();
    this.persist();
  }

  private allocateSeat(): Seat {
    for (const seat of SEATS) {
      if (!this.players.has(seat)) return seat;
    }
    throw new AppError('ERR_ROOM_FULL', 'no free seat');
  }

  private requirePhase(...allowed: RoomPhase[]): void {
    if (!allowed.includes(this.phaseValue)) {
      throw new AppError('ERR_ROOM_STATE', `phase is ${this.phaseValue}`);
    }
  }

  private requireHost(seat: Seat): void {
    if (seat !== this.hostSeatValue) {
      throw new AppError('ERR_NOT_HOST', 'not host');
    }
  }
}