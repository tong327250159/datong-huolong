import type { WebSocket } from 'ws';
import type { AppConfig } from '../config';
import {
  PROTOCOL_VERSION,
  optionalString,
  requireBoolean,
  requireSeat,
  requireString,
  requireStringArray,
  sanitizeNickname,
  type Envelope,
  type IncomingData,
} from '../protocol/envelope';
import { AppError, type ErrorCode } from '../protocol/errors';
import type { Logger } from '../log/logger';
import type { JoinResult, RoomManager } from '../rooms/manager';
import { isInRound, type Room, type Seat } from '../rooms/room';
import { newPlayerId } from '../security/crypto';
import type { FixedWindowLimiter, LockoutTracker } from '../security/ratelimit';

export interface ClientConn {
  id: string;
  ip: string;
  socket: WebSocket;
  playerId: string;
  roomCode?: string;
  seat?: Seat;
  helloDone: boolean;
  alive: boolean;
  badFrames: number;
  closed: boolean;
}

export interface HandlerContext {
  config: AppConfig;
  logger: Logger;
  rooms: RoomManager;
  joinLimiter: FixedWindowLimiter;
  createRoomLimiter: FixedWindowLimiter;
  passwordLock: LockoutTracker;
  sendDirect(conn: ClientConn, type: string, data: Record<string, unknown>): void;
  sendError(conn: ClientConn, code: ErrorCode, message?: string): void;
  attach(conn: ClientConn, room: Room, seat: Seat): void;
  detach(conn: ClientConn): void;
  closeSeat(roomCode: string, seat: Seat, code: string, reason: string): void;
}

/** hello 之外的所有帧都要求先握手 */
const PUBLIC_TYPES = new Set(['hello', 'ping']);

