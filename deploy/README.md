# 本地基础设施连接手册

`deploy/docker-compose.yml` 编排的组件在**宿主机**上的连接方式。宿主机端口与容器端口一致（3306 / 6379 / 9876 / 10911 / 10909 / 8082），客户端用默认端口即可。MySQL 端口绑全网卡，Redis 与 dashboard 只绑 `127.0.0.1`；这些端口仅供本地开发，不要当成可共享的服务。

## 启停

```bash
./scripts/docker-start.sh   # 启动，等 5 个常驻服务 healthy
./scripts/docker-stop.sh    # 停止并移除容器，named volume 保留
./scripts/docker-clean.sh   # 停止并删除容器与 named volume，数据不可恢复
```

**停机不丢数据**：`docker-stop.sh` 内部是 `down`，卷保留，下次 `start` 沿用原库与原密码。要回到干净环境用 `docker-clean.sh`（内部 `down -v`），MySQL 按 `deploy/properties/mysql.properties` 的密码重新初始化。两个脚本分开，是为了避免例行停机顺带清库。

凭据文件在 `deploy/properties/` 下，按组件拆分（`mysql.properties` / `redis.properties` / `rocketmq.properties`），随仓库提供，直接改值即可，不需要额外创建环境变量文件。

## 连接总览

| 组件 | 宿主机地址 | 容器内地址 | 凭据 |
| --- | --- | --- | --- |
| MySQL | `127.0.0.1:3306` | `claim-db:3306` | 用户 `root`，密码见 `deploy/properties/mysql.properties` 的 `MYSQL_ROOT_PASSWORD` |
| Redis | `127.0.0.1:6379` | `claim-redis:6379` | 密码见 `deploy/properties/redis.properties` 的 `REDIS_PASSWORD` |
| RocketMQ nameserver | `127.0.0.1:9876` | `claim-rocketmq-namesrv:9876` | 无鉴权 |
| RocketMQ broker | 由 namesrv 下发 `host.docker.internal:10911` | 同左 | 无鉴权 |
| RocketMQ Dashboard | `http://127.0.0.1:8082` | `claim-rocketmq-dashboard:8082` | 账号密码见 `deploy/properties/rocketmq.properties` |

数据库名默认 `claim_db`（由 `MYSQL_DATABASE` 控制）。

## 凭据配置

账号密码按组件拆在 `deploy/properties/`，随仓库提供给本地开发使用，不要用于共享环境：

| 文件 | 变量 | 说明 |
| --- | --- | --- |
| `mysql.properties` | `MYSQL_ROOT_PASSWORD` / `MYSQL_DATABASE` | root 密码与初始化库名；密码只在数据目录为空时生效 |
| `redis.properties` | `REDIS_PASSWORD` | 启动参数 `--requirepass`；客户端连接需带密码 |
| `rocketmq.properties` | `ROCKETMQ_DASHBOARD_USER` / `ROCKETMQ_DASHBOARD_PASSWORD` | Dashboard 登录账号，容器启动时生成 `users.properties` |

compose 通过 `env_file` 直接读取这些文件，不依赖 `.env`。改完用 `./scripts/docker-start.sh` 重建对应容器；MySQL 密码的特殊性见下文。

## MySQL

```bash
mysql -h 127.0.0.1 -P 3306 -uroot -p claim_db
```

JDBC：

```
jdbc:mysql://127.0.0.1:3306/claim_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
```

- 版本 8.4.13，服务端字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci`。
- 宿主机端口与容器一致，均为 `3306`，客户端用默认端口即可，不需要改端口。
- 密码取 `deploy/properties/mysql.properties` 的 `MYSQL_ROOT_PASSWORD`。该密码只在数据目录为空时生效：改完文件后必须 `./scripts/docker-clean.sh`（删卷）再 `./scripts/docker-start.sh`，新密码才生效。仅 stop/start 不会改库里的密码。
- 8.4 默认 `caching_sha2_password`，非 SSL 连接必须带 `allowPublicKeyRetrieval=true`，否则首次认证报 `Public Key Retrieval is not allowed`。
- `root` 只用于本地开发；服务默认配置复用该账号（对应 `application.yml` 的默认值）。共享环境必须改用独立库用户。
- 数据在 named volume `claim-infra_claim-db-data`，`docker-stop.sh` 保留，`docker-clean.sh` 删除。

### 初始化脚本

`deploy/mysql/init/` 只读挂载到容器 `/docker-entrypoint-initdb.d`，MySQL 仅在数据目录为空时按文件名顺序执行：

| 文件 | 内容 |
| --- | --- |
| `01-claim-application-schema.sql` | 理赔申请五张业务表 |

- 库由 `MYSQL_DATABASE` 创建，脚本只建表。
- 数据目录已有数据时脚本不执行；改了 DDL 必须 `./scripts/docker-clean.sh` 删卷重建，否则改动不生效。
- 服务启动不建库建表，表缺失时直接报 SQL 错误，不会静默补建。

改密码（标准路径，会清空数据）：

```bash
# 修改 deploy/properties/mysql.properties 的 MYSQL_ROOT_PASSWORD
./scripts/docker-clean.sh && ./scripts/docker-start.sh
```

只想改密码又保留库里数据时，不进停止流程，直接改库并同步 `mysql.properties`：

```bash
docker compose -f deploy/docker-compose.yml exec -T claim-db \
  mysql -uroot -p"<旧密码>" -e "ALTER USER 'root'@'%' IDENTIFIED BY '<新密码>';"
