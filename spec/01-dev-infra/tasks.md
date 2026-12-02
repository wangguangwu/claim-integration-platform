# 本地开发基础设施编排 —— 任务清单

spec: ./spec.md
plan: ./plan.md

### TASK-001-01 编写 compose 编排骨架

上游：REQ-001 / DSN-001
依赖：无
允许改动范围：`deploy/docker-compose.yml`（新建）
内容：定义 `claim-infra` 网络、四个 named volume、claim-db / claim-redis / claim-rocketmq-init / claim-rocketmq-namesrv / claim-rocketmq-broker 五服务；镜像锁 tag、端口映射、`${MYSQL_ROOT_PASSWORD:?}` 注入、restart 策略、健康检查、init 容器 chown 卷、namesrv/broker 等待 init 完成、broker 依赖 namesrv healthy。
验收：TC-001-01、TC-001-02、TC-001-03
状态：done

### TASK-001-02 编写环境变量模板与 broker 配置

上游：REQ-001 / DSN-001
依赖：TASK-001-01
允许改动范围：`deploy/.env.example`（新建）、`deploy/rocketmq/broker.conf`（新建）
内容：`.env.example` 提供 `MYSQL_ROOT_PASSWORD` 与 `MYSQL_DATABASE` 模板及注释；`broker.conf` 写入 `brokerIP1 = 127.0.0.1` 及镜像默认项。
验收：TC-001-02、TC-001-07、TC-001-09
状态：done

### TASK-001-03 启动验证与文档回填

上游：REQ-001 / DSN-001
依赖：TASK-001-01、TASK-001-02
允许改动范围：`spec/01-dev-infra/tasks.md`、`spec/shared/GLOBAL.md`、`.workbuddy/memory/2026-12-02.md`
内容：生成临时 `.env`（不入库），`docker compose config` 校验、起容器、逐条验收 TC-001-03~09；通过后回填任务状态、更新 GLOBAL.md 阶段边界、记录工作日志；清理临时 `.env` 或保留于本地并确认被 gitignore。
验收：TC-001-03、TC-001-04、TC-001-05、TC-001-06、TC-001-07、TC-001-08、TC-001-09
状态：done

### TASK-001-04 统一资源命名为 claim- 前缀

上游：REQ-001 / DSN-001
依赖：TASK-001-01、TASK-001-02
允许改动范围：`deploy/docker-compose.yml`、`deploy/rocketmq/broker.conf`、`spec/01-dev-infra/spec.md`、`spec/01-dev-infra/plan.md`、`spec/01-dev-infra/tasks.md`
内容：按 R10 把服务名 `redis` / `rocketmq-*` 改为 `claim-redis` / `claim-rocketmq-*`，卷名 `redis-data` / `rocketmq-*-data` 改为 `claim-redis-data` / `claim-rocketmq-*-data`；同步 broker 启动参数与 `broker.conf` 的 `namesrvAddr` 为 `claim-rocketmq-namesrv:9876`。容器名与项目名已是 `claim-` 前缀，保持不变。旧卷 `claim-infra_redis-data` 等因名称变更不再被引用，属显式数据迁移：需停容器后 `down -v` 重建（本地开发数据可丢弃）。
验收：TC-001-01、TC-001-03、TC-001-05、TC-001-07、TC-001-10
状态：done（TC 全通过；旧服务名残留容器已按 TASK-001-04 边界条件清理）

### TASK-001-05 RocketMQ 切换到 arm64 原生镜像

上游：REQ-001 / DSN-001
依赖：TASK-001-04
允许改动范围：`deploy/docker-compose.yml`、`spec/01-dev-infra/spec.md`、`spec/01-dev-infra/plan.md`、`spec/01-dev-infra/tasks.md`
内容：按 R12 把三个 RocketMQ 服务的镜像由 `apache/rocketmq:5.3.0`（amd64，靠 QEMU 转译）改为 `apache/rocketmq:5.3.2`（arm64 原生），显式声明 `platform: linux/arm64`；同步 `-c` 启动参数与 `broker.conf` 挂载点到 `rocketmq-5.3.2` 目录。MySQL、Redis 已是 arm64，不动。
验收：TC-001-01、TC-001-03、TC-001-07、TC-001-11
状态：done（TC 全通过；四容器镜像均为 arm64，容器内 uname -m = aarch64，broker 版本 V5_3_2）
