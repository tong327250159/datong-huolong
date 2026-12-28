import { describe, expect, it } from 'vitest';
import { loadConfig } from '../src/config';
import { Db } from '../src/db/sqlite';
import { silentLogger } from '../src/log/logger';
import { RoomManager } from '../src/rooms/manager';
import { hashPassword, isRoomCodeShaped, verifyPassword } from '../src/security/crypto';
import { FixedWindowLimiter, LockoutTracker } from '../src/security/ratelimit';

const config = loadConfig({} as NodeJS.ProcessEnv);

function makeDb(): Db {
  return new Db(':memory:');
}

function makeManager(db: Db, now: () => number = () => 1_700_000_000_000): RoomManager {
  return new RoomManager({ config, logger: silentLogger(), db, now });
}

function fillRoom(manager: RoomManager, password: string) {
  const host = manager.createRoom('房主', password);
  const guests = [1, 2, 3].map((i) => manager.joinRoom(host.room.code, password, `玩家${i}`));
  return { host, guests };
}

describe('房间生命周期', () => {
  it('建房后房主坐 0 号位，房间码为 6 位可用字符', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { room, player, token } = manager.createRoom('房主', 'pass1234');

    expect(room.playerCount).toBe(1);
    expect(player.seat).toBe(0);
    expect(room.hostSeat).toBe(0);
    expect(room.phase).toBe('WAITING');
    expect(isRoomCodeShaped(room.code)).toBe(true);
    expect(room.code).toHaveLength(6);
    expect(token).toHaveLength(64);
    db.close();
  });

  it('最多 4 人，第 5 人报房间已满', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host } = fillRoom(manager, 'pass1234');
    expect(host.room.playerCount).toBe(4);

    expect(() => manager.joinRoom(host.room.code, 'pass1234', '第五人')).toThrowError(
      /room is full|房间/,
    );
    db.close();
  });

  it('密码错误拒绝进房', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host } = fillRoom(manager, 'pass1234');

    expect(() => manager.joinRoom(host.room.code, 'wrongpass', '张三')).toThrowError(
      /bad password/,
    );
    db.close();
  });

  it('非房主不能开始，未准备不能开始，全员准备后才能开始', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host, guests } = fillRoom(manager, 'pass1234');
    const room = host.room;

    expect(() => room.start(guests[0]!.player.seat)).toThrowError(/not host/);

    room.setReady(0, true);
    room.setReady(1, true);
    room.setReady(2, true);
    expect(() => room.start(0)).toThrowError(/not ready/);

    room.setReady(3, true);
    room.start(0);
    // 第一局开局即进入亮主窗口
    expect(room.phase).toBe('DECLARE');
    expect(room.roundNo).toBe(1);
    room.dissolve(0);
    db.close();
  });

  it('房主踢人后座位释放', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;

    room.kick(0, 2);
    expect(room.playerCount).toBe(3);
    expect(room.getPlayer(2)).toBeUndefined();

    const joined = manager.joinRoom(room.code, 'pass1234', '补位');
    expect(joined.player.seat).toBe(2);
    db.close();
  });

  it('解散后房间状态为 DISSOLVED 且不再接受加入', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;

    room.dissolve(0);
    expect(room.phase).toBe('DISSOLVED');
    expect(() => manager.requireRoom(room.code)).toThrowError(/room not found/);
    db.close();
  });

  it('状态视图不包含 token 与密码哈希', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host } = fillRoom(manager, 'pass1234');
    const raw = JSON.stringify(host.room.stateView(0));

    expect(raw).not.toContain(host.token);
    expect(raw).not.toContain('scrypt$');
    expect(raw).not.toContain('pass1234');
    expect(raw).toContain('roomCode');
    db.close();
  });
});

describe('重连与服务重启恢复', () => {
  it('token 可以恢复原座位', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host, guests } = fillRoom(manager, 'pass1234');

    const resumed = manager.resume(guests[1]!.token);
    expect(resumed?.room.code).toBe(host.room.code);
    expect(resumed?.player.seat).toBe(2);
    db.close();
  });

  it('伪造 token 无法恢复', () => {
    const db = makeDb();
    const manager = makeManager(db);
    fillRoom(manager, 'pass1234');
    expect(manager.resume('deadbeef')).toBeUndefined();
    db.close();
  });

  it('进程重启后房间与座位仍在', () => {
    const db = makeDb();
    const first = makeManager(db);
    const { host, guests } = fillRoom(first, 'pass1234');
    const code = host.room.code;

    const second = makeManager(db);
    const restored = second.restore();
    expect(restored).toBe(1);

    const room = second.findRoom(code);
    expect(room).toBeDefined();
    expect(room?.playerCount).toBe(4);
    expect(room?.phase).toBe('WAITING');
    expect(room?.getPlayer(2)?.nickname).toBe('玩家2');
    // 重启后所有人都是离线，等客户端带 token 回连
    expect(room?.listPlayers().every((p) => !p.connected)).toBe(true);
    expect(second.resume(guests[0]!.token)?.player.seat).toBe(1);
    db.close();
  });
});