```

两种方式都必须让 `mysql.properties` 与库内密码一致，否则健康检查会失败、容器变 unhealthy。

## Redis

```bash
redis-cli -h 127.0.0.1 -p 6379 -a '<REDIS_PASSWORD>' --no-auth-warning ping          # PONG
redis-cli -h 127.0.0.1 -p 6379 -a '<REDIS_PASSWORD>' --no-auth-warning -n 0 keys '*'
```

- 版本 7.4.11，AOF 开启（`appendonly yes`），共 16 个库。
- 密码取 `deploy/properties/redis.properties` 的 `REDIS_PASSWORD`，启动参数 `--requirepass` 生效。只绑定回环地址 `127.0.0.1`，局域网其他机器连不上，不要把它当成可共享的缓存服务。
- 数据在 `claim-infra_claim-redis-data`，`docker-stop.sh` 保留，`docker-clean.sh` 删除。

Spring Boot 3.x：

```yaml
spring:
  data:
    redis:
      host: 127.0.0.1
      port: 6379
      password: <REDIS_PASSWORD>
      database: 0
```

Spring Boot 2.x 的键名是 `spring.redis`。

## RocketMQ

先用 nameserver 地址初始化客户端，broker 地址由 namesrv 下发，**不要手工配置 broker 地址**。

```bash
# 查看集群与 broker 状态
docker exec claim-rocketmq-namesrv bash -c \
  'cd /home/rocketmq/rocketmq-5.3.2/bin && sh mqadmin clusterList -n 127.0.0.1:9876'
```

生产/消费示例：

```java
DefaultMQProducer producer = new DefaultMQProducer("claim-producer-group");
producer.setNamesrvAddr("127.0.0.1:9876");
producer.start();

Message msg = new Message("CLAIM_TOPIC", "tagA", "hello".getBytes(StandardCharsets.UTF_8));
producer.send(msg);
producer.shutdown();
```

```java
DefaultMQPushConsumer consumer = new DefaultMQPushConsumer("claim-consumer-group");
consumer.setNamesrvAddr("127.0.0.1:9876");
consumer.subscribe("CLAIM_TOPIC", "*");
consumer.registerMessageListener((MessageListenerConcurrently) (msgs, ctx) -> {
    // 处理消息
    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
});
consumer.start();
```

Spring Boot：

```yaml
rocketmq:
  name-server: 127.0.0.1:9876
  producer:
    group: claim-producer-group
```

- 版本 5.3.2，单 master（`DefaultCluster` / `broker-a`），异步刷盘。
- 端口：namesrv `9876`、broker `10911`、VIP 通道 `10909`（客户端自动使用 `listenPort - 2`）。
- Topic 默认自动创建（首次发送时）。需要显式创建或管理时：

```bash
docker exec claim-rocketmq-broker bash -c \
  'cd /home/rocketmq/rocketmq-5.3.2/bin && sh mqadmin updateTopic \
   -n claim-rocketmq-namesrv:9876 -c DefaultCluster -t CLAIM_TOPIC'
```

- **broker 地址**：broker 用 `broker.conf` 里的 `brokerIP1` 注册自己，客户端从 namesrv 拿到这个地址去连。当前配置为 `host.docker.internal`，宿主机侧解析到本机、容器侧解析到网关，两侧都能经发布端口 `10911` 回到 broker。该值不能配成 `0.0.0.0`、`127.0.0.1` 或容器内网 IP：前两个在容器内会指向自身，最后一个宿主机路由不到。
- 验证注册状态：`broker[broker-a, host.docker.internal:10911] boot success` 出现在 broker 日志，`mqadmin clusterList` 中 `ACTIVATED` 为 `true`。

## RocketMQ Dashboard

`http://127.0.0.1:8082`，登录账号取 `deploy/properties/rocketmq.properties` 的 `ROCKETMQ_DASHBOARD_USER` / `ROCKETMQ_DASHBOARD_PASSWORD`（仅本地开发）。页面可看集群、broker、topic、消费者组与消息查询。

