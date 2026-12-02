# 本地开发基础设施编排（Docker Compose）

spec_id: REQ-001
状态：accepted
优先级：基础设施前置项
对应分支：01-dev-infra

## 目标

用一份 `docker-compose.yml` 提供本地开发所需的三个中间件：claim-db（MySQL）、claim-redis、claim-rocketmq。一次 `docker compose up -d` 起齐全套，开发者不各自拼装镜像与参数。

## 背景与约束

- 架构文档 `docs/arch/claim-application-service.md` 已确定技术栈含 MySQL、Redis、RocketMQ，但未定版本、端口、凭据与编排方式。
- `GLOBAL.md` 把 Docker Compose 列为「未引入」，并把「数据库与迁移方式」列为未确定项。本需求只交付**容器编排与连接参数**；业务库表、schema 迁移不在范围内。
- 本机已缓存所需镜像，版本在本需求中锁定，避免 `latest` 导致环境漂移。
- 凭据随仓库提供：`deploy/properties/{mysql,redis,rocketmq}.properties` 按组件存放本地开发凭据，compose 经 `env_file` 读取；这些值只用于本机，不用于任何共享环境。

## 业务规则

R1：三个逻辑服务必须是 `claim-db`、`claim-redis`、`claim-rocketmq`；RocketMQ 由 `claim-rocketmq-namesrv`、`claim-rocketmq-broker` 与可选查看用的 `claim-rocketmq-dashboard` 组成，对外仍视为一个中间件。

R2：镜像必须锁到具体 tag，不得使用 `latest` 或无 tag。取值见 `plan.md` 版本表。

R3：所有密码/凭据放在 `deploy/properties/<组件>.properties`，由 compose 的 `env_file` 注入；compose 文件不得出现明文密码字面量。properties 文件缺失时 `docker compose config` 必须报错退出。

R4：数据落在 named volume。`scripts/docker-stop.sh` 执行 `down`，只移除容器、**保留卷与数据**；清空数据是独立动作，由 `scripts/docker-clean.sh` 执行 `down -v` 删除容器与卷。两个动作不得混在同一个脚本里，避免习惯性停机导致数据丢失。

R5：宿主机端口与容器端口一致，不设偏移：claim-db 3306、claim-redis 6379、claim-rocketmq-namesrv 9876、claim-rocketmq-broker 10911 + 10909、claim-rocketmq-dashboard 8082（仅 127.0.0.1）。这些端口在验收前必须处于空闲。

R6：每个服务必须有 healthcheck；`docker compose up -d` 后 120 秒内全部达到 healthy。

R7：broker 必须把 `brokerIP1` 设为 `host.docker.internal`，使宿主机客户端与 compose 网络内客户端（含 dashboard）拿到同一个可达地址。不得设为 `127.0.0.1`：容器内客户端会把该地址解析为自身，连接必然失败。broker 与 dashboard 两个服务都要加 `extra_hosts: host.docker.internal:host-gateway`：broker 需要它来解析自身注册地址，dashboard 需要它来解析从 namesrv 拿到的 broker 地址（Linux 宿主机必需，Docker Desktop 默认自带解析，显式声明可去掉对平台的隐式依赖）。

R8：所有容器接入同一个自定义 bridge 网络，容器间必须用**完整服务名**互访（broker 用 `claim-rocketmq-namesrv:9876` 找 namesrv），不依赖 host 网络；不得使用 `namesrv` 这类缩写在 compose 网络中查不到、会落到外部 DNS 的名称。

R9：restart 策略统一为 `unless-stopped`。

R10：compose 项目名、网络名、服务名、容器名、卷名一律以 `claim-` 开头，与 `claim-integration-platform` 归属对齐。服务名与 `container_name` 同名；卷采用 `claim-<服务标识>-data` 形式。据此，服务名同时是容器间 DNS 名，改名必须同步 broker 参数与 `broker.conf`，卷名变更等于换卷。

R11：RocketMQ 两个卷必须由一次性 init 容器先 `chown` 到 uid/gid 3000，namesrv 与 broker 均在 init 成功退出后才启动。不得改用 `user: root` 运行 RocketMQ 服务规避权限问题。

R12：所有镜像必须与宿主机架构一致，以原生架构运行，不得依赖 QEMU 转译。开发机为 mac M1（arm64），RocketMQ 必须用带原生 arm64 的 5.3.2，并显式声明 `platform: linux/arm64`；禁止用只有 amd64 的 5.3.0。镜像版本变更时，`ROCKETMQ_HOME` 相关路径（启动 `-c` 参数、`broker.conf` 挂载点）必须同步到新版本的目录名。

