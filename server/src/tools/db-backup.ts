/**
 * SQLite 在线备份 / 校验工具（scripts/backup.sh、restore.sh 在容器内调用它）。
 *
 *   node dist/tools/db-backup.js backup <源库> <目标文件>
 *   node dist/tools/db-backup.js verify <库文件>
 *
 * 备份用 better-sqlite3 的 backup()（SQLite Online Backup API）：
 * 服务端不用停机、WAL 里已提交的事务也会进快照，拿到的目标文件是一个独立可用的单文件库。
 * 输出一行 JSON，退出码 0/1。
 */
import Database from 'better-sqlite3';
import { mkdirSync, rmSync } from 'node:fs';
import { dirname } from 'node:path';

export interface VerifyResult {
  ok: boolean;
  integrity: string;
  rooms: number;
  sessions: number;
  archives: number;
  sizeBytes: number;
}

export async function backupDatabase(src: string, dest: string): Promise<{ ok: true; src: string; dest: string; verify: VerifyResult }> {
  mkdirSync(dirname(dest), { recursive: true });
  // 目标文件已存在会让 backup 覆盖前先删掉，避免残留旧快照
  rmSync(dest, { force: true });
  const db = new Database(src, { fileMustExist: true });
  try {
    db.pragma('busy_timeout = 5000');
    await db.backup(dest);
  } finally {
    db.close();
  }
  return { ok: true, src, dest, verify: verifyDatabase(dest) };
}

export function verifyDatabase(file: string): VerifyResult {
  const db = new Database(file, { readonly: true, fileMustExist: true });
  try {
    const row = db.pragma('integrity_check') as Array<{ integrity_check?: string }>;
    const integrity = String(row[0]?.integrity_check ?? 'unknown');
    const count = (table: string): number => {
      const r = db.prepare(`SELECT COUNT(*) AS n FROM ${table}`).get() as { n: number };
      return r.n;
    };
    const sizeBytes = (db.prepare('SELECT page_count * page_size AS size FROM pragma_page_count(), pragma_page_size()').get() as { size: number }).size;
    return {
      ok: integrity === 'ok',
      integrity,
      rooms: count('rooms'),
      sessions: count('sessions'),
      archives: count('archives'),
      sizeBytes,
    };
  } finally {
    db.close();
  }
}

async function main(): Promise<void> {
  const [command, a, b] = process.argv.slice(2);
  if (command === 'backup' && a && b) {
    const result = await backupDatabase(a, b);
    console.log(JSON.stringify(result));
    if (!result.verify.ok) process.exit(1);
    return;
  }
  if (command === 'verify' && a) {
    const result = verifyDatabase(a);
    console.log(JSON.stringify(result));
    if (!result.ok) process.exit(1);
    return;
  }
  console.error('用法: node dist/tools/db-backup.js backup <源库> <目标文件> | verify <库文件>');
  process.exit(2);
}

if (require.main === module) {
  main().catch((error: unknown) => {
    console.error('[db-backup] 失败：', error instanceof Error ? error.message : String(error));
    process.exit(1);
  });
}