export function handleFrame(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  if (!PUBLIC_TYPES.has(env.type) && !conn.helloDone) {
    throw new AppError('ERR_BAD_REQUEST', 'hello required before any other frame');
  }

  switch (env.type) {
    case 'hello':
      onHello(ctx, conn, env);
      return;
    case 'ping':
      conn.alive = true;
      ctx.sendDirect(conn, 'pong', {});
      return;

    case 'room.create':
      onRoomCreate(ctx, conn, env);
      return;
    case 'room.join':
      onRoomJoin(ctx, conn, env);
      return;
    case 'room.publicList':
      ctx.sendDirect(conn, 'lobby.publicRooms', { rooms: ctx.rooms.publicRoomSummaries() });
      return;
    case 'room.joinPublic':
      onRoomJoinPublic(ctx, conn, env);
      return;
    case 'room.ready':
      onRoomReady(ctx, conn, env);
      return;
    case 'room.start':
      withRoom(ctx, conn, (room, seat) => room.start(seat));
      return;
    case 'room.kick':
      withRoom(ctx, conn, (room, seat) => {
        const target = requireSeat(env.data, 'targetSeat');
        room.kick(seat, target);
        ctx.closeSeat(room.code, target, '4003', 'kicked_by_host');
      });
      return;
    case 'room.fillBots':
      onRoomFillBots(ctx, conn, env);
      return;
    case 'room.dissolve':
      withRoom(ctx, conn, (room, seat) => {
        room.dissolve(seat);
        ctx.rooms.destroyRoom(room.code);
      });
      return;
    case 'room.nextRound':
      withRoom(ctx, conn, (room, seat) => room.nextRound(seat));
      return;
    case 'room.autoNext':
      withRoom(ctx, conn, (room, seat) => {
        room.setAutoNext(seat, requireBoolean(env.data, 'on'));
      });
      return;
    case 'room.ruleMode':
      withRoom(ctx, conn, (room, seat) => {
        const mode = requireString(env.data, 'mode');
        if (mode !== 'standard' && mode !== 'fast') {
          throw new AppError('ERR_BAD_REQUEST', 'field mode must be standard or fast');
        }
        room.setRuleMode(seat, mode);
      });
      return;
    case 'room.auto':
      withRoom(ctx, conn, (room, seat) => {
        const on = env.data.auto !== false;
        room.setAutoPlay(seat, on);
      });
      return;
    case 'room.leave':
      onRoomLeave(ctx, conn);
      return;
    case 'room.sync':
      withRoom(ctx, conn, (room, seat) => {
        room.sendTo(seat, 'room.state', room.stateView(seat));
        // 重连即全量：补一份自己的手牌和当前墩
        const round = room.currentRound;
        if (round) {
          for (const frame of round.syncFrames(seat)) {
            room.sendTo(seat, frame.type, frame.data);
          }
        }
      });
      return;

    case 'game.chat':
      withRoom(ctx, conn, (room, seat) => {
        const text = typeof env.data.text === 'string' ? env.data.text : '';
        room.chat(seat, text);
      });
      return;
    case 'game.voice':
      withRoom(ctx, conn, (room, seat) => {
        const mime = typeof env.data.mime === 'string' ? env.data.mime : '';
        const data = typeof env.data.data === 'string' ? env.data.data : '';
        const duration = typeof env.data.durationMs === 'number' ? env.data.durationMs : Number(env.data.durationMs);
        room.voice(seat, mime, data, duration);
      });
      return;
    case 'voice.live.join':
      withRoom(ctx, conn, (room, seat) => room.joinLive(seat));
      return;
    case 'voice.live.leave':
      withRoom(ctx, conn, (room, seat) => room.leaveLive(seat));
      return;
    case 'voice.live.frame':
      withRoom(ctx, conn, (room, seat) => {
        const pcm = typeof env.data.pcm === 'string' ? env.data.pcm : '';
        room.liveFrame(seat, pcm);
      });
      return;
    case 'game.declare':
      onGameDeclare(ctx, conn, env);
      return;
    case 'game.bury':
      onGameBury(ctx, conn, env);
      return;
    case 'game.zhaixing':
      onGameZhaixing(ctx, conn, env);
      return;
    case 'game.zhaixing.skip':
      withRoom(ctx, conn, (room, seat) => room.skipZhaixing(seat));
      return;
    case 'game.play':
      onGamePlay(ctx, conn, env);
      return;

    case 'room.reset':
      if (!ctx.config.allowDevCommands) {
        throw new AppError('ERR_UNSUPPORTED_RULE', 'dev command disabled');
      }
      withRoom(ctx, conn, (room, seat) => {
        if (seat !== room.hostSeat) throw new AppError('ERR_NOT_HOST', 'not host');
        room.resetToWaiting();
      });
      return;

    default:
      throw new AppError('ERR_BAD_REQUEST', `unknown type ${env.type}`);
  }
}

function onHello(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  if (conn.helloDone) {
    throw new AppError('ERR_BAD_REQUEST', 'duplicate hello');
  }

  const version = env.data.protocolVersion;
  if (version !== PROTOCOL_VERSION) {
    throw new AppError('ERR_VERSION', 'protocol version mismatch');
  }

  const sessionToken = optionalString(env.data, 'sessionToken', 128);
  conn.playerId = newPlayerId();

  let resumed: { room: Room; seat: Seat } | undefined;
  if (sessionToken) {
    const found = ctx.rooms.resume(sessionToken);
    if (!found) {
      throw new AppError('ERR_SESSION', 'session expired or unknown');
    }
    conn.playerId = found.player.playerId;
    ctx.attach(conn, found.room, found.player.seat);
    found.room.markConnected(found.player.seat);
    resumed = { room: found.room, seat: found.player.seat };
  }

  conn.helloDone = true;
  ctx.sendDirect(conn, 'hello.ok', {
    playerId: conn.playerId,
    serverTime: Date.now(),
    protocolVersion: PROTOCOL_VERSION,
  });

  if (resumed) {
    const player = resumed.room.getPlayer(resumed.seat);
    if (player) {
      ctx.sendDirect(conn, 'session.issued', {
        token: player.token,
        playerId: player.playerId,
        seat: player.seat,
        roomCode: resumed.room.code,
      });
    }
    resumed.room.sendTo(resumed.seat, 'room.state', resumed.room.stateView(resumed.seat));
    ctx.logger.info('conn.resumed', { playerId: conn.playerId, roomCode: resumed.room.code });
  }
}