R13：dashboard 用 `apacherocketmq/rocketmq-dashboard:2.1.0`（arm64 原生），服务名 `claim-rocketmq-dashboard`，通过 `NAMESRV_ADDR=claim-rocketmq-namesrv:9876` 连 namesrv，依赖 namesrv healthy 后启动；不作为 broker 消息的生产/消费方，只做查看。dashboard 只监听 127.0.0.1:8082，不对外网暴露。dashboard 必须开启登录：2.1.0 在 `loginRequired=false` 时登录接口抛 `NullPointerException`，账号来自 `rocketmq.properties`，容器启动时生成 `users.properties`。

## 边界条件

| 场景 | 期望行为 |
| --- | --- |
| 缺少 `deploy/properties/*.properties` | `docker compose config` 非 0 退出，提示找不到 env_file |
| properties 文件存在但必填值为空 | compose 校验通过，对应容器启动失败并在日志中报错（MySQL 初始化缺少密码等） |
| dashboard 未登录访问接口 | 302 跳 `/#/login`；登录失败返回 `Bad username or password!` |
| 宿主机端口被占用 | `docker compose up -d` 报端口冲突，不静默改端口 |
| `./scripts/docker-stop.sh`（内部 `down`） | 容器移除，卷与数据保留；再次 start 沿用原库与原密码，`mysql.properties` 的新密码不生效 |
| `./scripts/docker-clean.sh`（内部 `down -v`） | 容器与卷一并删除，数据不可恢复；再次 start 时 MySQL 按 `mysql.properties` 当前密码重新初始化 |
| 改了 `mysql.properties` 的 `MYSQL_ROOT_PASSWORD` 但只用 stop/start | 旧数据目录沿用旧密码，`mysql.properties` 与实际库密码不一致，健康检查转 unhealthy；改密码必须走 `docker-clean.sh` 或库内 `ALTER USER` |
| RocketMQ broker 先于 namesrv 就绪 | broker 依赖 namesrv healthy 后才启动，不出现启动即连不上 |
| 客户端运行在宿主机 | 从 namesrv 拿到 `host.docker.internal:10911`，解析后经发布端口可连 |
| 客户端运行在 compose 网络内的其他容器 | 同样拿到 `host.docker.internal:10911`，经网关到宿主机发布端口可连；dashboard 依赖此路径读数据 |
| 客户端所在环境无法解析 `host.docker.internal` | broker 与 dashboard 均已声明 `extra_hosts: host.docker.internal:host-gateway`；仍不可解析（如非 Docker 环境的 CI）时改用宿主 LAN IP，属已知限制 |
| 改服务名或卷名后重建 | compose 按服务名追踪容器，`down` 不会移除旧服务名创建的容器；残留容器占用 `container_name`，新容器起不来。须先按旧服务名 `down --remove-orphans` 或手动 `docker rm -f` 清掉旧容器，再删除旧卷后重建 |

## 本期范围

做：

1. `deploy/docker-compose.yml`：三个中间件（五个常驻容器 + 一次性 init）的完整编排。
2. `deploy/properties/`：按组件的凭据文件与注释。
3. `deploy/rocketmq/broker.conf`：broker 的 `brokerIP1` 等最小配置。
4. `claim-rocketmq-dashboard`：RocketMQ 查看页面。
5. `scripts/docker-start.sh`、`scripts/docker-stop.sh`、`scripts/docker-clean.sh`：Docker 启动、停机（保数据）、清库（删卷）脚本。
6. `deploy/README.md`：各组件连接手册（地址、凭据、客户端配置、排错）。
7. 删除项目级 `skills/` 及 `AGENTS.md` 对应章节。
8. 对应的 spec / plan / tasks 文档。

不做：

1. 业务库表与 schema 迁移脚本（归属：后续数据库需求）。
2. 生产环境参数（密码强度、TLS、鉴权、资源限制、多副本）。
3. 应用服务接入 compose（五个业务服务尚未建工程）。
4. 集群化（MySQL 主从、Redis 哨兵/集群、RocketMQ 多 master）。

## 验收标准

TC-001-01：`docker compose -f deploy/docker-compose.yml config` 在提供 `deploy/properties/*.properties` 后退出码为 0，输出含 `claim-db`、`claim-redis`、`claim-rocketmq-init`、`claim-rocketmq-namesrv`、`claim-rocketmq-broker`、`claim-rocketmq-dashboard` 六个服务（init 为一次性容器；dashboard 由 TASK-001-08 引入）。

