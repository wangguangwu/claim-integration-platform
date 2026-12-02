# 本地开发基础设施编排 —— 任务清单

spec: ./spec.md
plan: ./plan.md

### TASK-001-01 编写 compose 编排骨架

上游：REQ-001 / DSN-001
依赖：无
允许改动范围：`deploy/docker-compose.yml`（新建）
内容：定义 `claim-infra` 网络、四个 named volume、claim-db / redis / rocketmq-init / rocketmq-namesrv / rocketmq-broker 五服务；镜像锁 tag、端口映射、`${MYSQL_ROOT_PASSWORD:?}` 注入、restart 策略、健康检查、init 容器 chown 卷、namesrv/broker 等待 init 完成、broker 依赖 namesrv healthy。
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
