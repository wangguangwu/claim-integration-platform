#!/bin/sh
# 用 compose 注入的账号生成 dashboard 登录文件，凭据只保存在 deploy/properties/rocketmq.properties 中。
set -e

: "${ROCKETMQ_DASHBOARD_USER:?ROCKETMQ_DASHBOARD_USER is required}"
: "${ROCKETMQ_DASHBOARD_PASSWORD:?ROCKETMQ_DASHBOARD_PASSWORD is required}"

mkdir -p /tmp/rocketmq-console/data
printf '%s=%s,1\n' "${ROCKETMQ_DASHBOARD_USER}" "${ROCKETMQ_DASHBOARD_PASSWORD}" \
  > /tmp/rocketmq-console/data/users.properties

exec java $JAVA_OPTS -jar /rocketmq-dashboard.jar
