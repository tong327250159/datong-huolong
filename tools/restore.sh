#!/usr/bin/env bash
# ============================================================================
# 从备份文件恢复 SQLite：校验备份 → 停服 → 留旧库副本 → 覆盖 → 起服 → 等健康检查
#
# 用法（任意目录执行）：
#   ./scripts/restore.sh <备份文件>
#   例：./scripts/restore.sh server/backups/huolong-20261216-101500.db
#
# 环境变量：
#   SERVER_DIR     服务端目录，默认 <脚本目录>/../server
#   MODE           auto | docker | node，默认 auto（docker 下 huolong-server 容器存在即走 docker 路径）
#   HEALTH_TIMEOUT 起服后等健康检查的秒数，默认 60
#
# 说明：旧库会改名成 data/huolong.db.before-restore-<时间戳> 留底，确认没问题后手动删。
#       docker 路径下容器以 node(uid 1000) 运行，恢复出来的文件要 chown 1000:1000 才写得动。
# ============================================================================
set -euo pipefail

if [ $# -lt 1 ]; then
  echo "用法：$0 <备份文件>" >&2
  exit 2
fi

SRC="$1"
[ -f "$SRC" ] || { echo "找不到备份文件：$SRC" >&2; exit 1; }
SRC_ABS="$(cd "$(dirname "$SRC")" && pwd)/$(basename "$SRC")"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SERVER_DIR="${SERVER_DIR:-$(cd "$SCRIPT_DIR/../server" && pwd)}"
MODE="${MODE:-auto}"
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-60}"
DATA_DIR="$SERVER_DIR/data"
DB="$DATA_DIR/huolong.db"
TS="$(date +%Y%m%d-%H%M%S)"
COMPOSE=(docker compose -f "$SERVER_DIR/docker-compose.yml")

mkdir -p "$DATA_DIR"

use_docker=0
if [ "$MODE" = "docker" ]; then
  use_docker=1
elif [ "$MODE" = "auto" ]; then
  if command -v docker >/dev/null 2>&1 \
    && "${COMPOSE[@]}" ps --all --quiet huolong-server 2>/dev/null | grep -q .; then
    use_docker=1
  fi
fi

echo "[1/5] 校验备份文件：$SRC_ABS"
VERIFY_JSON="$SRC_ABS"
# 容器里只能看到 /app/backups；备份不在 backups 目录时先拷进去再校验
case "$SRC_ABS" in
  "$SERVER_DIR/backups/"*) ;;
  *) if [ "$use_docker" = "1" ]; then
       mkdir -p "$SERVER_DIR/backups"
       cp "$SRC_ABS" "$SERVER_DIR/backups/restore-src-$TS.db"
       VERIFY_JSON="$SERVER_DIR/backups/restore-src-$TS.db"
     fi ;;
esac

if [ "$use_docker" = "1" ]; then
  OUT="$("${COMPOSE[@]}" run --rm --no-deps -T huolong-server \
    node dist/tools/db-backup.js verify "/app/backups/$(basename "$VERIFY_JSON")")"
else
  OUT="$(cd "$SERVER_DIR" && node dist/tools/db-backup.js verify "$VERIFY_JSON")"
fi
printf '%s\n' "$OUT"
if ! printf '%s' "$OUT" | grep -q '"ok":true'; then
  echo "备份文件校验失败，已中止恢复（现网数据未动）" >&2
  exit 1
fi

echo "[2/5] 停服"
if [ "$use_docker" = "1" ]; then
  "${COMPOSE[@]}" stop huolong-server >/dev/null
fi

echo "[3/5] 留旧库副本并覆盖"
if [ -f "$DB" ]; then
  mv "$DB" "$DB.before-restore-$TS"
fi
rm -f "$DB-wal" "$DB-shm"
cp "$SRC_ABS" "$DB"
chmod 644 "$DB"
if [ "$use_docker" = "1" ]; then
  chown 1000:1000 "$DB" 2>/dev/null || true
fi
echo "    旧库副本（如有）：$DB.before-restore-$TS"

if [ "$use_docker" = "1" ]; then
  echo "[4/5] 起服"
  "${COMPOSE[@]}" up -d huolong-server >/dev/null

  echo "[5/5] 等健康检查（最多 ${HEALTH_TIMEOUT}s）"
  DEADLINE=$(( $(date +%s) + HEALTH_TIMEOUT ))
  while :; do
    STATUS="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' huolong-server 2>/dev/null || echo unknown)"
    if [ "$STATUS" = "healthy" ]; then break; fi
    if [ "$STATUS" = "unhealthy" ] || [ "$STATUS" = "exited" ] || [ "$STATUS" = "dead" ]; then
      echo "容器状态 $STATUS，恢复失败；旧库副本在 $DB.before-restore-$TS" >&2
      "${COMPOSE[@]}" logs --tail 40 huolong-server >&2 || true
      exit 1
    fi
    if [ "$(date +%s)" -ge "$DEADLINE" ]; then
      echo "等健康检查超时（当前 $STATUS）；旧库副本在 $DB.before-restore-$TS" >&2
      exit 1
    fi
    sleep 2
  done

  echo "容器内复核："
  "${COMPOSE[@]}" exec -T huolong-server node dist/tools/db-backup.js verify /app/data/huolong.db
  echo "恢复完成 ✅ 容器健康。请检查 docker compose logs 确认 rooms.restored 数量。"
else
  echo "[4/5] node 模式：不自动起服 —— 请现在启动服务端（node dist/index.js）"
  echo "[5/5] 恢复完成 ✅ 旧库副本（如有）：$DB.before-restore-$TS"
  echo "（node 模式请确保恢复前服务端已停止，否则写冲突）"
fi