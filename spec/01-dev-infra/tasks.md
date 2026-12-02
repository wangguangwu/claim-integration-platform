# 本地开发基础设施编排 —— 任务清单

spec: ./spec.md
plan: ./plan.md

### TASK-001-01 编写 compose 编排骨架

上游：REQ-001 / DSN-001
依赖：无
允许改动范围：`deploy/docker-compose.yml`（新建）
内容：定义 `claim-infra` 网络、四个 named volume、五服务；镜像锁 tag、端口映射、`${MYSQL_ROOT_PASSWORD:?}` 注入、restart、healthcheck、init chown 卷、启动依赖。
验收：TC-001-01、TC-001-02、TC-001-03
状态：done

### TASK-001-02 编写环境变量模板与 broker 配置

上游：REQ-001 / DSN-001
依赖：TASK-001-01
允许改动范围：`deploy/properties/*.properties`（新建）、`deploy/rocketmq/broker.conf`（新建）
内容：`mysql.properties` 提供 `MYSQL_ROOT_PASSWORD`、`MYSQL_DATABASE`，`redis.properties` 提供 `REDIS_PASSWORD`；`broker.conf` 写入 `brokerIP1`、`namesrvAddr` 与镜像默认项。
验收：TC-001-02、TC-001-07、TC-001-09
状态：done

### TASK-001-03 启动验证与文档回填

上游：REQ-001 / DSN-001
依赖：TASK-001-01、TASK-001-02
允许改动范围：`spec/01-dev-infra/tasks.md`、`spec/shared/GLOBAL.md`、`.workbuddy/memory/2026-12-02.md`
内容：准备 `deploy/properties/*.properties` 凭据，config 校验、起容器、逐条验收 TC-001-03~09；回填任务状态、更新 GLOBAL.md 阶段边界、记录日志。
验收：TC-001-03、TC-001-04、TC-001-05、TC-001-06、TC-001-07、TC-001-08、TC-001-09
状态：done

### TASK-001-04 统一资源命名为 claim- 前缀

上游：REQ-001 / DSN-001
依赖：TASK-001-01、TASK-001-02
允许改动范围：`deploy/docker-compose.yml`、`deploy/rocketmq/broker.conf`、`spec/01-dev-infra/`
内容：按 R10 把服务名与卷名加 `claim-` 前缀；同步 broker `-n` 与 `broker.conf` 的 `namesrvAddr`；清理旧服务名残留容器与旧卷。
验收：TC-001-01、TC-001-03、TC-001-05、TC-001-07、TC-001-10
状态：done

### TASK-001-05 RocketMQ 切换 arm64 原生镜像

上游：REQ-001 / DSN-001
依赖：TASK-001-04
允许改动范围：`deploy/docker-compose.yml`、`spec/01-dev-infra/`
内容：按 R12 把三服务镜像由 5.3.0（amd64）改为 5.3.2（arm64），声明 `platform: linux/arm64`；同步 `-c` 与挂载点的版本目录名。
验收：TC-001-01、TC-001-03、TC-001-07、TC-001-11
状态：done

### TASK-001-06 删除项目级 skills

上游：REQ-001 / DSN-001
依赖：TASK-001-05
允许改动范围：`skills/`（删除）、`AGENTS.md`（删除「项目级 Skill」节及「与 Spec Coding 的配合」中 skill 相关段落）
内容：删除 `skills/` 下三个 skill（`dev-god`、`dev-expert`、`humanizer`）及 `skills/.skills_store_lock.json`；同步删除 `AGENTS.md` 中指向这些 skill 的章节，避免文档指向不存在的能力。
验收：TC-001-12
状态：done

### TASK-001-07 创建 Docker 启停脚本

上游：REQ-001 / DSN-001
依赖：TASK-001-05
允许改动范围：`scripts/`（新建）
内容：创建 `scripts/docker-start.sh`（执行 `docker compose -f deploy/docker-compose.yml up -d`）与 `scripts/docker-stop.sh`（执行 `docker compose -f deploy/docker-compose.yml down`，保留卷；删卷脚本见 TASK-001-12）；脚本从自身所在仓库根定位 compose 文件，不依赖调用时的工作目录；可执行权限。
验收：TC-001-13、TC-001-14
状态：done（TASK-001-12 已把 stop 的 `down -v` 拆为 `down`）

### TASK-001-08 添加 RocketMQ dashboard

上游：REQ-001 / DSN-001
依赖：TASK-001-05
允许改动范围：`deploy/docker-compose.yml`
内容：按 R13 增加 `claim-rocketmq-dashboard` 服务，镜像 `apacherocketmq/rocketmq-dashboard:2.1.0`；端口 `127.0.0.1:8082:8082`；环境变量 `NAMESRV_ADDR=claim-rocketmq-namesrv:9876`；依赖 namesrv healthy 后启动；加入 `claim-infra` 网络。
验收：TC-001-15、TC-001-01、TC-001-03、TC-001-10
状态：done（TC-001-15 依赖 TASK-001-09 的 broker 地址修正，已随之通过：`/cluster/list.query` 返回 `brokerActive:true`、`brokerAddrs=host.docker.internal:10911`）

