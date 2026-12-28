import { describe, expect, it } from 'vitest';
import { loadConfig } from '../src/config';
import { Db } from '../src/db/sqlite';
import { silentLogger } from '../src/log/logger';
import { RoomManager } from '../src/rooms/manager';

function pcmBase64(bytes = 640): string {
  return Buffer.alloc(bytes, 0x01).toString('base64');
}

describe('0.14.0 自由联机：10 张公共牌桌', () => {
  it('默认预置 10 张公共牌桌，列表带人数/状态，无需密码可加入', () => {
    const db = new Db(':memory:');
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db });
    manager.ensurePublicRooms(10);
    const list = manager.publicRoomSummaries();
    expect(list).toHaveLength(10);
    expect(list[0]!.name).toBe('自由牌桌 1');
    expect(list[0]!.joinable).toBe(true);
    expect(list[0]!.occupied).toBe(0);

    const joined = manager.joinPublicRoom(list[0]!.roomCode, '牌友甲');
    expect(joined.room.isPublic).toBe(true);
    expect(joined.player.seat).toBe(0);
    expect(manager.publicRoomSummaries()[0]!.occupied).toBe(1);

    // 私人房不能通过自由加入混进来
    const privateHost = manager.createRoom('房主', 'pass1234');
    expect(() => manager.joinPublicRoom(privateHost.room.code, '路人')).toThrowError(/room not found/);

    // 公共房不可解散
    expect(() => joined.room.dissolve(0)).toThrowError(/cannot be dissolved/);
    db.close();
  });

  it('公共房断线超过 45 秒自动让座，避免僵尸座位长期占桌', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_000;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    manager.ensurePublicRooms(10);
    const code = manager.publicRoomSummaries()[0]!.roomCode;
    const joined = manager.joinPublicRoom(code, '掉线甲');
    joined.room.bind(0, () => {});
    joined.room.markDisconnected(0);
    expect(manager.publicRoomSummaries()[0]!.occupied).toBe(1);

    now += 44_000;
    manager.tick();
    expect(manager.publicRoomSummaries()[0]!.occupied).toBe(1);

    now += 2_000;
    manager.tick();
    expect(manager.publicRoomSummaries()[0]!.occupied).toBe(0);
    expect(joined.room.phase).toBe('WAITING');
    expect(manager.joinPublicRoom(code, '新牌友').player.seat).toBe(0);
    db.close();
  });

  it('公共房坐满/对局中不可加入；全部离开后复位复用，且不会被 idle 回收', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_000;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    manager.ensurePublicRooms(10);
    const code = manager.publicRoomSummaries()[0]!.roomCode;
    const players = [0, 1, 2, 3].map((i) => manager.joinPublicRoom(code, `玩家${i}`));
    expect(players).toHaveLength(4);
    expect(manager.publicRoomSummaries()[0]!.joinable).toBe(false);
    expect(() => manager.joinPublicRoom(code, '第五人')).toThrowError(/room is full/);

    // 对局中不能加入
    const room = players[0]!.room;
    for (const p of players) room.setReady(p.player.seat, true);
    room.start(0);
    expect(manager.publicRoomSummaries()[0]!.inRound).toBe(true);
    expect(() => manager.joinPublicRoom(code, '迟到者')).toThrowError(/phase|round/i);

    // 玩家全部离开后清空为可加入状态
    for (const p of [...players]) {
      if (p.room.getPlayer(p.player.seat)) p.room.removePlayer(p.player.seat);
    }
    expect(room.playerCount).toBe(0);
    expect(room.phase).toBe('WAITING');
    expect(manager.publicRoomSummaries()[0]!.occupied).toBe(0);
    expect(manager.publicRoomSummaries()[0]!.joinable).toBe(true);
    expect(manager.joinPublicRoom(code, '新牌友').player.seat).toBe(0);

    // 即使很久没人，sweepIdleRooms 也不回收公共牌桌
    now += 1000 * 60 * 60 * 24;
    expect(manager.sweepIdleRooms()).toBe(0);
    expect(manager.publicRoomSummaries()).toHaveLength(10);
    db.close();
  });
});

