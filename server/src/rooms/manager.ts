import type { AppConfig } from '../config';
import type { Db } from '../db/sqlite';
import type { Logger } from '../log/logger';
import { AppError } from '../protocol/errors';
import { getRules, type Ruleset } from '../game/rules';
import { generateRoomCode, hashPassword, isRoomCodeShaped, newPlayerId, newToken } from '../security/crypto';
import {
  Room,
  type PlayerState,
  type RoomDeps,
  type RoomSnapshot,
} from './room';

export interface ManagerOptions {
  config: AppConfig;
  logger: Logger;
  db: Db;
  now?: () => number;
  onGameStart?: RoomDeps['onGameStart'];
  /** 规则集，默认从 rules.config.json 读取 */
  rules?: Ruleset;
  /** 定时器，默认 setTimeout（unref，不阻塞进程退出） */
  schedule?: (fn: () => void, ms: number) => () => void;
  seed?: () => number;
}

export interface JoinResult {
  room: Room;
  player: PlayerState;
  token: string;
}

export interface ResumeResult {
  room: Room;
  player: PlayerState;
}

/** 0.14.0 公共牌桌摘要（大厅自由联机列表用，不含密码/token） */
export interface PublicRoomSummary {
  roomCode: string;
  name: string;
  occupied: number;
  maxPlayers: number;
  phase: string;
  joinable: boolean;
  inRound: boolean;
  hostNickname: string;
}

const MAX_CODE_ATTEMPTS = 64;
/** 公共牌桌房号前缀 + 尾字符（只用房号字母表，避开 0/O/1/I） */
const PUBLIC_ROOM_PREFIX = 'PUBT';
const PUBLIC_ROOM_TAIL = 'ABCDEFGHJK';
const PUBLIC_ROOM_PASSWORD = 'public-table-no-password';

/** 默认定时器：unref 掉，避免测试/退出时被挂住的定时器拖住进程 */
function defaultSchedule(fn: () => void, ms: number): () => void {
  const timer = setTimeout(fn, ms);
  timer.unref?.();
  return () => clearTimeout(timer);
}

/** 时间参数优先取 rules.config.json 的 timers 段，缺省用兜底值 */
function timerFromRules(rules: Ruleset, key: string, fallback: number): number {
  const raw = (rules.timers as Record<string, unknown> | undefined)?.[key];
  return typeof raw === 'number' && Number.isFinite(raw) ? raw : fallback;
}

export class RoomManager {
  private readonly rooms = new Map<string, Room>();

  private readonly now: () => number;

  private readonly deps: RoomDeps;

  constructor(private readonly opts: ManagerOptions) {
    this.now = opts.now ?? (() => Date.now());
    const rules = opts.rules ?? getRules();
    this.deps = {
      now: this.now,
      logger: opts.logger,
      maxPlayers: opts.config.room.maxPlayers,
      onGameStart: opts.onGameStart,
      rules,
      schedule: opts.schedule ?? defaultSchedule,
      stallTimeoutMs: timerFromRules(rules, 'stallTimeoutMs', 180_000),
      offlineAutoAfterMs: timerFromRules(rules, 'offlineAutoAfterMs', 180_000),
      nextRoundDelayMs: timerFromRules(rules, 'nextRoundDelayMs', 6_000),
      settlingReadyTimeoutMs: timerFromRules(rules, 'settlingReadyTimeoutMs', 20_000),
      autoNextDelayMs: timerFromRules(rules, 'autoNextDelayMs', 12_000),
      seed: opts.seed ?? (() => Math.floor(Math.random() * 0x7fffffff)),
      persist: (room: Room) => {
        this.opts.db.upsertRoom(room.toRecord());
      },
    };
  }

  get roomCount(): number {
    return this.rooms.size;
  }

  /** 进程重启后从 SQLite 恢复所有未结束房间 */
  restore(): number {
    const records = this.opts.db.listRooms();
    let restored = 0;
    for (const record of records) {
      const room = Room.fromRecord(this.deps, record);
      if (room.phase === 'DISSOLVED') {
        this.opts.db.deleteRoom(record.code);
        continue;
      }
      this.rooms.set(room.code, room);
      restored += 1;
    }
    this.opts.logger.info('rooms.restored', { count: restored });
    return restored;
  }

  /** 0.14.0 预置公共牌桌：服务启动时创建/补齐到 count 张，重启后复用已存在的公共房 */
  ensurePublicRooms(count: number): void {
    const total = Math.max(0, Math.min(PUBLIC_ROOM_TAIL.length, Math.floor(count)));
    for (let i = 0; i < total; i += 1) {
      const code = `${PUBLIC_ROOM_PREFIX}${PUBLIC_ROOM_TAIL[i]}`;
      const existing = this.rooms.get(code);
      if (existing) {
        // 服务重启后公共牌桌统一清空为可自由加入的新桌，避免旧连接占座
        if (existing.isPublic) existing.resetEmpty();
        continue;
      }
      const name = `自由牌桌 ${i + 1}`;
      const room = new Room(this.deps, code, hashPassword(`${PUBLIC_ROOM_PASSWORD}:${code}`), undefined, {
        public: true,
        publicName: name,
      });
      this.rooms.set(code, room);
      room.persist();
    }
    this.opts.logger.info('rooms.public.ready', { count: total });
  }

