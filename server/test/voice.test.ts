import { describe, expect, it } from 'vitest';
import { loadConfig } from '../src/config';
import { Db } from '../src/db/sqlite';
import { silentLogger } from '../src/log/logger';
import { RoomManager } from '../src/rooms/manager';

function amrBase64(payloadBytes = 60): string {
  const buf = Buffer.concat([Buffer.from('#!AMR\n', 'ascii'), Buffer.alloc(payloadBytes, 0x3c)]);
  return buf.toString('base64');
}

describe('局内语音 game.voice (0.23.0)', () => {
  it('默认帧上限提升到 64KB，足够容纳 10 秒 AMR 语音 base64', () => {
    const cfg = loadConfig({} as NodeJS.ProcessEnv);
    expect(cfg.maxFrameBytes).toBe(65536);
  });

  it('合法 AMR 语音广播给同桌，带 seat/nick/mime/durationMs', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_000;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    const host = manager.createRoom('房主', 'pass1234');
    manager.joinRoom(host.room.code, 'pass1234', '玩家1');
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    const guestFrames: Array<{ type: string; data: Record<string, unknown> }> = [];
    host.room.bind(0, (env) => frames.push({ type: env.type, data: env.data as Record<string, unknown> }));
    host.room.bind(1, (env) => guestFrames.push({ type: env.type, data: env.data as Record<string, unknown> }));

    const payload = amrBase64();
    host.room.voice(0, 'audio/amr', payload, 3200);

    expect(frames).toHaveLength(1);
    expect(guestFrames).toHaveLength(1);
    for (const f of [frames[0]!, guestFrames[0]!]) {
      expect(f.type).toBe('game.voice');
      expect(f.data.seat).toBe(0);
      expect(f.data.nick).toBe('房主');
      expect(f.data.mime).toBe('audio/amr');
      expect(f.data.durationMs).toBe(3200);
      expect(f.data.data).toBe(payload);
    }

    // 另一座位也能发，且带自己的昵称
    now += 1000;
    frames.length = 0;
    guestFrames.length = 0;
    host.room.voice(1, 'audio/amr', payload, 800);
    expect(guestFrames[0]!.data.nick).toBe('玩家1');
    expect(guestFrames[0]!.data.durationMs).toBe(800);
    db.close();
  });

  it('拒绝非 AMR / 时长越界 / 假数据 / 超长数据', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_000;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    const good = amrBase64();

    expect(() => room.voice(0, 'audio/mp4', good, 1500)).toThrowError(/voice format/);
    expect(() => room.voice(0, 'audio/amr', good, 100)).toThrowError(/voice duration/);
    expect(() => room.voice(0, 'audio/amr', good, 12_000)).toThrowError(/voice duration/);
    expect(() => room.voice(0, 'audio/amr', good, Number.NaN)).toThrowError(/voice duration/);
    expect(() => room.voice(0, 'audio/amr', 'not-base64***', 1500)).toThrowError(/voice data/);
    expect(() => room.voice(0, 'audio/amr', Buffer.alloc(60).toString('base64'), 1500)).toThrowError(/voice payload/);
    expect(() => room.voice(0, 'audio/amr', Buffer.concat([Buffer.from('#!AMR\n', 'ascii'), Buffer.alloc(40_000)]).toString('base64'), 1500)).toThrowError(/voice data/);
    // 校验失败不计入限速窗口：紧接着发合法语音仍然成功
    room.voice(0, 'audio/amr', good, 1500);
    db.close();
  });

  it('限速：900ms 内连发被拒，30 秒内最多 6 条', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_000;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    const good = amrBase64();

    room.voice(0, 'audio/amr', good, 1000);
    expect(() => room.voice(0, 'audio/amr', good, 1000)).toThrowError(/voice too frequent/);
    now += 900;
    room.voice(0, 'audio/amr', good, 1000);
    now += 900;
    room.voice(0, 'audio/amr', good, 1000);
    now += 900;
    room.voice(0, 'audio/amr', good, 1000);
    now += 900;
    room.voice(0, 'audio/amr', good, 1000);
    now += 900;
    room.voice(0, 'audio/amr', good, 1000);
    // 6 条已满，30 秒窗口内第 7 条被拒（即使间隔足够）
    now += 900;
    expect(() => room.voice(0, 'audio/amr', good, 1000)).toThrowError(/voice too frequent/);
    // 窗口滑出后可再发
    now += 30_000;
    room.voice(0, 'audio/amr', good, 1000);
    db.close();
  });
});