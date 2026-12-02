# 本地开发基础设施编排 —— 技术方案

plan_id: DSN-001
spec: ./spec.md
状态：accepted

## 结论

一份 `deploy/docker-compose.yml` 定义六个容器：claim-db、claim-redis、claim-rocketmq-init（一次性）、claim-rocketmq-namesrv、claim-rocketmq-broker、claim-rocketmq-dashboard。五个常驻服务共享 bridge 网络 `claim-infra`，数据落四个 named volume。资源名统一 `claim-` 前缀。镜像锁具体 tag，凭据经 `env_file` 从 `deploy/properties/` 注入。broker 设 `brokerIP1 = host.docker.internal`，宿主机与 compose 内客户端共用同一可达地址；dashboard 只绑回环 8082，查看用。

## 备选与否决

| 方案 | 结论 | 理由 |
| --- | --- | --- |
| 镜像 `latest` | 否决 | 行为随拉取时间漂移；锁定 tag 可离线复现 |
| MySQL 5.7 | 否决 | 已停止维护，选 8.4 LTS |
| RocketMQ 4.9.7 | 否决 | 架构按 5.x 事件模型设计 |
| RocketMQ 5.3.0 | 否决 | 仅 amd64，M1 上依赖 QEMU 转译 |
| broker `--enable-proxy` | 否决 | 本地只需 10911/10909 直连 |
| Redis requirepass | 启用（原否决撤销） | 凭据统一由 `deploy/properties/` 管理后，Redis 与 MySQL 一样带密码，不再保留无凭据组件 |
| bind mount 存数据 | 否决 | 路径依赖本机，named volume 可跨机复现 |
| host 网络 | 否决 | 端口冲突不可控，服务名互访失效 |
| 不设 `brokerIP1` | 否决 | 宿主机客户端拿到容器内网 IP 无法连接 |
| `brokerIP1 = 127.0.0.1` | 否决 | 宿主机可用，但容器内客户端（dashboard）拿到该地址指向自身，`RemotingConnectException`；已实测 |
| `brokerIP1` = broker 容器 IP | 否决 | 地址随重建漂移，且 Docker Desktop 宿主机不可直接路由容器 IP |
| dashboard `network_mode: service:broker` | 否决 | 共享 broker 网络命名空间可解，但 dashboard 生命周期与端口声明都耦合到 broker，可维护性差 |
| dashboard 走 host 网络 | 否决 | Docker Desktop 宿主网络属实验特性，且失去服务名互访 |
| RocketMQ 用 `user: root` | 否决 | 改用 init 容器 chown，常驻服务仍以非 root 运行 |
| 不挂 broker store 卷 | 否决 | 违反 R4 |

## 版本表

| 服务 | 镜像 |
| --- | --- |
| claim-db | `mysql:8.4.13` |
| claim-redis | `redis:7.4.11-alpine` |
| claim-rocketmq-namesrv | `apache/rocketmq:5.3.2` |
| claim-rocketmq-broker | `apache/rocketmq:5.3.2` |
| claim-rocketmq-dashboard | `apacherocketmq/rocketmq-dashboard:2.1.0` |

五服务显式 `platform: linux/arm64`，与宿主机（mac M1）架构一致，不依赖转译。5.3.2 的 `ROCKETMQ_HOME=/home/rocketmq/rocketmq-5.3.2`。

## 端口与契约

| 服务 | 宿主机端口 | 容器端口 | 说明 |
| --- | --- | --- | --- |
| claim-db | 3306 | 3306 | MySQL |
| claim-redis | 6379（仅 127.0.0.1） | 6379 | 只监听回环 |
| claim-rocketmq-namesrv | 9876 | 9876 | nameserver |
| claim-rocketmq-broker | 10911 | 10911 | 客户端收发 |
| claim-rocketmq-broker | 10909 | 10909 | vip 通道 |
| claim-rocketmq-dashboard | 8082（仅 127.0.0.1） | 8082 | dashboard Web 页面 |

命名契约（R10）：项目名与网络名 `claim-infra`；服务名与 `container_name` 一致；卷 `claim-<服务标识>-data`（compose 实际卷名加 `claim-infra_` 前缀）。服务名即容器间 DNS 名，改名须同步 broker 参数与 `broker.conf`。

环境变量（来自 `deploy/properties/`，按组件拆分）：`MYSQL_ROOT_PASSWORD`、`MYSQL_DATABASE` 在 `mysql.properties`；`REDIS_PASSWORD` 在 `redis.properties`。

## 关键决策

