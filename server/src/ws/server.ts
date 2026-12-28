import {
  createServer as createHttpServer,
  type IncomingMessage,
  type Server as HttpServer,
  type ServerResponse,
} from 'node:http';
import { createServer as createHttpsServer, type Server as HttpsServer } from 'node:https';
import { readFileSync } from 'node:fs';
import { createSecureContext } from 'node:tls';
import { WebSocketServer, WebSocket } from 'ws';
import type { AppConfig } from '../config';
import type { Db } from '../db/sqlite';
import type { Logger } from '../log/logger';
import { PROTOCOL_VERSION, parseEnvelope } from '../protocol/envelope';
import { AppError, ERROR_MESSAGES, isAppError, type ErrorCode } from '../protocol/errors';
import { RoomManager } from '../rooms/manager';
import type { Room, Seat } from '../rooms/room';
import { newConnectionId } from '../security/crypto';
import { FixedWindowLimiter, FrameRateGuard, LockoutTracker } from '../security/ratelimit';
import { handleFrame, type ClientConn, type HandlerContext } from './handlers';

const HEARTBEAT_INTERVAL_MS = 15_000;
const HEARTBEAT_TIMEOUT_MS = 45_000;
const IDLE_SWEEP_INTERVAL_MS = 5 * 60_000;
/** 对局巡检间隔：整桌长时间无进展就作废本局 */
const ROUND_TICK_INTERVAL_MS = 5_000;
const MAX_BAD_FRAMES = 5;

export interface Runtime {
  config: AppConfig;
  logger: Logger;
  db: Db;
  rooms: RoomManager;
}

export function createRuntime(config: AppConfig, logger: Logger, db: Db): Runtime {
  const rooms = new RoomManager({ config, logger, db });
  rooms.restore();
  rooms.ensurePublicRooms(config.publicRooms);
  return { config, logger, db, rooms };
}

export interface ServerHandle {
  port: number;
  close(): Promise<void>;
}

function normalizeIp(raw: string | undefined): string {
  if (!raw) return 'unknown';
  const ip = raw.startsWith('::ffff:') ? raw.slice(7) : raw;
  return ip;
}