TC-001-02：删除 `deploy/properties/` 下任一文件后 `docker compose config` 退出码非 0，错误输出包含该文件路径；清空文件中必填值则容器启动失败并在日志报错。

TC-001-03：`docker compose up -d` 后 120 秒内 `docker compose ps` 显示五个常驻服务状态均为 `healthy`（含 dashboard），`claim-rocketmq-init` 状态为 `Exited (0)`。dashboard 未引入前为四个常驻，由 TASK-001-08 补齐。

TC-001-04：宿主机执行 `mysql -h127.0.0.1 -P3306 -uroot -p<env密码> -e 'SHOW DATABASES;'` 可列出 `claim_db`。

TC-001-05：`redis-cli -h 127.0.0.1 -p 6379 -a <redis.properties 密码> PING` 返回 `PONG`；不带密码返回 `NOAUTH Authentication required`。

TC-001-06：namesrv 9876 与 broker 10911 端口在宿主机可连通（TCP 建连成功）。

TC-001-07：broker 容器内生效配置中 `brokerIP1 = host.docker.internal`，且 broker 已向 namesrv 注册（namesrv 日志或 broker 启动日志可见 `boot success` 与注册成功）。

TC-001-16：从 `claim-rocketmq-namesrv` 容器执行 `mqadmin clusterList` 能看到 `broker-a` 且状态 `ACTIVATED=true`，无 `RemotingConnectException`；宿主机从 `host.docker.internal:10911` 建立 TCP 连接成功。

TC-001-08：执行 `./scripts/docker-clean.sh` 后 `docker volume ls` 中不存在 `claim-infra_*` 卷；再次 `start` 后 MySQL 初始化为空库，用 `mysql.properties` 当前密码可连，用清理前密码连接返回 `Access denied`。

TC-001-09：`deploy/properties/*.properties` 只存放本地开发凭据，compose 与 conf 中不出现密码字面量（`grep` 检查）。

TC-001-10：`docker compose -f deploy/docker-compose.yml config --services` 输出的每一个服务名均以 `claim-` 开头；`docker volume ls --format '{{.Name}}' | grep claim-infra` 的每一个卷名均含 `claim-` 前缀（`claim-infra_claim-*-data`）；`docker compose ps` 的每一个容器名均以 `claim-` 开头。不存在无前缀的 `redis` / `rocketmq-*` 命名。

TC-001-11：`docker compose config` 解析后 RocketMQ 三服务的 `platform` 均为 `linux/arm64`，镜像为 `apache/rocketmq:5.3.2`；对每个容器执行 `docker image inspect {{.Image}} --format '{{.Architecture}}'` 返回 `arm64`，容器内 `uname -m` 返回 `aarch64`。注意 `docker inspect {{.Platform}}` 只返回 OS（`linux`），不返回架构，不能用于此判定。MySQL、Redis 同为 arm64 原生镜像。

TC-001-12：`skills/` 目录不存在；`AGENTS.md` 中无指向 skill 目录或 skill 名称的引用；`git status` 中无残留 skill 文件。

TC-001-13：从仓库根目录执行 `./scripts/docker-start.sh`，`docker compose ps` 显示五个常驻服务达到 `healthy`（含 dashboard），`claim-rocketmq-init` 为 `Exited (0)`。dashboard 未引入前为四个常驻。

TC-001-14：从仓库根目录执行 `./scripts/docker-stop.sh`，五个常驻容器被移除，`docker compose ps` 无运行中的服务，`claim-infra_*` 四个卷仍存在。dashboard 未引入前为四个常驻。

TC-001-15：`docker compose config --services` 含 `claim-rocketmq-dashboard`；该服务在 namesrv healthy 后启动并达到 healthy；用 `rocketmq.properties` 的账号先取 `/rocketmq-dashboard/csrf-token` 再登录 `/login/login.do`，随后 `/cluster/list.query` 返回 `brokerActive":"true"`，`brokerAddrs` 为 `host.docker.internal:10911`；dashboard 日志无 `RemotingConnectException`。

TC-001-18：`docker-stop.sh` 后紧接 `docker-start.sh`，MySQL 仍用原密码可连、`claim_db` 中原有表与数据仍在（卷保留生效）；命令 `docker volume ls` 中 `claim-infra_claim-db-data` 在 stop 前后均存在。

## 待确认

1. 生产/测试环境是否复用同一套 compose，还是另起 profile —— 不阻塞本期，本期只交付本地开发编排。