function onRoomCreate(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  requireNoRoom(ctx, conn);
  if (!ctx.createRoomLimiter.hit(conn.ip)) {
    throw new AppError('ERR_RATE_LIMIT', 'too many rooms created from this ip');
  }
  const nickname = sanitizeNickname(requireString(env.data, 'nickname', { min: 1, max: 32 }));
  const password = requireString(env.data, 'password', { min: 4, max: 32 });

  const { room, player, token } = ctx.rooms.createRoom(nickname, password);
  conn.playerId = player.playerId;
  ctx.attach(conn, room, player.seat);

  ctx.sendDirect(conn, 'session.issued', {
    token,
    playerId: player.playerId,
    seat: player.seat,
    roomCode: room.code,
    expiresInHours: ctx.config.tokenTtlHours,
  });
  room.broadcastState();
}

function onRoomJoin(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  requireNoRoom(ctx, conn);
  const code = requireString(env.data, 'roomCode', { min: 4, max: 8 }).toUpperCase();
  const password = requireString(env.data, 'password', { min: 1, max: 32 });
  const nickname = sanitizeNickname(requireString(env.data, 'nickname', { min: 1, max: 32 }));

  let result: JoinResult;
  const lockKey = `${conn.ip}|${code}`;
  const lockRemainMs = ctx.passwordLock.remainingLockMs(lockKey);
  if (lockRemainMs > 0) {
    throw new AppError('ERR_RATE_LIMIT', `too many password failures, retry in ${lockRemainMs}ms`);
  }
  if (!ctx.joinLimiter.hit(conn.ip)) {
    throw new AppError('ERR_RATE_LIMIT', 'too many join attempts');
  }

  try {
    result = ctx.rooms.joinRoom(code, password, nickname);
  } catch (error) {
    if (error instanceof AppError && error.code === 'ERR_ROOM_PASSWORD') {
      const locked = ctx.passwordLock.fail(lockKey);
      ctx.logger.warn('room.join.failed', { ip: conn.ip, roomCode: code, lockedMs: locked });
      throw new AppError('ERR_ROOM_PASSWORD', 'room or password wrong');
    }
    // 房间不存在与密码错误回同一个错误码，防止枚举房间
    if (error instanceof AppError && error.code === 'ERR_ROOM_NOT_FOUND') {
      throw new AppError('ERR_ROOM_PASSWORD', 'room or password wrong');
    }
    throw error;
  }
  ctx.passwordLock.succeed(lockKey);

  const { room, player, token } = result;
  conn.playerId = player.playerId;
  ctx.attach(conn, room, player.seat);

  ctx.sendDirect(conn, 'session.issued', {
    token,
    playerId: player.playerId,
    seat: player.seat,
    roomCode: room.code,
    expiresInHours: ctx.config.tokenTtlHours,
  });
  room.broadcastState();
}

/** 0.14.0 自由联机：无密码加入公共牌桌 */
function onRoomJoinPublic(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  requireNoRoom(ctx, conn);
  const code = requireString(env.data, 'roomCode', { min: 4, max: 8 }).toUpperCase();
  const nickname = sanitizeNickname(requireString(env.data, 'nickname', { min: 1, max: 32 }));
  if (!ctx.joinLimiter.hit(conn.ip)) {
    throw new AppError('ERR_RATE_LIMIT', 'too many join attempts');
  }
  const { room, player, token } = ctx.rooms.joinPublicRoom(code, nickname);
  conn.playerId = player.playerId;
  ctx.attach(conn, room, player.seat);
  ctx.sendDirect(conn, 'session.issued', {
    token,
    playerId: player.playerId,
    seat: player.seat,
    roomCode: room.code,
    expiresInHours: ctx.config.tokenTtlHours,
  });
  room.broadcastState();
}

