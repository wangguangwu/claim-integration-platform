# 本地开发基础设施编排 —— 技术方案

plan_id: DSN-001
spec: ./spec.md
状态：accepted

## 结论

在 `deploy/docker-compose.yml` 中用一份编排定义五个容器（claim-db、claim-redis、claim-rocketmq-init、claim-rocketmq-namesrv、claim-rocketmq-broker），其中 init 为一次性权限修复容器；四个常驻服务共享 bridge 网络 `claim-infra`，数据落在四个 named volume。所有可命名资源统一以 `claim-` 开头，与平台归属对齐。镜像全部锁到本机已缓存的具体 tag，凭据只经 `${VAR:?}` 从 `.env` 注入，缺失即报错。broker 用自定义 `broker.conf` 设 `brokerIP1 = 127.0.0.1`，解决宿主机客户端从 namesrv 拿到容器内网 IP 而无法回连的问题。

## 备选与否决

| 方案 | 采纳/否决 | 理由 |
| --- | --- | --- |
| 镜像 tag 用 `latest` | 否决 | 拉取结果随时间变化，同一份 compose 在不同日期行为不同；本机缓存的确定 tag 可离线复现 |
| MySQL 5.7 | 否决 | 架构文档未指定版本，5.7 已停止维护；选 8.4 LTS |
| RocketMQ 4.9.7 | 否决 | 架构按 5.x 事件模型设计；4.x 无 proxy 与新版消费语义，避免后续客户端版本错配 |
| RocketMQ 5.3.0 | 否决 | 本地缓存镜像仅为 amd64，在 M1（arm64）上依赖 QEMU 转译，启动慢且非原生；改用有原生 arm64 的 5.3.2 |
| 启用 broker `--enable-proxy` | 否决 | 本地开发只需 10911/10909 直连；proxy 额外占 8080/8081，增加无谓端口 |
| Redis 设 requirepass | 否决 | 只绑定 127.0.0.1，无局域网暴露；设密码需同时处理 healthcheck 与 .env，收益低于复杂度 |
| bind mount 宿主机目录存数据 | 否决 | 权限与路径依赖开发者本机；named volume 由 compose 统一管理，可跨机复现 |
| host 网络模式 | 否决 | 端口冲突不可控，容器名互访失效；bridge + 服务名是标准做法 |
| broker 地址不设 `brokerIP1` | 否决 | broker 会把容器内网 IP 注册到 namesrv，宿主机客户端拿到后无法连接 |
| RocketMQ 服务设 `user: root` 绕过卷权限 | 否决 | 以 root 跑消息中间件不必要；改用一次性 init 容器把卷 chown 到 uid 3000，常驻服务仍以镜像默认用户运行 |
| 不挂载 broker store 卷 | 否决 | 违反 R4 数据持久化要求 |

## 版本表（镜像锁定）

| 服务 | 镜像 | 选用理由 |
| --- | --- | --- |
| claim-db | `mysql:8.4.13` | 8.4 LTS，本机已缓存；对应架构文档「申请数据库 MySQL」 |
| claim-redis | `redis:7.4.11-alpine` | 7.4 稳定版，alpine 体积小，本机已缓存 |
| claim-rocketmq-namesrv | `apache/rocketmq:5.3.2` | 5.x 主线，有原生 arm64 镜像；`ROCKETMQ_HOME=/home/rocketmq/rocketmq-5.3.2` 已实机确认 |
| claim-rocketmq-broker | `apache/rocketmq:5.3.2` | 与 namesrv 同版本，避免版本错配 |

环境约束：开发机为 mac M1（arm64）。MySQL 8.4.13、Redis 7.4.11-alpine 本地镜像均为 arm64 原生；RocketMQ 5.3.0 只有 amd64、依赖 QEMU 转译，已否决，改用 5.3.2 的 arm64 原生镜像。三服务显式声明 `platform: linux/arm64`，避免 compose 在不同架构机器上拉错镜像。远端 manifest 可能因网络抖动读不到，但 5.3.2 arm64 镜像已缓存于本机，可离线复现。

## 端口与契约

| 服务 | 宿主机端口 | 容器端口 | 说明 |
| --- | --- | --- | --- |
| claim-db | 13306 | 3306 | MySQL 连接 |
| claim-redis | 16379（仅 127.0.0.1） | 6379 | 只监听回环，降低暴露面 |
| claim-rocketmq-namesrv | 9876 | 9876 | nameserver |
| claim-rocketmq-broker | 10911 | 10911 | 客户端收发消息 |
| claim-rocketmq-broker | 10909 | 10909 | vip 通道 |

