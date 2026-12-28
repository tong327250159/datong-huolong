export const ERROR_CODES = [
  'ERR_BAD_REQUEST',
  'ERR_VERSION',
  'ERR_ROOM_NOT_FOUND',
  'ERR_ROOM_PASSWORD',
  'ERR_ROOM_FULL',
  'ERR_ROOM_STATE',
  'ERR_NOT_HOST',
  'ERR_NOT_YOUR_TURN',
  'ERR_ILLEGAL_PLAY',
  'ERR_CARD_NOT_OWNED',
  'ERR_UNSUPPORTED_RULE',
  'ERR_RATE_LIMIT',
  'ERR_SESSION',
  'ERR_INTERNAL',
] as const;

export type ErrorCode = (typeof ERROR_CODES)[number];

export class AppError extends Error {
  readonly code: ErrorCode;

  readonly details?: Record<string, unknown>;

  constructor(code: ErrorCode, message: string, details?: Record<string, unknown>) {
    super(message);
    this.name = 'AppError';
    this.code = code;
    this.details = details;
  }
}

export function isAppError(value: unknown): value is AppError {
  return value instanceof AppError;
}

/** 对外错误文案：不暴露内部细节，统一中文短句 */
export const ERROR_MESSAGES: Record<ErrorCode, string> = {
  ERR_BAD_REQUEST: '请求格式不正确',
  ERR_VERSION: '客户端版本不匹配',
  ERR_ROOM_NOT_FOUND: '房间不存在或已结束',
  ERR_ROOM_PASSWORD: '房间号或密码错误',
  ERR_ROOM_FULL: '房间已满',
  ERR_ROOM_STATE: '当前阶段不能执行该操作',
  ERR_NOT_HOST: '只有房主可以操作',
  ERR_NOT_YOUR_TURN: '还没轮到你',
  ERR_ILLEGAL_PLAY: '这手牌不合规',
  ERR_CARD_NOT_OWNED: '手牌校验失败',
  ERR_UNSUPPORTED_RULE: '该规则暂未开放',
  ERR_RATE_LIMIT: '操作太频繁，请稍后再试',
  ERR_SESSION: '登录状态已失效，请重新进房',
  ERR_INTERNAL: '服务异常，请稍后再试',
};