describe('安全基础件', () => {
  it('密码哈希不可逆且可校验', () => {
    const stored = hashPassword('pass1234');
    expect(stored.startsWith('scrypt$')).toBe(true);
    expect(stored).not.toContain('pass1234');
    expect(verifyPassword('pass1234', stored)).toBe(true);
    expect(verifyPassword('pass1243', stored)).toBe(false);
    expect(verifyPassword('pass1234', 'garbage')).toBe(false);
  });

  it('同密码两次哈希结果不同（有盐）', () => {
    expect(hashPassword('same')).not.toBe(hashPassword('same'));
  });

  it('固定窗口限流在阈值处生效', () => {
    const limiter = new FixedWindowLimiter(3, 1000);
    expect(limiter.hit('k', 0)).toBe(true);
    expect(limiter.hit('k', 10)).toBe(true);
    expect(limiter.hit('k', 20)).toBe(true);
    expect(limiter.hit('k', 30)).toBe(false);
    expect(limiter.hit('k', 1001)).toBe(true);
  });

  it('密码错误累计到阈值后锁定', () => {
    const lock = new LockoutTracker(3, 60_000);
    expect(lock.fail('ip|code', 0)).toBe(0);
    expect(lock.fail('ip|code', 1)).toBe(0);
    const lockedMs = lock.fail('ip|code', 2);
    expect(lockedMs).toBeGreaterThan(0);
    expect(lock.remainingLockMs('ip|code', 3)).toBeGreaterThan(0);
    expect(lock.remainingLockMs('ip|code', 60_005)).toBe(0);
  });
});

interface TimerRec {
  at: number;
  fn: () => void;
  cancelled: boolean;
}

/** 可推进的假时钟：给带定时器的 Room 用 */
function makeFakeClock(start = 1_700_000_000_000) {
  let now = start;
  const timers: TimerRec[] = [];
  const schedule = (fn: () => void, ms: number): (() => void) => {
    const rec: TimerRec = { at: now + ms, fn, cancelled: false };
    timers.push(rec);
    return () => {
      rec.cancelled = true;
    };
  };
  const advance = (ms: number): void => {
    const target = now + ms;
    for (let guard = 0; guard < 50_000; guard += 1) {
      let due: TimerRec | undefined;
      for (const t of timers) {
        if (t.cancelled || t.at > target) continue;
        if (!due || t.at < due.at) due = t;
      }
      if (!due) break;
      now = due.at;
      due.cancelled = true;
      due.fn();
    }
    now = target;
  };
  return { now: () => now, schedule, advance };
}

