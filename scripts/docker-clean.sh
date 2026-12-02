#!/usr/bin/env bash
# 停止本地开发基础设施，并删除 named volume。数据不可恢复。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
COMPOSE_FILE="${REPO_ROOT}/deploy/docker-compose.yml"

command -v docker >/dev/null 2>&1 || { echo "未找到 docker 命令" >&2; exit 1; }
[ -f "${COMPOSE_FILE}" ] || { echo "缺少 ${COMPOSE_FILE}" >&2; exit 1; }

echo "停止并删除容器与 named volume，数据不可恢复。" >&2
exec docker compose -f "${COMPOSE_FILE}" down -v "$@"