export async function startServer(runtime: Runtime): Promise<ServerHandle> {
  const { config, logger, db, rooms } = runtime;
  const startedAt = Date.now();

  const conns = new Map<WebSocket, ClientConn>();
  const rateGuards = new Map<string, FrameRateGuard>();
  const ipCount = new Map<string, number>();
  const joinLimiter = new FixedWindowLimiter(config.limits.joinAttemptsPerMinute, 60_000);
  const createRoomLimiter = new FixedWindowLimiter(config.limits.createRoomPerMinutePerIp, 60_000);
  const passwordLock = new LockoutTracker(
    config.limits.passwordFailThreshold,
    config.limits.passwordFailLockMs,
  );

  let directSeq = 0;

  const sendJson = (socket: WebSocket, frame: unknown): void => {
    if (socket.readyState !== WebSocket.OPEN) return;
    socket.send(JSON.stringify(frame));
  };

  const sendDirect = (
    conn: ClientConn,
    type: string,
    data: Record<string, unknown>,
  ): void => {
    directSeq += 1;
    sendJson(conn.socket, {
      v: PROTOCOL_VERSION,
      type,
      seq: directSeq,
      ts: Date.now(),
      data,
    });
  };

  const sendError = (conn: ClientConn, code: ErrorCode, message?: string): void => {
    sendDirect(conn, 'error', {
      code,
      message: message ?? ERROR_MESSAGES[code],
    });
  };

  const attach = (conn: ClientConn, room: Room, seat: Seat): void => {
    conn.roomCode = room.code;
    conn.seat = seat;
    room.bind(seat, (frame) => sendJson(conn.socket, frame));
  };

  const detach = (conn: ClientConn): void => {
    if (!conn.roomCode || conn.seat === undefined) return;
    const room = rooms.findRoom(conn.roomCode);
    if (room) {
      room.unbind(conn.seat);
      room.markDisconnected(conn.seat);
    }
    conn.roomCode = undefined;
    conn.seat = undefined;
  };

  const closeSeat = (roomCode: string, seat: Seat, code: string, reason: string): void => {
    for (const conn of conns.values()) {
      if (conn.roomCode === roomCode && conn.seat === seat) {
        conn.socket.close(Number.parseInt(code, 10), reason);
      }
    }
  };

  const ctx: HandlerContext = {
    config,
    logger,
    rooms,
    joinLimiter,
    createRoomLimiter,
    passwordLock,
    sendDirect,
    sendError,
    attach,
    detach,
    closeSeat,
  };

  const onRequest = (req: IncomingMessage, res: ServerResponse): void => {
    if (req.method === 'GET' && req.url === '/healthz') {
      const body = JSON.stringify({
        ok: true,
        rooms: rooms.roomCount,
        publicRooms: rooms.publicRoomSummaries().length,
        publicWaiting: rooms.publicRoomSummaries().filter((r) => r.joinable).length,
        uptimeMs: Date.now() - startedAt,
        tls: config.tls !== null,
      });
      res.writeHead(200, { 'content-type': 'application/json; charset=utf-8' });
      res.end(body);
      return;
    }
    res.writeHead(426, { 'content-type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ ok: false, error: 'websocket only' }));
  };

  // 单端口：配了 TLS_CERT_FILE + TLS_KEY_FILE 就是 https + wss，否则明文 http + ws（仅内网调试）
  let httpServer: HttpServer | HttpsServer;
  if (config.tls) {
    let cert: Buffer;
    let key: Buffer;
    try {
      cert = readFileSync(config.tls.certFile);
      key = readFileSync(config.tls.keyFile);
      // 提前校验一遍，证书/私钥不匹配或格式不对时给出明确报错，而不是等第一个连接才炸
      createSecureContext({ cert, key });
    } catch (error) {
      throw new Error(
        `TLS 证书/私钥加载失败（${config.tls.certFile} / ${config.tls.keyFile}）：` +
          (error instanceof Error ? error.message : String(error)),
      );
    }
    httpServer = createHttpsServer({ cert, key }, onRequest);
    logger.info('server.tls', { certFile: config.tls.certFile, keyFile: config.tls.keyFile });
  } else {
    httpServer = createHttpServer(onRequest);
  }

  const wss = new WebSocketServer({
    server: httpServer,
    maxPayload: config.maxFrameBytes,
    perMessageDeflate: false,
  });

  wss.on('connection', (socket: WebSocket, req: IncomingMessage) => {
    const ip = normalizeIp(req.socket.remoteAddress);
    const current = ipCount.get(ip) ?? 0;
    if (current >= config.limits.maxConnectionsPerIp) {
      socket.close(4029, 'too many connections from this ip');
      return;
    }
    ipCount.set(ip, current + 1);

    const conn: ClientConn = {
      id: newConnectionId(),
      ip,
      socket,
      playerId: '',
      helloDone: false,
      alive: true,
      badFrames: 0,
      closed: false,
    };
    conns.set(socket, conn);
    rateGuards.set(conn.id, new FrameRateGuard(config.limits.framesPerSecondPerSocket));
    logger.info('conn.open', { connId: conn.id, ip, total: conns.size });

    const handleError = (error: unknown): void => {
      if (isAppError(error)) {
        logger.warn('frame.rejected', {
          connId: conn.id,
          code: error.code,
          detail: error.message,
        });
        sendError(conn, error.code);
        if (error.code === 'ERR_BAD_REQUEST' || error.code === 'ERR_VERSION') {
          conn.badFrames += 1;
          if (conn.badFrames >= MAX_BAD_FRAMES) {
            socket.close(4008, 'too many bad frames');
          }
        }
        return;
      }
      logger.error('frame.crashed', {
        connId: conn.id,
        detail: error instanceof Error ? error.message : String(error),
      });
      sendError(conn, 'ERR_INTERNAL');
    };

    socket.on('message', (raw: Buffer | ArrayBuffer | Buffer[], isBinary: boolean) => {
      if (isBinary) {
        handleError(new AppError('ERR_BAD_REQUEST', 'binary frame is not supported'));
        return;
      }
      const guard = rateGuards.get(conn.id);
      if (guard && !guard.allow()) {
        conn.badFrames += 1;
        sendError(conn, 'ERR_RATE_LIMIT');
        if (conn.badFrames >= 3) socket.close(4008, 'rate limit');
        return;
      }

      const text = Array.isArray(raw) ? Buffer.concat(raw).toString('utf8') : raw.toString('utf8');
      let envelope;
      try {
        envelope = parseEnvelope(text, config.maxFrameBytes);
      } catch (error) {
        handleError(error);
        return;
      }

      try {
        handleFrame(ctx, conn, envelope);
      } catch (error) {
        handleError(error);
      }
    });

    socket.on('pong', () => {
      conn.alive = true;
    });

    const cleanup = (): void => {
      if (conn.closed) return;
      conn.closed = true;
      conns.delete(socket);
      rateGuards.delete(conn.id);
      const left = (ipCount.get(ip) ?? 1) - 1;
      if (left <= 0) ipCount.delete(ip);
      else ipCount.set(ip, left);
      detach(conn);
      logger.info('conn.closed', { connId: conn.id, roomCode: conn.roomCode, total: conns.size });
    };

    socket.on('close', cleanup);
    socket.on('error', (error: Error) => {
      logger.warn('conn.error', { connId: conn.id, detail: error.message });
      cleanup();
    });
  });

  const heartbeat = setInterval(() => {
    for (const conn of conns.values()) {
      if (!conn.alive) {
        logger.warn('conn.heartbeat.timeout', { connId: conn.id });
        conn.socket.terminate();
        continue;
      }
      conn.alive = false;
      try {
        conn.socket.ping();
      } catch {
        conn.socket.terminate();
      }
    }
  }, HEARTBEAT_INTERVAL_MS);
  heartbeat.unref?.();

  const sweeper = setInterval(() => {
    try {
      const removed = rooms.sweepIdleRooms();
      db.maintenance(Date.now(), config.room.archiveRetentionDays);
      if (removed > 0) logger.info('rooms.swept', { removed });
    } catch (error) {
      logger.error('rooms.sweep.failed', {
        detail: error instanceof Error ? error.message : String(error),
      });
    }
  }, IDLE_SWEEP_INTERVAL_MS);
  sweeper.unref?.();

  const roundTicker = setInterval(() => {
    try {
      const aborted = rooms.tick();
      if (aborted > 0) logger.warn('rooms.stalled.aborted', { count: aborted });
    } catch (error) {
      logger.error('rooms.tick.failed', {
        detail: error instanceof Error ? error.message : String(error),
      });
    }
  }, ROUND_TICK_INTERVAL_MS);
  roundTicker.unref?.();

  await new Promise<void>((resolve, reject) => {
    httpServer.once('error', reject);
    httpServer.listen(config.port, config.host, () => {
      httpServer.removeListener('error', reject);
      resolve();
    });
  });

  const address = httpServer.address();
  const boundPort = typeof address === 'object' && address ? address.port : config.port;

  logger.info('server.listening', {
    host: config.host,
    port: boundPort,
    tls: config.tls !== null,
    rooms: rooms.roomCount,
    heartbeatMs: HEARTBEAT_INTERVAL_MS,
    heartbeatTimeoutMs: HEARTBEAT_TIMEOUT_MS,
  });

  return {
    port: boundPort,
    async close(): Promise<void> {
      clearInterval(heartbeat);
      clearInterval(sweeper);
      clearInterval(roundTicker);
      for (const conn of conns.values()) {
        conn.socket.close(1001, 'server shutdown');
      }
      await new Promise<void>((resolve) => {
        wss.close(() => resolve());
      });
      await new Promise<void>((resolve) => {
        httpServer.close(() => resolve());
      });
      logger.info('server.closed', {});
    },
  };
}