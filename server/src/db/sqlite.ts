import { mkdirSync } from 'node:fs';
import { dirname } from 'node:path';
import Database from 'better-sqlite3';
import type { Logger } from '../log/logger';

export interface RoomRecord {
  code: string;
  passwordHash: string;
  hostSeat: number;
  phase: string;
  snapshot: string;
  createdAt: number;
  updatedAt: number;
}

export interface SessionRecord {
  token: string;
  playerId: string;
  roomCode: string;
  seat: number;
  createdAt: number;
  expiresAt: number;
}

export interface ArchiveRecord {
  roomCode: string;
  startedAt: number;
  endedAt: number;
  finalLevel: string;
  scoreTeam0: number;
  scoreTeam1: number;
  rounds: number;
}

const SCHEMA = `
CREATE TABLE IF NOT EXISTS rooms (
  code          TEXT PRIMARY KEY,
  password_hash TEXT NOT NULL,
  host_seat     INTEGER NOT NULL,
  phase         TEXT NOT NULL,
  snapshot      TEXT NOT NULL,
  created_at    INTEGER NOT NULL,
  updated_at    INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS sessions (
  token      TEXT PRIMARY KEY,
  player_id  TEXT NOT NULL,
  room_code  TEXT NOT NULL,
  seat       INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_sessions_room ON sessions(room_code);
CREATE INDEX IF NOT EXISTS idx_sessions_expires ON sessions(expires_at);

CREATE TABLE IF NOT EXISTS archives (
  room_code   TEXT PRIMARY KEY,
  started_at  INTEGER NOT NULL,
  ended_at    INTEGER NOT NULL,
  final_level TEXT NOT NULL,
  score_team0 INTEGER NOT NULL,
  score_team1 INTEGER NOT NULL,
  rounds      INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_archives_ended ON archives(ended_at);
`;

/**
 * 单文件 SQLite。WAL 模式，单进程访问，不做连接池。
 * 只存房间快照、会话、归档统计三类数据，不存任何真实身份信息。
 */
export class Db {
  private readonly db: Database.Database;

  private readonly logger?: Logger;

  constructor(path: string, logger?: Logger) {
    if (path !== ':memory:') {
      mkdirSync(dirname(path), { recursive: true });
    }
    this.logger = logger;
    this.db = new Database(path);
    this.db.pragma('journal_mode = WAL');
    this.db.pragma('synchronous = NORMAL');
    this.db.pragma('busy_timeout = 5000');
    this.db.exec(SCHEMA);
  }

  upsertRoom(record: RoomRecord): void {
    this.db
      .prepare(
        `INSERT INTO rooms (code, password_hash, host_seat, phase, snapshot, created_at, updated_at)
         VALUES (@code, @passwordHash, @hostSeat, @phase, @snapshot, @createdAt, @updatedAt)
         ON CONFLICT(code) DO UPDATE SET
           password_hash = excluded.password_hash,
           host_seat     = excluded.host_seat,
           phase         = excluded.phase,
           snapshot      = excluded.snapshot,
           updated_at    = excluded.updated_at`,
      )
      .run(record);
  }

  deleteRoom(code: string): void {
    this.db.prepare('DELETE FROM rooms WHERE code = ?').run(code);
  }

  listRooms(): RoomRecord[] {
    const rows = this.db
      .prepare(
        `SELECT code, password_hash AS passwordHash, host_seat AS hostSeat, phase,
                snapshot, created_at AS createdAt, updated_at AS updatedAt
         FROM rooms`,
      )
      .all() as RoomRecord[];
    return rows;
  }

  putSession(record: SessionRecord): void {
    this.db
      .prepare(
        `INSERT INTO sessions (token, player_id, room_code, seat, created_at, expires_at)
         VALUES (@token, @playerId, @roomCode, @seat, @createdAt, @expiresAt)
         ON CONFLICT(token) DO UPDATE SET
           player_id  = excluded.player_id,
           room_code  = excluded.room_code,
           seat       = excluded.seat,
           expires_at = excluded.expires_at`,
      )
      .run(record);
  }

  getSession(token: string): SessionRecord | undefined {
    const row = this.db
      .prepare(
        `SELECT token, player_id AS playerId, room_code AS roomCode, seat,
                created_at AS createdAt, expires_at AS expiresAt
         FROM sessions WHERE token = ?`,
      )
      .get(token) as SessionRecord | undefined;
    return row;
  }

  deleteSession(token: string): void {
    this.db.prepare('DELETE FROM sessions WHERE token = ?').run(token);
  }

  deleteRoomSessions(roomCode: string): void {
    this.db.prepare('DELETE FROM sessions WHERE room_code = ?').run(roomCode);
  }

  purgeExpiredSessions(now: number): number {
    const info = this.db.prepare('DELETE FROM sessions WHERE expires_at <= ?').run(now);
    return info.changes;
  }

  archiveRoom(record: ArchiveRecord): void {
    this.db
      .prepare(
        `INSERT INTO archives (room_code, started_at, ended_at, final_level, score_team0, score_team1, rounds)
         VALUES (@roomCode, @startedAt, @endedAt, @finalLevel, @scoreTeam0, @scoreTeam1, @rounds)
         ON CONFLICT(room_code) DO UPDATE SET
           ended_at    = excluded.ended_at,
           final_level = excluded.final_level,
           score_team0 = excluded.score_team0,
           score_team1 = excluded.score_team1,
           rounds      = excluded.rounds`,
      )
      .run(record);
  }

  listArchives(): ArchiveRecord[] {
    return this.db
      .prepare(
        `SELECT room_code AS roomCode, started_at AS startedAt, ended_at AS endedAt,
                final_level AS finalLevel, score_team0 AS scoreTeam0,
                score_team1 AS scoreTeam1, rounds
         FROM archives ORDER BY ended_at DESC`,
      )
      .all() as ArchiveRecord[];
  }

  purgeOldArchives(before: number): number {
    const info = this.db.prepare('DELETE FROM archives WHERE ended_at < ?').run(before);
    return info.changes;
  }

  /** 启动时调用：清理过期会话与超期归档 */
  maintenance(now: number, archiveRetentionDays: number): void {
    const sessions = this.purgeExpiredSessions(now);
    const archives = this.purgeOldArchives(now - archiveRetentionDays * 24 * 60 * 60 * 1000);
    if (sessions > 0 || archives > 0) {
      this.logger?.info('db maintenance', { sessions, archives });
    }
  }

  close(): void {
    this.db.close();
  }
}