### TASK-001-09 修正 broker 注册地址为 host.docker.internal

上游：REQ-001 / DSN-001
依赖：TASK-001-08
允许改动范围：`deploy/rocketmq/broker.conf`、`deploy/docker-compose.yml`
内容：按 R7 把 `brokerIP1` 由 `127.0.0.1` 改为 `host.docker.internal`；broker 服务加 `extra_hosts: host.docker.internal:host-gateway` 兼容 Linux 宿主机；重建 broker 与 dashboard 验证。
验收：TC-001-07、TC-001-16、TC-001-15
状态：done（broker 日志 `broker[broker-a, host.docker.internal:10911] boot success`；`clusterList` 显示 `ACTIVATED=true`；宿主机 `host.docker.internal:10911` TCP 可达；dashboard 取到真实 broker 数据。实际改动加在 broker 与 dashboard 两个服务上，dashboard 作为客户端同样需要解析该主机名，已同步 R7）

### TASK-001-10 编写组件连接手册

上游：REQ-001 / DSN-001
依赖：TASK-001-07、TASK-001-08
允许改动范围：`deploy/README.md`（新建）、`AGENTS.md`（路由表加指针）、`spec/01-dev-infra/`
内容：记录 MySQL、Redis、RocketMQ、Dashboard 的宿主机与容器内地址、凭据来源、客户端配置片段、容器互访方式与常见故障。
验收：文档中的每条客户端命令均在本机实测通过（`redis-cli ping` 返回 PONG、`mysql` 可列出 `claim_db`、`mqadmin topicList` 可输出、dashboard 基本认证返回 200）。
状态：done

### TASK-001-11 停止时删除数据卷

上游：REQ-001 / DSN-001
依赖：TASK-001-07
允许改动范围：`scripts/docker-stop.sh`、`deploy/README.md`、`spec/01-dev-infra/`
内容：停止脚本由 `down` 改为 `down -v`，容器与 named volume 一并删除，不保留数据；同步 R4、边界条件、TC-001-08、TC-001-14 与连接手册。
验收：执行脚本后 `docker volume ls` 无 `claim-infra_*` 卷；再次启动 MySQL 按 `mysql.properties` 当前密码重新初始化，旧密码返回 `Access denied`。
状态：superseded by TASK-001-12（`-v` 挂在停机脚本上，例行停机即清库，破坏性动作与高频动作耦合；R4 已改为停机保数据、清库独立脚本）

### TASK-001-12 拆分停机与清库脚本

上游：REQ-001 / DSN-001
依赖：TASK-001-07
允许改动范围：`scripts/docker-stop.sh`、`scripts/docker-clean.sh`（新建）、`deploy/README.md`、`spec/01-dev-infra/`
内容：按 R4 把 `docker-stop.sh` 还原为 `down`（容器移除、卷保留）；新增 `docker-clean.sh` 执行 `down -v`（容器与卷一并删除）。两个脚本共用同一套仓库根定位与前置校验。同步 R4、边界条件、TC-001-08、TC-001-14、新增 TC-001-18 与连接手册中的改密码流程。
验收：TC-001-08、TC-001-14、TC-001-18
状态：done

### TASK-001-13 宿主机端口改为标准端口

上游：REQ-001 / DSN-001
依赖：TASK-001-01
允许改动范围：`deploy/docker-compose.yml`、`deploy/README.md`、`spec/01-dev-infra/`
内容：按 R5 去掉宿主机端口偏移：claim-db `3306:3306`、claim-redis `127.0.0.1:6379:6379`；namesrv/broker/dashboard 原本同值，不变。同步端口表、连接手册中的客户端命令与 JDBC/Redis 配置、TC-001-04、TC-001-05。
验收：TC-001-04、TC-001-05、TC-001-13
状态：done

### TASK-001-14 凭据按组件拆为 properties 并修复 dashboard 登录

上游：REQ-001 / DSN-001
依赖：TASK-001-08、TASK-001-13
允许改动范围：`deploy/docker-compose.yml`、`deploy/properties/`（新建）、`deploy/rocketmq/dashboard-entrypoint.sh`（新建）、`scripts/docker-start.sh`、`deploy/README.md`、`spec/01-dev-infra/`、`.gitignore`
内容：按 R3 删除 `.env` / `.env.example`，改为 `deploy/properties/{mysql,redis,rocketmq}.properties` 按组件存放本地开发凭据，compose 经 `env_file` 注入；Redis 增加 `requirepass` 并同步健康检查；按 R13 设 `ROCKETMQ_CONFIG_LOGINREQUIRED=true`，新增入口脚本用 `rocketmq.properties` 账号生成 `users.properties` 后启动，修复 2.1.0 `loginRequired=false` 时登录接口 NPE；同步 README 与 spec / plan。
验收：TC-001-02、TC-001-05、TC-001-09、TC-001-13、TC-001-15
状态：done（实测：`docker compose config` 通过；Redis 带密码返回 PONG、不带密码返回 NOAUTH；dashboard 登录返回 `loginUserRole:1` 且 `cluster/list.query` 的 `brokerActive` 为 `true`；五个常驻容器 healthy）
