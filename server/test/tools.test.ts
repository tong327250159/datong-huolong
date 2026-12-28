import { describe, expect, it } from 'vitest';
import { mkdtempSync, rmSync, statSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { loadConfig } from '../src/config';
import { Db } from '../src/db/sqlite';
import { silentLogger } from '../src/log/logger';
import { RoomManager } from '../src/rooms/manager';
import { backupDatabase, verifyDatabase } from '../src/tools/db-backup';

describe('SQLite 在线备份（db-backup 工具）', () => {
  it('服务端保持打开（WAL）时备份出的文件完整可读：房间/会话都在，integrity_check=ok', async () => {
    const dir = mkdtempSync(join(tmpdir(), 'huolong-backup-test-'));
    const srcPath = join(dir, 'huolong.db');
    const destPath = join(dir, 'snapshot.db');

    const db = new Db(srcPath, silentLogger());
    const manager = new RoomManager({
      config: loadConfig({} as NodeJS.ProcessEnv),
      logger: silentLogger(),
      db,
    });
    const host = manager.createRoom('房主', 'pass1234');
    manager.joinRoom(host.room.code, 'pass1234', '玩家1');
    manager.joinRoom(host.room.code, 'pass1234', '玩家2');
    const code = host.room.code;

    try {
      // 不关 db、不 checkpoint，直接在“运行中”的状态下做在线备份
      const result = await backupDatabase(srcPath, destPath);
      expect(result.ok).toBe(true);
      expect(result.verify.ok).toBe(true);
      expect(result.verify.integrity).toBe('ok');
      expect(result.verify.rooms).toBe(1);
      // 3 条会话（房主+2 个加入者）
      expect(result.verify.sessions).toBe(3);
      expect(result.verify.sizeBytes).toBeGreaterThan(0);
      expect(statSync(destPath).size).toBeGreaterThan(0);

      // 备份出来的库可以独立打开，房间码原样在
      const copy = new Db(destPath, silentLogger());
      try {
        const restored = new RoomManager({
          config: loadConfig({} as NodeJS.ProcessEnv),
          logger: silentLogger(),
          db: copy,
        });
        restored.restore();
        expect(restored.findRoom(code)).toBeDefined();
        expect(restored.findRoom(code)?.playerCount).toBe(3);
      } finally {
        copy.close();
      }

      // 再次覆盖同一个目标文件也没问题
      const again = await backupDatabase(srcPath, destPath);
      expect(again.verify.ok).toBe(true);
      expect(again.verify.rooms).toBe(1);
    } finally {
      db.close();
      rmSync(dir, { recursive: true, force: true });
    }
  });

  it('verify 能识别不存在的文件并抛错', () => {
    expect(() => verifyDatabase(join(tmpdir(), 'huolong-does-not-exist-xyz.db'))).toThrow();
  });
});