- **凭据**：经 `env_file` 从 `deploy/properties/<组件>.properties` 注入，compose 不解析凭据变量；文件缺失时 `docker compose config` 报错。Redis 密码在容器内经 `--requirepass` 生效；dashboard 账号在启动时由入口脚本生成 `users.properties`。
- **broker 注册地址**：`brokerIP1 = host.docker.internal`。宿主机侧由 Docker Desktop 解析到本机（实测 `:10911` TCP 可达），容器侧解析到网关 `192.168.65.254` 再经发布端口回到 broker（实测 dashboard 与 mqadmin 均可取到运行时数据）。RocketMQ 接受主机名，5.3.2 启动日志为 `broker[broker-a, host.docker.internal:10911] boot success`。broker 与 dashboard 均显式声明 `extra_hosts: host.docker.internal:host-gateway`：broker 用来解析自身注册地址，dashboard 用来解析从 namesrv 拿到的地址；Docker Desktop 默认已带该解析，显式声明是为了不依赖平台隐式行为、并在 Linux 宿主机上同样可用。VIP 通道由字符串替换 `:10911 → :10909` 得到，主机名不受影响。
- **broker 地址**：`-n claim-rocketmq-namesrv:9876`、`-c /home/rocketmq/rocketmq-5.3.2/conf/broker.conf`，`broker.conf` 内 `namesrvAddr` 同值。服务名不可缩写为 `namesrv`（compose 网络无此名，会落到外部 DNS 假 IP）。`-c` 路径含版本目录名，升级镜像须同步。
- **健康检查**：namesrv/broker 用 `bash -c 'exec 3<>/dev/tcp/127.0.0.1/<port>'`；MySQL 用 `mysqladmin ping`；Redis 用 `redis-cli -a`（密码来自 `env_file`）`ping`。
- **启动顺序**：init（`service_completed_successfully`）→ namesrv（`service_healthy`）→ broker。
- **卷权限**：镜像用户 uid 3000，空卷 `root:root` 不可写；init 容器 chown，不用 `user: root`。
- **端口**：宿主机端口与容器端口一致（3306/6379/9876/10911/10909/8082），不做 `13306` 式偏移。偏移的唯一好处是避开宿主机已占用的同名端口，代价是所有客户端配置都要记一个非标准值、粘贴官方示例即报错。端口冲突按边界条件直接暴露，不用改端口绕过。Redis 与 dashboard 仍只绑 `127.0.0.1`：前者带 `requirepass`，后者需登录，缩小暴露面。
- **数据生命周期**：停机与清库分成两个脚本。`scripts/docker-stop.sh` 执行 `down`，容器移除、卷保留，下次启动沿用现有数据；`scripts/docker-clean.sh` 执行 `down -v`，连卷一起删。分开的原因是"停机"是高频动作而"删库"是破坏性动作，把 `-v` 挂在停机脚本上，任何一次例行停机都会顺带清空数据。改 `MYSQL_ROOT_PASSWORD` 后必须走 `clean`（或库内 `ALTER USER`），否则旧数据目录沿用旧密码，`mysql.properties` 与实际库不一致。
- **重启**：`unless-stopped`。
- **改名迁移**：服务名变更后旧容器不受新 compose 管理，须先 `down --remove-orphans` 或 `docker rm -f` 清理；卷名变更等于换卷，旧卷须 `docker volume rm` 清理。
- **dashboard**：环境变量 `NAMESRV_ADDR=claim-rocketmq-namesrv:9876` 连 namesrv（镜像内 `application.yml` 默认端口 8082、namesrv 走 `NAMESRV_ADDR`）；依赖 namesrv healthy 后启动。只绑回环，不做消息生产消费。开启登录：2.1.0 在 `loginRequired=false` 时登录接口抛 `NullPointerException`，因此设 `ROCKETMQ_CONFIG_LOGINREQUIRED=true`，并挂载 `dashboard-entrypoint.sh` 用 `rocketmq.properties` 的账号生成 `users.properties` 后启动 jar。

## 受影响文件

| 文件 | 用途 |
| --- | --- |
| `deploy/docker-compose.yml` | 服务、网络、卷、健康检查 |
| `deploy/README.md` | 组件连接手册，编排变更时同步 |
| `deploy/properties/{mysql,redis,rocketmq}.properties` | 本地开发凭据，compose 经 `env_file` 读取 |
| `deploy/rocketmq/dashboard-entrypoint.sh` | 用 `rocketmq.properties` 账号生成 dashboard 登录文件后启动 |
| `deploy/rocketmq/broker.conf` | broker 覆盖配置 |
| `scripts/docker-start.sh` | 启动编排 |
| `scripts/docker-stop.sh` | 停止编排，保留卷 |
| `scripts/docker-clean.sh` | 停止并删除卷，清空数据 |
| `spec/01-dev-infra/` | 需求、方案、任务 |
| `AGENTS.md` | 移除项目级 skill 节 |

## 回滚方案

- 停止：`./scripts/docker-stop.sh`，内部 `down`，容器移除、卷保留。
- 重置：`./scripts/docker-clean.sh`，内部 `down -v`，容器与卷一并删除，数据不可恢复。
- 文件回滚：删除上表部署文件、`scripts/`、`spec/01-dev-infra/`，恢复 `AGENTS.md` 删除的章节。