命名契约（R10）：compose 项目名 `claim-infra`；网络 `claim-infra`；服务名与 `container_name` 一致，取 `claim-db`、`claim-redis`、`claim-rocketmq-init`、`claim-rocketmq-namesrv`、`claim-rocketmq-broker`；卷 `claim-db-data`、`claim-redis-data`、`claim-rocketmq-namesrv-data`、`claim-rocketmq-broker-data`（compose 实际卷名为 `claim-infra_` 前缀 + 上述卷名）。服务名同时是容器间 DNS 名，改名必须同步 broker 启动参数与 `broker.conf`。

环境变量（全部来自 `.env`，`.env.example` 提供模板）：

| 变量 | 必填 | 用途 |
| --- | --- | --- |
| `MYSQL_ROOT_PASSWORD` | 是 | MySQL root 密码 |
| `MYSQL_DATABASE` | 否，默认 `claim_db` | 初始化业务库名 |

## 关键决策

- **凭据注入**：`MYSQL_ROOT_PASSWORD` 用 `${MYSQL_ROOT_PASSWORD:?请设置...}`，compose 解析阶段即校验，缺失直接失败，不留「空密码也能起」的口子。
- **broker 地址**：挂载 `deploy/rocketmq/broker.conf` 覆盖镜像默认配置，除 `brokerIP1 = 127.0.0.1`、`namesrvAddr = claim-rocketmq-namesrv:9876` 外保留集群名、brokerName、刷盘等默认值，避免自定义配置丢默认项。启动命令用 `command: ["broker", "-n", "claim-rocketmq-namesrv:9876", "-c", "/home/rocketmq/rocketmq-5.3.2/conf/broker.conf"]`，`-n` 由 `mqbroker` 透传给 `BrokerStartup`（已实机核对脚本参数处理）。`-c` 路径与挂载点含版本目录名 `rocketmq-5.3.2`，升级镜像时必须同步修改，否则读到镜像默认配置而非自定义配置。服务名必须用完整的 `claim-rocketmq-namesrv`：实机发现缩写 `namesrv` 在 compose 网络中不存在，会落到宿主外部 DNS 并返回 `198.18.1.70` 之类的假 IP，broker 启动看似成功但注册持续超时。`brokerIP1 = 127.0.0.1` 只面向宿主机客户端；若后续把应用也放进 compose 网络，需为该场景单独设定 broker 注册地址。
- **健康检查**：namesrv/broker 镜像无 `nc`，但含 `bash`，用 `bash -c 'exec 3<>/dev/tcp/127.0.0.1/<port>'` 做 TCP 探测；MySQL 用 `mysqladmin ping`，Redis 用 `redis-cli ping`。
- **启动顺序**：namesrv 与 broker 通过 `depends_on` 的 `condition: service_completed_successfully` 等待 init 容器完成卷 chown；broker 再以 `condition: service_healthy` 等待 namesrv。杜绝 broker 启动即连不上 namesrv 的竞态，也避免空卷 root:root 导致 broker 初始化失败。
- **卷权限根因（实机验证）**：`apache/rocketmq:5.3.0` 默认用户为 `rocketmq`（uid/gid 3000），而 Docker 对宿主机新建的 named volume 挂载点赋予 `root:root` 且 `755`，rocketmq 用户无法写 `/home/rocketmq/store`，broker 初始化返回 false；其 shutdown 阶段的 `ScheduleMessageService.configFilePath` NPE 是次生现象，不是根因。init 容器以 root 运行 `chown -R 3000:3000` 后退出，随后服务以非 root 启动。
- **重启策略**：全部 `unless-stopped`，本机重启后自动恢复，符合本地开发直觉。
- **改名迁移的坑（TASK-001-04 实机）**：compose 按服务名追踪容器，服务从 `redis` 改为 `claim-redis` 后，旧服务名创建的容器不再受当前 compose 管理，`down` 不会移除它，残留容器占用 `container_name` 导致新容器起不来。必须先按旧服务名 `down --remove-orphans` 或 `docker rm -f` 清掉旧容器。同理卷名变更等于换卷：新卷重新创建，旧卷成为孤儿，本地开发数据可丢弃则 `docker volume rm` 清理。该场景已写入 spec 边界条件。

## 受影响文件

| 文件 | 用途 |
| --- | --- |
| `deploy/docker-compose.yml` | 服务、网络、卷、健康检查 |
| `deploy/.env.example` | 变量模板（实际 `.env` 不入库） |
| `deploy/rocketmq/broker.conf` | broker 最小覆盖配置 |
| `spec/01-dev-infra/spec.md` | 需求与验收 |
| `spec/01-dev-infra/plan.md` | 本方案 |
| `spec/01-dev-infra/tasks.md` | 任务拆分 |

## 回滚方案

- 软回滚：`docker compose -f deploy/docker-compose.yml down` 停止并移除容器，保留卷数据。
- 硬回滚：`docker compose down -v` 同时删除卷，回到未引入基础设施状态（破坏性，需人工确认）。
- 文件回滚：删除上表三个部署文件与 `spec/01-dev-infra/` 目录，改动未在仓库其他位置产生副作用。
