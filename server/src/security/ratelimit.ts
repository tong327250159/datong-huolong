import { Buffer } from 'node:buffer';

/** 固定窗口计数器：用于帧频率、建房次数等 */
export class FixedWindowLimiter {
  private readonly buckets = new Map<string, { start: number; count: number }>();

  constructor(
    private readonly limit: number,
    private readonly windowMs: number,
  ) {}

  /** 返回 true 表示放行，false 表示超限 */
  hit(key: string, now: number = Date.now()): boolean {
    const bucket = this.buckets.get(key);
    if (bucket === undefined || now - bucket.start >= this.windowMs) {
      this.buckets.set(key, { start: now, count: 1 });
      this.sweep(now);
      return true;
    }
    if (bucket.count >= this.limit) return false;
    bucket.count += 1;
    return true;
  }

  reset(key: string): void {
    this.buckets.delete(key);
  }

  private sweep(now: number): void {
    if (this.buckets.size < 2000) return;
    for (const [key, bucket] of this.buckets) {
      if (now - bucket.start >= this.windowMs) this.buckets.delete(key);
    }
  }
}

/** 连续失败锁定：用于房间密码爆破防护 */
export class LockoutTracker {
  private readonly failed = new Map<string, { count: number; lockedUntil: number }>();

  constructor(
    private readonly threshold: number,
    private readonly lockMs: number,
  ) {}

  remainingLockMs(key: string, now: number = Date.now()): number {
    const record = this.failed.get(key);
    if (record === undefined) return 0;
    if (record.lockedUntil <= now) return 0;
    return record.lockedUntil - now;
  }

  /** 记录一次失败，返回剩余锁定毫秒（0 表示尚未锁定） */
  fail(key: string, now: number = Date.now()): number {
    const record = this.failed.get(key) ?? { count: 0, lockedUntil: 0 };

    // 已在锁定期内：不重复累计，直接返回剩余时间
    if (record.lockedUntil > now) {
      return record.lockedUntil - now;
    }

    record.count += 1;
    if (record.count >= this.threshold) {
      record.lockedUntil = now + this.lockMs;
      record.count = 0;
    }
    this.failed.set(key, record);
    return record.lockedUntil > now ? record.lockedUntil - now : 0;
  }

  succeed(key: string): void {
    this.failed.delete(key);
  }

  reset(key: string): void {
    this.failed.delete(key);
  }
}

/** 单连接帧限速：滑动窗口，容忍短暂突发 */
export class FrameRateGuard {
  private windowStart = 0;

  private count = 0;

  constructor(private readonly perSecond: number) {}

  allow(now: number = Date.now()): boolean {
    if (now - this.windowStart >= 1000) {
      this.windowStart = now;
      this.count = 0;
    }
    this.count += 1;
    return this.count <= this.perSecond;
  }
}

/** 安全比较两个字符串（避免时序侧信道） */
export function safeEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a, 'utf8');
  const bufB = Buffer.from(b, 'utf8');
  if (bufA.length !== bufB.length) return false;
  return bufA.equals(bufB);
}