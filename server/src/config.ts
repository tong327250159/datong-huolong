export type LogLevel = 'debug' | 'info' | 'warn' | 'error';

export interface LimitsConfig {
  /** 单 IP 最大并发连接数 */
  maxConnectionsPerIp: number;
  /** 单连接每秒最大帧数 */
  framesPerSecondPerSocket: number;
  /** 单 IP 每分钟最大建房次数 */
  createRoomPerMinutePerIp: number;
  /** 单 IP 每分钟最大进房尝试次数 */
  joinAttemptsPerMinute: number;
  /** 连续密码错误多少次后锁定 */
  passwordFailThreshold: number;
  /** 锁定时长 */
  passwordFailLockMs: number;
}

export interface RoomConfig {
  codeLength: number;
  maxPlayers: number;
  archiveRetentionDays: number;
  /** WAITING 房间多久无人动就回收 */
  idleTimeoutMs: number;
}

export interface TlsConfig {
  /** PEM 证书路径（自签或正式证书均可） */
  certFile: string;
  /** PEM 私钥路径（PKCS#8 / PKCS#1 / EC 均可） */
  keyFile: string;
}

export interface AppConfig {
  host: string;
  port: number;
  /** 设置了 TLS_CERT_FILE + TLS_KEY_FILE 时同端口走 https/wss；否则明文 http/ws（仅内网调试用） */
  tls: TlsConfig | null;
  dbPath: string;
  logLevel: LogLevel;
  allowDevCommands: boolean;
  tokenTtlHours: number;
  limits: LimitsConfig;
  room: RoomConfig;
  maxFrameBytes: number;
  /** 0.14.0 自由联机：预置公共牌桌数量（默认 10） */
  publicRooms: number;
}

function readInt(raw: string | undefined, fallback: number): number {
  if (raw === undefined || raw.trim() === '') return fallback;
  const parsed = Number.parseInt(raw, 10);
  return Number.isFinite(parsed) ? parsed : fallback;
}

function readBool(raw: string | undefined, fallback: boolean): boolean {
  if (raw === undefined || raw.trim() === '') return fallback;
  const v = raw.trim().toLowerCase();
  return v === '1' || v === 'true' || v === 'yes' || v === 'on';
}

function readLogLevel(raw: string | undefined): LogLevel {
  const v = (raw ?? 'info').trim().toLowerCase();
  if (v === 'debug' || v === 'info' || v === 'warn' || v === 'error') return v;
  return 'info';
}

function readTls(env: NodeJS.ProcessEnv): TlsConfig | null {
  const certFile = env.TLS_CERT_FILE?.trim() ?? '';
  const keyFile = env.TLS_KEY_FILE?.trim() ?? '';
  if (certFile === '' && keyFile === '') return null;
  if (certFile === '' || keyFile === '') {
    throw new Error('TLS 配置不完整：TLS_CERT_FILE 与 TLS_KEY_FILE 必须同时设置（或都不设走明文）');
  }
  return { certFile, keyFile };
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): AppConfig {
  return {
    host: env.HOST?.trim() || '0.0.0.0',
    port: readInt(env.PORT, 8080),
    tls: readTls(env),
    dbPath: env.DB_PATH?.trim() || './data/huolong.db',
    logLevel: readLogLevel(env.LOG_LEVEL),
    allowDevCommands: readBool(env.ALLOW_DEV_COMMANDS, false),
    tokenTtlHours: readInt(env.TOKEN_TTL_HOURS, 72),
    // 0.23.0 起默认 64KB：局内语音单帧 base64（最长 10 秒 AMR-NB 约 20KB）需要更大的 WS 帧上限
    maxFrameBytes: readInt(env.MAX_FRAME_BYTES, 65536),
    publicRooms: readInt(env.PUBLIC_ROOMS, 10),
    limits: {
      maxConnectionsPerIp: readInt(env.MAX_CONN_PER_IP, 8),
      // 0.14.0 实时连麦每 40ms 一帧（约 25 帧/秒），叠加对局/心跳帧，默认放宽到 45
      framesPerSecondPerSocket: readInt(env.FRAMES_PER_SEC, 45),
      createRoomPerMinutePerIp: readInt(env.CREATE_ROOM_PER_MIN, 5),
      joinAttemptsPerMinute: readInt(env.JOIN_ATTEMPT_PER_MIN, 10),
      passwordFailThreshold: readInt(env.PASSWORD_FAIL_THRESHOLD, 5),
      passwordFailLockMs: readInt(env.PASSWORD_FAIL_LOCK_MS, 10 * 60 * 1000),
    },
    room: {
      codeLength: readInt(env.ROOM_CODE_LENGTH, 6),
      maxPlayers: readInt(env.MAX_PLAYERS, 4),
      archiveRetentionDays: readInt(env.ARCHIVE_RETENTION_DAYS, 30),
      idleTimeoutMs: readInt(env.ROOM_IDLE_TIMEOUT_MS, 2 * 60 * 60 * 1000),
    },
  };
}