describe('0.14.0 四人实时连麦：voice.live', () => {
  it('加入/退出广播 liveSeats；PCM 帧只转发给其他座位；断线自动退出连麦', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_100;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    const host = manager.createRoom('房主', 'pass1234');
    const guest = manager.joinRoom(host.room.code, 'pass1234', '牌友乙');
    const room = host.room;
    const hostFrames: Array<{ type: string; data: Record<string, unknown> }> = [];
    const guestFrames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => hostFrames.push({ type: env.type, data: env.data as Record<string, unknown> }));
    room.bind(1, (env) => guestFrames.push({ type: env.type, data: env.data as Record<string, unknown> }));

    room.joinLive(0);
    expect(room.liveVoiceSeats).toEqual([0]);
    expect(room.stateView(0).liveSeats).toEqual([0]);
    // 幂等：重复加入不报错
    room.joinLive(0);
    room.joinLive(1);
    expect(room.liveVoiceSeats).toEqual([0, 1]);

    hostFrames.length = 0;
    guestFrames.length = 0;
    const pcm = pcmBase64(640);
    room.liveFrame(0, pcm);
    // 不回声给发送者，只给同桌其他人
    expect(hostFrames.filter((f) => f.type === 'voice.live.frame')).toHaveLength(0);
    const relayed = guestFrames.filter((f) => f.type === 'voice.live.frame');
    expect(relayed).toHaveLength(1);
    expect(relayed[0]!.data.seat).toBe(0);
    expect(relayed[0]!.data.nick).toBe('房主');
    expect(relayed[0]!.data.pcm).toBe(pcm);

    // 未加入连麦的座位不能发帧
    room.bind(2, () => {});
    const third = manager.joinRoom(room.code, 'pass1234', '牌友丙');
    expect(() => room.liveFrame(third.player.seat, pcm)).toThrowError(/not in live voice/);

    // 断线自动退出连麦
    room.markDisconnected(1);
    expect(room.liveVoiceSeats).toEqual([0]);

    room.leaveLive(0);
    expect(room.liveVoiceSeats).toEqual([]);
    db.close();
  });

  it('实时连麦帧校验：非法 base64/长度/奇数字节/限速均拒绝', () => {
    const db = new Db(':memory:');
    let now = 1_700_000_000_200;
    const manager = new RoomManager({ config: loadConfig({} as NodeJS.ProcessEnv), logger: silentLogger(), db, now: () => now });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    room.joinLive(0);

    expect(() => room.liveFrame(0, 'bad***')).toThrowError(/invalid live voice/);
    expect(() => room.liveFrame(0, Buffer.alloc(64).toString('base64'))).toThrowError(/invalid live voice pcm/);
    expect(() => room.liveFrame(0, Buffer.alloc(641).toString('base64'))).toThrowError(/invalid live voice pcm/);
    expect(() => room.liveFrame(0, Buffer.alloc(1400).toString('base64'))).toThrowError(/invalid live voice/);

    const pcm = pcmBase64(640);
    // 1 秒内最多 32 帧（客户端 25 帧/秒，留突发余量）
    for (let i = 0; i < 32; i += 1) {
      now += 20;
      room.liveFrame(0, pcm);
    }
    expect(() => room.liveFrame(0, pcm)).toThrowError(/too fast/);
    now += 1200;
    expect(() => room.liveFrame(0, pcm)).not.toThrow();
    db.close();
  });

  it('默认帧率上限放宽到 45 帧/秒，容纳 25 帧/秒 PCM 流 + 对局/心跳帧', () => {
    const cfg = loadConfig({} as NodeJS.ProcessEnv);
    expect(cfg.limits.framesPerSecondPerSocket).toBe(45);
    expect(cfg.publicRooms).toBe(10);
  });
});