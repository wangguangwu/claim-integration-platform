#!/usr/bin/env bash
# 停止本地开发基础设施，保留 named volume。下次 start 沿用现有数据。
# 需要连数据一起清掉时用 scripts/docker-clean.sh。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
COMPOSE_FILE="${REPO_ROOT}/deploy/docker-compose.yml"

command -v docker >/dev/null 2>&1 || { echo "未找到 docker 命令" >&2; exit 1; }
[ -f "${COMPOSE_FILE}" ] || { echo "缺少 ${COMPOSE_FILE}" >&2; exit 1; }

echo "停止并移除容器，named volume 保留。" >&2
exec docker compose -f "${COMPOSE_FILE}" down "$@"