function onRoomReady(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  const ready = requireBoolean(env.data, 'ready');
  withRoom(ctx, conn, (room, seat) => room.setReady(seat, ready));
}

/** 房主补位内置机器人：count 可省略（补满空位），也可传 1~3 */
function onRoomFillBots(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  const raw = env.data.count;
  let count: number | undefined;
  if (raw !== undefined) {
    if (typeof raw !== 'number' || !Number.isInteger(raw) || raw < 1 || raw > 3) {
      throw new AppError('ERR_BAD_REQUEST', 'field count must be an integer 1-3');
    }
    count = raw;
  }
  withRoom(ctx, conn, (room, seat) => {
    room.fillBots(seat, count);
  });
}

function onRoomLeave(ctx: HandlerContext, conn: ClientConn): void {
  withRoom(ctx, conn, (room, seat) => {
    if (isInRound(room.phase)) {
      // 对局中离开：转托管，下局开始前再真正移出。
      // 必须先 detach（解绑 sender）再广播托管的 room.state，否则离开者自己还会
      // 收到这一帧 room.state，客户端把刚清掉的 room 又设回来，卡在 0 张牌的牌桌。
      ctx.detach(conn);
      room.leaveDuringRound(seat);
      return;
    }
    room.removePlayer(seat);
    ctx.detach(conn);
    // 只剩机器人也算空房：公共牌桌清空复位复用，私人房直接销毁
    if (room.playerCount === 0 || !room.hasHumanPlayers()) {
      if (room.isPublic) {
        room.resetEmpty();
      } else {
        ctx.rooms.destroyRoom(room.code);
      }
    } else {
      room.broadcastState();
    }
  });
}

function onGameDeclare(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  // 亮主传 cardId，反主可传 cardIds（两张大王）
  const cardIds = Array.isArray(env.data.cardIds)
    ? requireStringArray(env.data, 'cardIds', { min: 1, max: 3 })
    : [requireString(env.data, 'cardId', { min: 1, max: 32 })];
  withRoom(ctx, conn, (room, seat) => room.declare(seat, cardIds));
}

function onGameBury(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  const cards = requireStringArray(env.data, 'cards', { min: 1, max: 6 });
  withRoom(ctx, conn, (room, seat) => room.bury(seat, cards));
}

function onGameZhaixing(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  const cardIds = requireStringArray(env.data, 'cardIds', { min: 1, max: 3 });
  withRoom(ctx, conn, (room, seat) => room.zhaixing(seat, cardIds));
}

function onGamePlay(ctx: HandlerContext, conn: ClientConn, env: Envelope<IncomingData>): void {
  const cards = requireStringArray(env.data, 'cards', { min: 1, max: 3 });
  withRoom(ctx, conn, (room, seat) => room.play(seat, cards));
}

function withRoom(
  ctx: HandlerContext,
  conn: ClientConn,
  fn: (room: Room, seat: Seat) => void,
): void {
  if (!conn.roomCode || conn.seat === undefined) {
    throw new AppError('ERR_ROOM_NOT_FOUND', 'not in a room');
  }
  const room = ctx.rooms.findRoom(conn.roomCode);
  if (!room) {
    throw new AppError('ERR_ROOM_NOT_FOUND', 'room not found');
  }
  fn(room, conn.seat);
}

function requireNoRoom(ctx: HandlerContext, conn: ClientConn): void {
  // 原房间已解散/被回收（列里查不到）时清掉连接上的残留绑定，允许直接建房/加房
  if (conn.roomCode && ctx.rooms.findRoom(conn.roomCode)) {
    throw new AppError('ERR_ROOM_STATE', 'already in a room');
  }
  conn.roomCode = undefined;
  conn.seat = undefined;
}