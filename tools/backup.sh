#!/usr/bin/env bash
# ============================================================================
# SQLite 在线备份（服务不用停）+ 完整性校验 + 按天清理旧快照
#
# 用法（任意目录执行）：
#   ./scripts/backup.sh
#
# 环境变量：
#   SERVER_DIR  服务端目录，默认 <脚本目录>/../server
#   KEEP_DAYS   快照保留天数，默认 14；<= 0 表示不清理
#   MODE        auto | docker | node，默认 auto：
#               auto   = docker 里 huolong-server 容器在跑就走 docker compose exec，否则走本机 node
#               docker = 强制 docker compose exec（容器内调用 dist/tools/db-backup.js）
#               node   = 强制本机 node dist/tools/db-backup.js（裸机部署 / 演练）
#   DB_PATH     node 模式下源库路径，默认 $SERVER_DIR/data/huolong.db
#
# 产物：$SERVER_DIR/backups/huolong-YYYYmmdd-HHMMSS.db（单文件快照，已过 integrity_check）
# 备份原理：better-sqlite3 的 backup()（SQLite Online Backup API），WAL 中已提交事务会进快照。
# ============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SERVER_DIR="${SERVER_DIR:-$(cd "$SCRIPT_DIR/../server" && pwd)}"
KEEP_DAYS="${KEEP_DAYS:-14}"
MODE="${MODE:-auto}"
BACKUP_DIR="$SERVER_DIR/backups"
TS="$(date +%Y%m%d-%H%M%S)"
NAME="huolong-$TS.db"
HOST_DEST="$BACKUP_DIR/$NAME"
COMPOSE=(docker compose -f "$SERVER_DIR/docker-compose.yml")

mkdir -p "$BACKUP_DIR"

use_docker=0
if [ "$MODE" = "docker" ]; then
  use_docker=1
elif [ "$MODE" = "auto" ]; then
  if command -v docker >/dev/null 2>&1 \
    && "${COMPOSE[@]}" ps --status running --quiet huolong-server 2>/dev/null | grep -q .; then
    use_docker=1
  fi
fi

if [ "$use_docker" = "1" ]; then
  # 容器内 /app/backups 即宿主机 $SERVER_DIR/backups（见 docker-compose.yml 卷）
  OUT="$("${COMPOSE[@]}" exec -T huolong-server \
    node dist/tools/db-backup.js backup /app/data/huolong.db "/app/backups/$NAME")"
else
  [ -f "${DB_PATH:-$SERVER_DIR/data/huolong.db}" ] || { echo "找不到源库：${DB_PATH:-$SERVER_DIR/data/huolong.db}" >&2; exit 1; }
  OUT="$(cd "$SERVER_DIR" && node dist/tools/db-backup.js backup "${DB_PATH:-$SERVER_DIR/data/huolong.db}" "$HOST_DEST")"
fi

printf '%s\n' "$OUT"
if ! printf '%s' "$OUT" | grep -q '"ok":true'; then
  echo "备份校验失败（integrity_check 不是 ok），请勿删除旧快照！" >&2
  exit 1
fi

if [ "$KEEP_DAYS" -gt 0 ] 2>/dev/null; then
  find "$BACKUP_DIR" -maxdepth 1 -type f -name 'huolong-*.db' -mtime +"$KEEP_DAYS" -print -delete
fi

SIZE="$(wc -c < "$HOST_DEST" | tr -d ' ')"
echo "备份完成：$HOST_DEST（${SIZE} 字节）"