describe('内置机器人补位（单人测试）', () => {
  it('房主一键补满空位：机器人自动准备、标记 isBot 且按托管自动出牌', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;

    const added = room.fillBots(host.player.seat);
    expect(added).toHaveLength(3);
    expect(added.map((p) => p.seat)).toEqual([1, 2, 3]);
    expect(added.map((p) => p.nickname)).toEqual(['机器人1', '机器人2', '机器人3']);
    expect(room.playerCount).toBe(4);
    for (const bot of added) {
      expect(bot.isBot).toBe(true);
      expect(bot.ready).toBe(true);
      expect(bot.connected).toBe(true);
      expect(room.isAutoPlay(bot.seat)).toBe(true);
    }

    const view = room.stateView(0);
    expect(view.seats[0]?.isBot).toBeFalsy();
    expect(view.seats[1]?.isBot).toBe(true);
    expect(view.seats[1]?.autoPlay).toBe(true);
    expect(view.game.autoPlay).toEqual([false, true, true, true]);

    // 房主自己点准备后即可开局，机器人不需要任何人代点准备
    room.setReady(0, true);
    const afterReady = room.stateView(0);
    expect(afterReady.seats.filter((s) => s.occupied).every((s) => s.ready)).toBe(true);
    db.close();
  });

  it('非房主不能补位；已满时报错；机器人可被房主移出换真人', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const host = manager.createRoom('房主', 'pass1234');
    const guest = manager.joinRoom(host.room.code, 'pass1234', '玩家1');
    const room = host.room;

    expect(() => room.fillBots(guest.player.seat)).toThrowError(/not host/);
    const added = room.fillBots(0, 1);
    expect(added).toHaveLength(1);
    expect(room.playerCount).toBe(3);
    room.fillBots(0);
    expect(room.playerCount).toBe(4);
    expect(() => room.fillBots(0)).toThrowError(/room is full/);

    const botSeat = room.listPlayers().find((p) => p.isBot)!.seat;
    room.kick(0, botSeat);
    expect(room.getPlayer(botSeat)).toBeUndefined();
    const late = manager.joinRoom(room.code, 'pass1234', '补位真人');
    expect(late.player.seat).toBe(botSeat);
    db.close();
  });

  it('真人房主托管后带机器人整局跑完：不自动续局，停在结算页等房主点准备，4 家齐了立刻开下一局', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));

    room.fillBots(0);
    room.setReady(0, true);
    room.start(0);
    expect(room.phase).toBe('DECLARE');

    // 真人座位也转托管 → 四家全自动：机器人自动亮主/埋底/跳过扣王/出牌
    room.setAutoPlay(0, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    const settled = frames.find((f) => f.type === 'game.settled');
    expect(settled).toBeDefined();
    const data = settled!.data;
    expect(
      (data.xianTrick as number) + (data.dealerTrick as number) + (data.bottomPoints as number),
    ).toBe(300);
    expect(room.roundNo).toBe(1);

    // 结算页：机器人自动算已准备，真人必须自己点准备；到点也不会自己开下一局
    clock.advance(10_000);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);
    const view = room.stateView(0);
    expect(view.seats[0]?.ready).toBe(false);
    for (const bot of view.seats.slice(1)) expect(bot.ready).toBe(true);

    // 房主点准备 → 4 家都准备好 → 立即开第 2 局（主花色沿用，直接进埋底）
    room.setReady(0, true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    expect(room.stateView(0).seats.filter((s) => s.occupied).every((s) => s.ready)).toBe(false);
    clock.advance(1_000);
    expect(room.phase).toBe('KOUWANG');
    db.close();
  });

  it('4 家全是真人时：结算页必须 4 家全部准备才开下一局，少一家都不开', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host, guests } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);

    // 结算后准备状态清零
    for (let seat = 0; seat < 4; seat += 1) {
      expect(room.stateView(0).seats[seat]?.ready).toBe(false);
    }

    room.setReady(0, true);
    room.setReady(1, true);
    room.setReady(2, true);
    // 5 秒（小于 20 秒兜底宽限）仍停在结算页等第 4 家
    clock.advance(5_000);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);
    expect(room.stateView(0).seats.filter((s) => s.ready)).toHaveLength(3);
    expect(room.stateView(0).readyDeadline).not.toBeNull();

    room.setReady(3, true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    expect(room.stateView(0).readyDeadline).toBeNull();
    db.close();
  });

  it('0.16.0 结标页 20 秒兜底：无人点准备/一家一直不准备，到点自动准备并开下一局', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');
    const deadline = room.stateView(0).readyDeadline;
    expect(deadline).not.toBeNull();

    // 20 秒内：只点了 1 家准备，其余不动
    room.setReady(0, true);
    clock.advance(10_000);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);

    // 到 20 秒兜底：剩下 3 家自动准备 → 立即开第 2 局
    clock.advance(10_500);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    expect(room.stateView(0).readyDeadline).toBeNull();
    db.close();
  });

  it('结算页无人点准备：停在 SETTLING 等，闲置超时收回 WAITING 后等待房间仍能回收', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    room.fillBots(0);
    room.setReady(0, true);
    room.start(0);
    // 对局中真人离开 → 转托管；整局打完停在结算页（真人没机会点准备）
    room.leaveDuringRound(0);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (room.phase === 'SETTLING') break;
    }
    expect(room.phase).toBe('SETTLING');
    clock.advance(10_000);
    room.tick();
    expect(room.phase).toBe('SETTLING');

    // 结算页闲置超过 5 分钟 → 收回 WAITING，避免房间被永久占住
    clock.advance(300_000);
    room.tick();
    expect(room.phase).toBe('WAITING');

    // 房主断开超过回收阈值后 sweepIdleRooms 能回收（机器人不算在线真人）
    room.markDisconnected(0);
    clock.advance(config.room.idleTimeoutMs + 1);
    expect(manager.sweepIdleRooms()).toBe(1);
    db.close();
  });

  it('结算后真人离线仍停在结算页；重连不会自动开局，点准备才开下一局', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    room.fillBots(0);
    room.setReady(0, true);
    room.start(0);
    room.setAutoPlay(0, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(frames.some((f) => f.type === 'game.settled')).toBe(true);
    expect(room.roundNo).toBe(1);

    // 刚结算真人断线（息屏/切后台）：停在结算页，不自动开局也不打回 WAITING
    room.markDisconnected(0);
    clock.advance(6_000);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);
    clock.advance(10_000);
    expect(room.phase).toBe('SETTLING');

    // 真人重连：仍停在结算页等待点准备
    room.markConnected(0);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);
    // 重连后点准备 → 立即续开第 2 局（沿用主花色直接进埋底）
    room.setReady(0, true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    db.close();
  });

  it('room.nextRound 等价于点准备；结算页闲置回 WAITING 后点准备仍可兜底续开', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const host = manager.createRoom('房主', 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    room.fillBots(0);
    room.setReady(0, true);
    room.start(0);
    room.setAutoPlay(0, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.roundNo).toBe(1);

    // 旧客户端“下一局”入口：等价于本家点准备，机器人已 ready → 立刻开第 2 局
    room.nextRound(0);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');

    // 跑完第 2 局，一直不点准备 → 0.16.0 不再干等 5 分钟：20 秒兜底自动准备后直接开第 3 局
    frames.length = 0;
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('SETTLING');
    clock.advance(5_000);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('SETTLING');
    clock.advance(15_000);
    expect(room.roundNo).toBe(3);
    expect(room.phase).toBe('BURY');
    db.close();
  });

  it('0.16.0 结算页断线重连：补发 game.settled，重连后能看到结算并点准备', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');
    expect(room.currentRound).toBeDefined();

    // 1 号位在结算页断线 2 秒后重连（小于 20 秒兜底）
    room.markDisconnected(1);
    clock.advance(2_000);
    const back: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(1, (env) => back.push({ type: env.type, data: env.data }));
    room.markConnected(1);
    expect(back[0]?.type).toBe('room.state');
    expect(back[0]?.data.phase).toBe('SETTLING');
    const replay = back.find((f) => f.type === 'game.settled');
    expect(replay).toBeDefined();
    expect(replay!.data.roundNo).toBe(1);
    expect(room.phase).toBe('SETTLING');

    // 重连的人能看到结算并点准备；四家准备齐 → 开第 2 局
    room.setReady(0, true);
    room.setReady(1, true);
    room.setReady(2, true);
    room.setReady(3, true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    db.close();
  });

  it('0.16.0 结算页有人离开：立即算已准备，其余三家准备齐即开下一局（席位由 AI 代打）', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');

    room.leaveDuringRound(2);
    const view = room.stateView(0);
    expect(view.seats[2]?.ready).toBe(true);
    expect(view.seats[2]?.autoPlay).toBe(true);
    expect(view.seats[2]?.connected).toBe(false);

    room.setReady(0, true);
    room.setReady(1, true);
    expect(room.phase).toBe('SETTLING');
    room.setReady(3, true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    expect(room.isAutoPlay(2)).toBe(true);
    db.close();
  });

  it('0.16.0 结算页全员离线：超时自动准备但停表等人，重连即续开且补发结算帧', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');

    for (let seat = 0; seat < 4; seat += 1) room.markDisconnected(seat);
    clock.advance(20_500);
    // 无人准备已到点，但没有任何真人在线：不空转，停在结算页
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);
    expect(room.stateView(0).seats.filter((s) => s.occupied).every((s) => s.ready)).toBe(true);

    // 座位 0 重连：先补发 room.state + game.settled，全部已准备 → 立刻续开第 2 局
    const back: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => back.push({ type: env.type, data: env.data }));
    room.markConnected(0);
    expect(back[0]?.type).toBe('room.state');
    expect(back.some((f) => f.type === 'game.settled')).toBe(true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    // 自动准备的离线兜底不算本人主动托管：回来即归还控制权
    expect(room.stateView(0).seats[0]?.autoPlay).toBe(false);
    expect(room.isAutoPlay(2)).toBe(true);
    db.close();
  });

  it('0.16.0 房主自动续局开关：开启后结算 12 秒自动开下一局，点准备可提前，关闭倒计时；非房主无权', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');
    expect(room.stateView(0).autoNext).toBe(false);
    expect(room.stateView(0).autoNextDeadline).toBeNull();
    expect(() => room.setAutoNext(1, true)).toThrowError(/not host/);

    room.setAutoNext(0, true);
    expect(room.stateView(0).autoNext).toBe(true);
    expect(room.stateView(0).autoNextDeadline).not.toBeNull();
    clock.advance(8_000);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(1);
    clock.advance(4_500);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    expect(room.stateView(0).autoNextDeadline).toBeNull();

    // 第 2 局跑完进结算；开启状态下倒计时中途关闭 → 12 秒到点不再自动开（20 秒兜底前保持 SETTLING）
    frames.length = 0;
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(2);
    expect(room.stateView(0).autoNextDeadline).not.toBeNull();
    room.setAutoNext(0, false);
    expect(room.stateView(0).autoNextDeadline).toBeNull();
    clock.advance(11_500);
    expect(room.phase).toBe('SETTLING');
    expect(room.roundNo).toBe(2);
    db.close();
  });

  it('0.16.0 自动续局开启时点准备可提前开下一局（不用等满 12 秒）', () => {
    const db = makeDb();
    const clock = makeFakeClock();
    const manager = new RoomManager({
      config,
      logger: silentLogger(),
      db,
      now: clock.now,
      schedule: clock.schedule,
    });
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;
    const frames: Array<{ type: string; data: Record<string, unknown> }> = [];
    room.bind(0, (env) => frames.push({ type: env.type, data: env.data }));
    room.setAutoNext(0, true);
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    // 开局清托管后重新托管，加快跑完第一局
    for (let seat = 0; seat < 4; seat += 1) room.setAutoPlay(seat, true);
    for (let i = 0; i < 600; i += 1) {
      clock.advance(1_000);
      if (frames.some((f) => f.type === 'game.settled')) break;
    }
    expect(room.phase).toBe('SETTLING');
    clock.advance(2_000);
    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    expect(room.roundNo).toBe(2);
    expect(room.phase).toBe('BURY');
    expect(room.stateView(0).autoNextDeadline).toBeNull();
    db.close();
  });

  it('0.20.0 房主可选原规则/速升规则，非房主与开局后不可改，并随房间快照持久化', () => {
    const db = makeDb();
    const manager = makeManager(db);
    const { host } = fillRoom(manager, 'pass1234');
    const room = host.room;

    expect(room.ruleMode).toBe('fast');
    expect(room.stateView(0).ruleMode).toBe('fast');
    expect(() => room.setRuleMode(1, 'standard')).toThrowError(/not host/);

    room.setRuleMode(0, 'standard');
    expect(room.ruleMode).toBe('standard');
    expect(room.stateView(1).ruleMode).toBe('standard');

    // 持久化：从 SQLite 快照恢复后仍是房主选的标准规则
    const second = new RoomManager({ config, logger: silentLogger(), db });
    expect(second.restore()).toBe(1);
    expect(second.findRoom(room.code)!.ruleMode).toBe('standard');

    for (let seat = 0; seat < 4; seat += 1) room.setReady(seat, true);
    room.start(0);
    expect(room.phase).toBe('DECLARE');
    expect(() => room.setRuleMode(0, 'fast')).toThrowError(/phase is DECLARE/);
    room.dissolve(0);
    db.close();
  });

  it('重启恢复后机器人仍在线且已准备，真人离线等待重连', () => {
    const db = makeDb();
    const first = makeManager(db);
    const host = first.createRoom('房主', 'pass1234');
    host.room.fillBots(0);
    const code = host.room.code;

    const second = makeManager(db);
    expect(second.restore()).toBe(1);
    const restored = second.findRoom(code)!;
    const seats = restored.listPlayers();
    expect(seats[0]?.connected).toBe(false);
    expect(seats[0]?.isBot).toBeFalsy();
    expect(seats[0]?.ready).toBe(false);
    for (const bot of seats.slice(1)) {
      expect(bot.isBot).toBe(true);
      expect(bot.connected).toBe(true);
      expect(bot.ready).toBe(true);
    }
    expect(restored.hasBots()).toBe(true);
    expect(restored.hasHumanPlayers()).toBe(true);
    db.close();
  });
});