#!/usr/bin/env bash
# 启动本地开发基础设施（claim-db / claim-redis / claim-rocketmq / dashboard）。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
COMPOSE_FILE="${REPO_ROOT}/deploy/docker-compose.yml"
PROP_DIR="${REPO_ROOT}/deploy/properties"

command -v docker >/dev/null 2>&1 || { echo "未找到 docker 命令" >&2; exit 1; }
[ -f "${COMPOSE_FILE}" ] || { echo "缺少 ${COMPOSE_FILE}" >&2; exit 1; }
for name in mysql redis rocketmq; do
  [ -f "${PROP_DIR}/${name}.properties" ] || { echo "缺少 ${PROP_DIR}/${name}.properties" >&2; exit 1; }
done

exec docker compose -f "${COMPOSE_FILE}" up -d "$@"