登录是必填的。2.1.0 只在 `rocketmq.config.loginRequired=true` 时初始化账号存储（compose 中设 `ROCKETMQ_CONFIG_LOGINREQUIRED=true`）；为 `false` 时登录接口直接抛 `NullPointerException`（`fileBasedUserInfoStore is null`）。容器启动时由 `deploy/rocketmq/dashboard-entrypoint.sh` 把环境变量写成 `${rocketmq.config.dataPath}/users.properties`（角色为管理员），改账号需改 `rocketmq.properties` 后重建容器。

命令行取数据要先登录拿会话 Cookie。`-u` Basic Auth 不适用，服务端只认 session：

```bash
# 1. 取 CSRF token，同时写入 XSRF-TOKEN cookie
curl -s -c /tmp/rmq.jar http://127.0.0.1:8082/rocketmq-dashboard/csrf-token
# 2. 登录，token 从 cookie 中取
curl -s -b /tmp/rmq.jar -c /tmp/rmq.jar \
  -H 'Content-Type: application/json' \
  -H "X-XSRF-TOKEN: $(awk '/XSRF-TOKEN/{print $NF}' /tmp/rmq.jar)" \
  -d '{"username":"<ROCKETMQ_DASHBOARD_USER>","password":"<ROCKETMQ_DASHBOARD_PASSWORD>"}' \
  http://127.0.0.1:8082/login/login.do
# 3. 带会话查询
curl -s -b /tmp/rmq.jar http://127.0.0.1:8082/cluster/list.query
# brokerAddrs 应为 host.docker.internal:10911，brokerActive 为 true
```

dashboard 与 broker 都声明了 `extra_hosts: host.docker.internal:host-gateway`，否则 dashboard 拿到 `host.docker.internal:10911` 后无法解析，报 `RemotingConnectException`。

## 容器之间互访

应用服务若也加入 `claim-infra` 网络，用服务名而非 `127.0.0.1`：

| 目标 | 地址 |
| --- | --- |
| MySQL | `claim-db:3306` |
| Redis | `claim-redis:6379` |
| RocketMQ nameserver | `claim-rocketmq-namesrv:9876` |

服务名必须写全，不能用 `namesrv` 之类的缩写——compose 网络里不存在该名字，会落到外部 DNS 并返回不可用的地址。

## 排错

| 现象 | 原因与处理 |
| --- | --- |
| `Can't connect to MySQL server on ...:3306` | `claim-db` 未启动或不是 healthy；`docker compose ps` 确认，`docker compose logs claim-db` 看初始化日志 |
| `Access denied for user 'root'` | 密码不是 `mysql.properties` 当前值；改完需 `clean`（删卷）再 `start` 才生效 |
| 改了 `mysql.properties` 密码但仍是旧密码可用 | 未删卷重启，MySQL 沿用已初始化数据；用 `./scripts/docker-clean.sh` 再启动；或用库内 `ALTER USER` 改（见上文） |
| `env file ... not found` / `docker compose config` 报文件不存在 | `deploy/properties/` 下缺少对应 `<组件>.properties`；补齐后重试 |
| `Port is already allocated` | 宿主机端口被本机已有服务占用（3306 尤其常见，如本机自装 MySQL）。`lsof -nP -iTCP:<端口> -sTCP:LISTEN` 找到占用进程并停掉，不用改端口绕过 |
| 客户端连上 namesrv 但发消息超时 | 拿到的 broker 地址不可达；确认 `brokerIP1` 是本机可达地址，`mqadmin clusterList` 中 `ACTIVATED` 为 `true` |
| dashboard 登录报 500 / 日志 `NullPointerException ... fileBasedUserInfoStore is null` | 2.1.0 在 `loginRequired=false` 时登录接口空指针；确认 `ROCKETMQ_CONFIG_LOGINREQUIRED=true` 且 `rocketmq.properties` 里账号非空，然后重建容器 |
| dashboard 登录提示 `Bad username or password!` | 账号密码与 `rocketmq.properties` 不一致；改完文件需重建 dashboard 容器 |
| dashboard 接口返回 `302` 跳 `/#/login` | 未登录或会话过期；按上文先取 CSRF token 再登录，带上 Cookie 访问 |
| dashboard 能打开但集群列表为空 / 日志 `RemotingConnectException` | dashboard 解析不到 `host.docker.internal`；确认该服务有 `extra_hosts: host.docker.internal:host-gateway` 且已重建容器 |
| 主机名解析出 `198.18.x.x` | 该名字在 compose 网络中不存在，落到了外部 DNS 代理；改用完整服务名 |
| MySQL 报 `Public Key Retrieval is not allowed` | JDBC URL 缺 `allowPublicKeyRetrieval=true` |
| Redis 报 `NOAUTH Authentication required` | 未带密码；`redis-cli` 加 `-a`，Spring 配置 `spring.data.redis.password` |

## 相关文档

- 需求与验收：`spec/01-dev-infra/spec.md`
- 技术方案与决策：`spec/01-dev-infra/plan.md`
- 改动编排后同步更新本文件的连接参数。
