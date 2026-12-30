#!/usr/bin/env sh
# 审计日志保留期清理（POSIX 版本，供 Linux/macOS cron 使用）
set -eu

RETENTION_DAYS="${AUDIT_RETENTION_DAYS:-730}"
case "$RETENTION_DAYS" in
  ''|*[!0-9]*) echo "ERROR: AUDIT_RETENTION_DAYS must be a positive integer" >&2; exit 1 ;;
esac
if [ "$RETENTION_DAYS" -lt 1 ] || [ "$RETENTION_DAYS" -gt 36500 ]; then
  echo "ERROR: AUDIT_RETENTION_DAYS out of range (1..36500)" >&2
  exit 1
fi

DB_NAME="${DB_NAME:-vane}"
DB_HOST="${DB_HOST:-localhost}"
RAW_PORT="${DB_PORT:-5432}"
DB_PORT_NUM="${RAW_PORT##*:}"
DB_USER="${DB_USERNAME:-postgres}"
CONTAINER="${DB_CONTAINER:-vane-postgres-1}"
SCRIPT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
SQL_FILE="$SCRIPT_DIR/audit-retention.sql"

if command -v psql >/dev/null 2>&1; then
  PGPASSWORD="${DB_PASSWORD:-}" psql -h "$DB_HOST" -p "$DB_PORT_NUM" -U "$DB_USER" -d "$DB_NAME" \
    -v ON_ERROR_STOP=1 -v "retention_days=$RETENTION_DAYS" -f "$SQL_FILE"
  echo "审计日志清理完成：保留 ${RETENTION_DAYS} 天"
  exit 0
fi

if command -v docker >/dev/null 2>&1; then
  docker exec -i "$CONTAINER" psql -U "$DB_USER" -d "$DB_NAME" \
    -v ON_ERROR_STOP=1 -v "retention_days=$RETENTION_DAYS" -f - < "$SQL_FILE"
  echo "审计日志清理完成：保留 ${RETENTION_DAYS} 天"
  exit 0
fi

echo "ERROR: 未找到 psql 或 docker" >&2
exit 1
