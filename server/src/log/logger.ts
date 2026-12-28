import type { LogLevel } from '../config';

export type { LogLevel };

const ORDER: Record<LogLevel, number> = {
  debug: 10,
  info: 20,
  warn: 30,
  error: 40,
};

/** 命中这些键名的字段一律打码：token / 密码 / 手牌 / 牌 id */
const SENSITIVE_KEY = /(token|passw|passwd|secret|hand|cards|cardIds|joker)/i;

export function redact(value: unknown, depth = 0): unknown {
  if (depth > 5) return '[deep]';
  if (value === null || value === undefined) return value;
  if (typeof value !== 'object') return value;
  if (Array.isArray(value)) {
    return value.slice(0, 20).map((item) => redact(item, depth + 1));
  }
  const source = value as Record<string, unknown>;
  const out: Record<string, unknown> = {};
  for (const key of Object.keys(source)) {
    if (SENSITIVE_KEY.test(key)) {
      out[key] = '***';
      continue;
    }
    out[key] = redact(source[key], depth + 1);
  }
  return out;
}

export interface Logger {
  readonly level: LogLevel;
  debug(msg: string, meta?: Record<string, unknown>): void;
  info(msg: string, meta?: Record<string, unknown>): void;
  warn(msg: string, meta?: Record<string, unknown>): void;
  error(msg: string, meta?: Record<string, unknown>): void;
}

export type LogSink = (line: string) => void;

export function createLogger(
  level: LogLevel,
  sink: LogSink = (line) => process.stdout.write(`${line}\n`),
): Logger {
  const emit = (lv: LogLevel, msg: string, meta?: Record<string, unknown>): void => {
    if (ORDER[lv] < ORDER[level]) return;
    const record: Record<string, unknown> = {
      ts: new Date().toISOString(),
      level: lv,
      msg,
    };
    if (meta) record.meta = redact(meta);
    sink(JSON.stringify(record));
  };

  return {
    level,
    debug: (msg, meta) => emit('debug', msg, meta),
    info: (msg, meta) => emit('info', msg, meta),
    warn: (msg, meta) => emit('warn', msg, meta),
    error: (msg, meta) => emit('error', msg, meta),
  };
}

export function silentLogger(): Logger {
  return createLogger('error', () => undefined);
}