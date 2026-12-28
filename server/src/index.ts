import dotenv from 'dotenv';
import { loadConfig } from './config';
import { Db } from './db/sqlite';
import { createLogger } from './log/logger';
import { createRuntime, startServer } from './ws/server';

dotenv.config();

async function main(): Promise<void> {
  const config = loadConfig();
  const logger = createLogger(config.logLevel);

  logger.info('boot.start', {
    port: config.port,
    tls: config.tls !== null,
    dbPath: config.dbPath,
    logLevel: config.logLevel,
    devCommands: config.allowDevCommands,
  });

  const db = new Db(config.dbPath, logger);
  db.maintenance(Date.now(), config.room.archiveRetentionDays);

  const runtime = createRuntime(config, logger, db);
  const handle = await startServer(runtime);

  let shuttingDown = false;
  const shutdown = async (signal: string): Promise<void> => {
    if (shuttingDown) return;
    shuttingDown = true;
    logger.info('shutdown.begin', { signal });

    const force = setTimeout(() => {
      logger.error('shutdown.force_exit', {});
      process.exit(1);
    }, 10_000);
    force.unref?.();

    try {
      await handle.close();
      db.close();
      clearTimeout(force);
      logger.info('shutdown.done', {});
      process.exit(0);
    } catch (error) {
      logger.error('shutdown.failed', {
        detail: error instanceof Error ? error.message : String(error),
      });
      process.exit(1);
    }
  };

  process.on('SIGINT', () => {
    void shutdown('SIGINT');
  });
  process.on('SIGTERM', () => {
    void shutdown('SIGTERM');
  });
  process.on('unhandledRejection', (reason) => {
    logger.error('unhandled_rejection', { detail: String(reason) });
  });
  process.on('uncaughtException', (error: Error) => {
    logger.error('uncaught_exception', { detail: error.message });
    process.exit(1);
  });

  logger.info('boot.ready', { port: handle.port });
}

main().catch((error: unknown) => {
  // 启动失败直接打到 stderr，不打 JSON，方便看容器日志
  console.error('[boot] failed:', error);
  process.exit(1);
});