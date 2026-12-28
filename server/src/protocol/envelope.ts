import { AppError } from './errors';

export const PROTOCOL_VERSION = 1;

export interface Envelope<T = Record<string, unknown>> {
  v: number;
  type: string;
  seq: number;
  ts: number;
  roomCode?: string;
  data: T;
}

export type IncomingData = Record<string, unknown>;

const MAX_TYPE_LENGTH = 64;

/**
 * 解析并校验客户端帧。任何不合法都抛 AppError，由上层统一回帧并计数。
 * 注意：这里只做结构校验，业务字段由各 handler 用 requireString 等再校验。
 */
export function parseEnvelope(raw: string, maxFrameBytes: number): Envelope<IncomingData> {
  if (Buffer.byteLength(raw, 'utf8') > maxFrameBytes) {
    throw new AppError('ERR_BAD_REQUEST', 'frame too large');
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    throw new AppError('ERR_BAD_REQUEST', 'invalid json');
  }

  if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
    throw new AppError('ERR_BAD_REQUEST', 'frame must be an object');
  }

  const obj = parsed as Record<string, unknown>;

  if (obj.v !== PROTOCOL_VERSION) {
    throw new AppError('ERR_VERSION', `unsupported protocol version: ${String(obj.v)}`);
  }

  const type = obj.type;
  if (typeof type !== 'string' || type.length === 0 || type.length > MAX_TYPE_LENGTH) {
    throw new AppError('ERR_BAD_REQUEST', 'invalid type');
  }

  const seq = obj.seq;
  if (typeof seq !== 'number' || !Number.isInteger(seq) || seq < 0) {
    throw new AppError('ERR_BAD_REQUEST', 'invalid seq');
  }

  const data = obj.data;
  if (typeof data !== 'object' || data === null || Array.isArray(data)) {
    throw new AppError('ERR_BAD_REQUEST', 'invalid data');
  }

  const roomCode = typeof obj.roomCode === 'string' ? obj.roomCode : undefined;

  return {
    v: PROTOCOL_VERSION,
    type,
    seq,
    ts: Date.now(),
    roomCode,
    data: data as IncomingData,
  };
}

export function requireString(
  data: IncomingData,
  key: string,
  opts: { min?: number; max?: number } = {},
): string {
  const raw = data[key];
  if (typeof raw !== 'string') {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} must be string`);
  }
  const value = raw.trim();
  const min = opts.min ?? 1;
  const max = opts.max ?? 64;
  if (value.length < min || value.length > max) {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} length out of range`);
  }
  return value;
}

export function optionalString(data: IncomingData, key: string, max = 256): string | undefined {
  const raw = data[key];
  if (raw === undefined || raw === null) return undefined;
  if (typeof raw !== 'string') {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} must be string`);
  }
  return raw.trim().slice(0, max);
}

export function requireBoolean(data: IncomingData, key: string): boolean {
  const raw = data[key];
  if (typeof raw !== 'boolean') {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} must be boolean`);
  }
  return raw;
}

export function requireSeat(data: IncomingData, key: string): 0 | 1 | 2 | 3 {
  const raw = data[key];
  if (raw !== 0 && raw !== 1 && raw !== 2 && raw !== 3) {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} must be a seat 0-3`);
  }
  return raw;
}

/**
 * 取字符串数组（出牌、埋底、摘星的 cardId 列表）。
 * 长度上限默认 6：三副牌里对子/三张，加上埋底 6 张，够用。
 */
export function requireStringArray(
  data: IncomingData,
  key: string,
  opts: { min?: number; max?: number; itemMax?: number } = {},
): string[] {
  const raw = data[key];
  if (!Array.isArray(raw)) {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} must be string[]`);
  }
  const min = opts.min ?? 0;
  const max = opts.max ?? 6;
  const itemMax = opts.itemMax ?? 32;
  if (raw.length < min || raw.length > max) {
    throw new AppError('ERR_BAD_REQUEST', `field ${key} size out of range`);
  }
  const out: string[] = [];
  for (const item of raw) {
    if (typeof item !== 'string' || item.length === 0 || item.length > itemMax) {
      throw new AppError('ERR_BAD_REQUEST', `field ${key} contains invalid item`);
    }
    out.push(item);
  }
  return out;
}

/** 昵称：去掉控制字符，禁止纯空白，限制长度 */
export function sanitizeNickname(raw: string): string {
  const cleaned = raw.replace(/[\u0000-\u001f\u007f]/g, '').trim();
  if (cleaned.length < 1) {
    throw new AppError('ERR_BAD_REQUEST', 'nickname is empty');
  }
  if (cleaned.length > 12) {
    throw new AppError('ERR_BAD_REQUEST', 'nickname too long');
  }
  return cleaned;
}