  /** 大厅/自由联机列表：10 张公共牌桌按房号排序，返回人数与当前状态 */
  publicRoomSummaries(): PublicRoomSummary[] {
    return [...this.rooms.values()]
      .filter((room) => room.isPublic)
      .sort((a, b) => a.code.localeCompare(b.code))
      .map((room) => {
        const players = room.listPlayers();
        const host = players.find((p) => p.seat === room.hostSeat);
        const inRound = room.phase !== 'WAITING' && room.phase !== 'FINISHED';
        return {
          roomCode: room.code,
          name: room.publicName,
          occupied: players.length,
          maxPlayers: this.opts.config.room.maxPlayers,
          phase: room.phase,
          joinable: !inRound && !room.isFull,
          inRound,
          hostNickname: host?.nickname ?? '',
        };
      });
  }

  /** 自由加入公共牌桌：无需密码，只校验是否满员/是否对局中 */
  joinPublicRoom(code: string, nickname: string): JoinResult {
    const room = this.requireRoom(code);
    if (!room.isPublic) {
      throw new AppError('ERR_ROOM_NOT_FOUND', 'room not found');
    }
    if (room.phase !== 'WAITING' && room.phase !== 'FINISHED') {
      throw new AppError('ERR_ROOM_STATE', 'room is in round');
    }
    if (room.isFull) {
      throw new AppError('ERR_ROOM_FULL', 'room is full');
    }
    const token = newToken();
    const player = room.addPlayer({
      nickname,
      playerId: newPlayerId(),
      token,
    });
    this.persistSession(room.code, player);
    this.opts.logger.info('room.public.joined', { roomCode: room.code, seat: player.seat });
    return { room, player, token };
  }

  createRoom(nickname: string, password: string): JoinResult {
    const code = this.allocateCode();
    const token = newToken();
    const room = new Room(this.deps, code, hashPassword(password));
    const player = room.addPlayer({
      nickname,
      playerId: newPlayerId(),
      token,
    });
    this.rooms.set(code, room);
    this.persistSession(room.code, player);
    this.opts.logger.info('room.created', { roomCode: code, seat: player.seat });
    return { room, player, token };
  }

  joinRoom(code: string, password: string, nickname: string): JoinResult {
    const room = this.requireRoom(code);
    if (!room.checkPassword(password)) {
      throw new AppError('ERR_ROOM_PASSWORD', 'bad password');
    }
    const token = newToken();
    const player = room.addPlayer({
      nickname,
      playerId: newPlayerId(),
      token,
    });
    this.persistSession(room.code, player);
    return { room, player, token };
  }

  /** 用 token 恢复座位（重连 / 服务重启后回连） */
  resume(token: string): ResumeResult | undefined {
    const session = this.opts.db.getSession(token);
    if (!session) return undefined;
    if (session.expiresAt <= this.now()) {
      this.opts.db.deleteSession(token);
      return undefined;
    }
    const room = this.rooms.get(session.roomCode);
    if (!room) return undefined;
    const player = room.findByToken(token);
    if (!player) return undefined;
    return { room, player };
  }

  findRoom(code: string): Room | undefined {
    return this.rooms.get(code.trim().toUpperCase());
  }

  requireRoom(code: string): Room {
    const normalized = code.trim().toUpperCase();
    if (!isRoomCodeShaped(normalized)) {
      // 房间码格式不对也回同样的错误，避免被用来探测房间是否存在
      throw new AppError('ERR_ROOM_NOT_FOUND', 'room not found');
    }
    const room = this.rooms.get(normalized);
    if (!room || room.phase === 'DISSOLVED') {
      throw new AppError('ERR_ROOM_NOT_FOUND', 'room not found');
    }
    return room;
  }

  /** 房间彻底销毁（解散后调用） */
  destroyRoom(code: string): void {
    const room = this.rooms.get(code);
    room?.dispose();
    this.rooms.delete(code);
    this.opts.db.deleteRoom(code);
    this.opts.db.deleteRoomSessions(code);
    this.opts.logger.info('room.destroyed', { roomCode: code });
  }

  /** 巡检所有房间：整桌长时间无进展就判死（QQ 那桌卡死的教训） */
  tick(): number {
    let aborted = 0;
    for (const room of this.rooms.values()) {
      const before = room.phase;
      room.tick();
      if (before !== room.phase && room.phase === 'WAITING') aborted += 1;
    }
    return aborted;
  }

  /** 回收长时间无人的等待房间 */
  sweepIdleRooms(): number {
    const deadline = this.now() - this.opts.config.room.idleTimeoutMs;
    let removed = 0;
    for (const room of [...this.rooms.values()]) {
      if (room.isPublic) continue; // 公共牌桌由 ensurePublicRooms 维护，永不回收
      const idle = room.phase === 'WAITING' || room.phase === 'DISSOLVED';
      const noOnline = room.listPlayers().every((p) => p.isBot === true || !p.connected);
      if (idle && noOnline && room.lastActivityAt < deadline) {
        this.destroyRoom(room.code);
        removed += 1;
      }
    }
    return removed;
  }

  listRoomCodes(): string[] {
    return [...this.rooms.keys()];
  }

  private allocateCode(): string {
    const length = this.opts.config.room.codeLength;
    for (let i = 0; i < MAX_CODE_ATTEMPTS; i += 1) {
      const code = generateRoomCode(length);
      if (!this.rooms.has(code)) return code;
    }
    throw new AppError('ERR_INTERNAL', 'cannot allocate room code');
  }

  private persistSession(roomCode: string, player: PlayerState): void {
    const now = this.now();
    this.opts.db.putSession({
      token: player.token,
      playerId: player.playerId,
      roomCode,
      seat: player.seat,
      createdAt: now,
      expiresAt: now + this.opts.config.tokenTtlHours * 60 * 60 * 1000,
    });
  }
}

export function roomSnapshotOf(room: Room): RoomSnapshot {
  return JSON.parse(room.toRecord().snapshot) as RoomSnapshot;
}