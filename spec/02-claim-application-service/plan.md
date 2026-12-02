# 理赔申请服务工程骨架与领域模型 —— 技术方案

plan_id: DSN-002
spec: ./spec.md
状态：accepted

## 结论

`services/claim-application-service` 为单体 Spring Boot 3.3.5 工程，根 POM 通过 `spring-boot-dependencies` BOM 管版本，子工程以根 POM 为 parent。四层包结构 `interfaces / usecase / domain / infrastructure`，基础包 `com.wangguangwu.claim.application`。五张表映射为两个聚合根 + 一个聚合内版本实体集合 + 一个独立关联：`ClaimApplication`（状态机，含 `ApplicationVersion` 与 `ClaimMaterial`）、`ClaimIssue`、`ClaimCaseRelation`。持久化用 MyBatis-Plus `BaseMapper`，仓储接口在 `domain`、实现在 `infrastructure`。库表由 MySQL 容器的初始化脚本建立，服务只消费既有表结构、不执行 DDL。

## 备选与否决

| 方案 | 结论 | 理由 |
| --- | --- | --- |
| Spring Boot 3.4.x | 否决 | 3.4 与 MyBatis-Plus 3.5.9 的 mybatis-spring 组合存在已知兼容噪音，选 3.3.5 稳定组合 |
| `mybatis-plus-boot-starter`（2.x starter） | 否决 | Boot 3 必须用 `mybatis-plus-spring-boot3-starter`，否则 `javax` 注解不生效 |
| JPA / Hibernate | 否决 | 架构文档要求 MyBatis-Plus；表字段与状态字段显式可控 |
| Flyway / Liquibase | 否决 | 只有一份 DDL、无增量演进需求；版本表与基线策略是纯负担 |
| 服务启动时自举建库建表 | 否决 | 服务不应持有 DDL 权限；容器初始化先于服务启动，且只在数据目录为空时执行一次，不必每次启动判断存在性 |
| `spring.sql.init.mode` + classpath `schema.sql` | 否决 | 初始化时机在数据源之后，且语义是「每次启动都跑」，与服务无关的库表管理混在一起 |
| 每张表一个 SQL 文件 | 否决 | 五份文件与一份 DDL 的语义差异只有文件名，维护成本更高 |
| MapStruct 生成转换器 | 采纳 | 转换是纯字段搬运，手写字段多且随表字段漂移；MapStruct 编译期生成、无反射。与 Lombok 并用须把 `lombok-mapstruct-binding` 放在两条处理器之间 |
| 富领域模型把 MyBatis 实体当聚合 | 否决 | 领域层会绑死 ORM 注解，违反 R3 依赖方向 |
| `ClaimMaterial` 独立聚合 | 否决 | 材料与版本同批次同生命周期，拆开会多一个跨聚合一致性事务 |
| `material_type` 建枚举 | 否决 | 取值由租户协议决定，服务不掌握全集；建枚举等于凭空造业务词表 |
| 领域层直接返回 `Map<String,Object>` 作为快照 | 否决 | 快照是不透明报文，用 `ApplicationSnapshot` 记录包装，避免领域层散落 JSON 处理 |
| RocketMQ 直发（无 Outbox）长期保留 | 部分否决 | 本期接受为过渡实现，Outbox 明确归 REQ-003，见「已知偏差」 |
| 消费者幂等落 `claim_event_consume` 表 | 推迟 | 该表不在本期 DDL 内，本期用 Redis SETNX；表方案随 REQ-003 落地 |
| 乐观锁 `version` 列 | 否决 | DDL 无人给定的 version 列；改用「批次号 + 状态」条件更新实现批次隔离 |
| JWT / 网关验签 | 否决 | 归网关需求；本期只信任 `X-Tenant-Code` 请求头 |
| Lombok 由类路径自动发现 | 否决 | JDK 23 起 javac 默认不执行注解处理器，必须用 `annotationProcessorPaths` 显式声明，否则 `@Data` 静默失效 |
| 受理结果用 if-else 按类型分支 | 否决 | 结果类型会随影像、补充校验增长；改为策略接口 + 模板方法，新增类型只加一个类 |

## 版本表

| 依赖 | 版本 | 说明 |
| --- | --- | --- |
| Java | 17 | 根 POM `java.version` |
| Spring Boot | 3.3.5 | `spring-boot-dependencies` BOM 以 `import` 方式引入根 POM |
| mybatis-plus-spring-boot3-starter | 3.5.9 | 版本在根 POM `dependencyManagement` 锁定 |
| rocketmq-spring-boot-starter | 2.3.2 | 提供 `RocketMQTemplate` 与 `@RocketMQMessageListener` |
| spring-boot-starter-aop | Boot BOM 管理 | 承载 `@LogExecution` 切面 |
| mysql-connector-j | Boot BOM 管理 | 运行期依赖 |
| MapStruct | 1.6.3 | `mapstruct` + `mapstruct-processor`，与 `lombok-mapstruct-binding` 0.2.0 一并进 `annotationProcessorPaths` |
| Lombok | 1.18.34 | `@Data` / `@Slf4j` / `@RequiredArgsConstructor`；在根 POM `annotationProcessorPaths` 声明，兼容 JDK 23 |

## 模块结构

```
claim-integration-platform
├── foundation
│   ├── foundation-common   纯 JDK：ApiResponse、ErrorCode 契约、CommonErrorCode、BusinessException
│   └── foundation-web      Spring MVC：GlobalExceptionHandler + 自动配置（AutoConfiguration.imports）
└── services/claim-application-service
```

依赖规则：`foundation-common` 不含框架依赖，四层都可引用；`foundation-web` 只由服务工程引入以触发自动配置，业务代码不直接 import 其包，也不自行实现兜底异常处理。

## 包结构

当前只有 `domain`（全量）、`infrastructure.dataobject`、`infrastructure.mapper` 三类代码。其余目录（`usecase.*`、`interfaces.rest`、`infrastructure` 下的 aspect / cache / converter / mq / repository）已建空目录并以 `.gitkeep` 占位，**只有目录、没有类**；`usecase.support` 与 `infrastructure.support` 在阶段二随实现创建，按 `tasks.md` 在开发阶段填。包名与依赖方向不得变更。Mapper 用 `@Mapper` 注解注册，不额外建 `@MapperScan` 配置类。

```
com.wangguangwu.claim.application
├── ClaimApplicationServiceApplication
├── interfaces.rest            服务错误码、领域异常 advice、控制器与请求/响应 DTO
├── usecase                    应用层：用例编排
│   ├── command                入参命令对象（含结果命令的 sealed 层次）
│   ├── dto                    出参视图
│   ├── port                   出站端口（缓存、幂等、事件发布）
│   ├── service                签收、查询、结果分派
│   │   └── result             结果回写策略：模板基类 + 保单/影像两个实现
│   └── support                视图装配器（ClaimViewAssembler）
├── domain                     领域层：不依赖框架
│   ├── model.application      ClaimApplication 聚合根、状态枚举、值对象
│   ├── model.version          ApplicationVersion、ApplicationSnapshot
│   ├── model.material         ClaimMaterial
│   ├── model.issue            ClaimIssue、IssueStatus
│   ├── model.casefile         ClaimCaseRelation
│   ├── event                  ApplicationSignedEvent
│   ├── exception              领域异常
│   └── repository             仓储接口、SignNoGenerator 端口
└── infrastructure
    ├── aspect                 @LogExecution 注解与执行日志切面
    ├── dataobject             数据对象（DO）
    ├── mapper                 BaseMapper
    ├── converter              DO↔领域对象
    ├── repository             仓储实现
    ├── cache                  Redis 缓存、幂等键
    ├── mq                     发布器、监听器、消息体
    └── support                编号生成器等无状态支撑实现
```

包名不用 `do`：`do` 是 Java 关键字，不能作标识符，故落地为 `dataobject`，类名保留 `DO` 后缀。

## 表与聚合映射

| 表 | 归属 | 写入时机 |
| --- | --- | --- |
| `claim_application` | `ClaimApplication` 聚合根 | 签收、受理结果回写 |
| `claim_application_version` | `ClaimApplication` 聚合内的版本实体 | 签收、问题件重受理 |
| `claim_material` | `ClaimApplication` 聚合内 `ApplicationVersion` 的实体 | 与版本同事务写入 |
| `claim_issue` | `ClaimIssue` 聚合根 | 本期只建模型与仓储，不开放写入口 |
| `claim_case_relation` | `ClaimCaseRelation` 聚合根 | 本期只建模型与仓储，不开放写入口 |

## 状态机

主状态 `ApplicationStatus`：`PROCESSING`、`ISSUE_PENDING`、`ACCEPTED`、`REJECTED`、`SUBMITTED`、`CASE_CREATED`。

| 起点 | 事件 | 终点 |
| --- | --- | --- |
| — | 签收 | `PROCESSING` |
| `PROCESSING` | 保单、影像均终态且均成功 | `ACCEPTED` |
| `PROCESSING` | 任一终态为失败 | `REJECTED` |
| `PROCESSING` | 审核发起问题件 | `ISSUE_PENDING` |
| `ACCEPTED` | 审核发起问题件 | `ISSUE_PENDING` |
| `SUBMITTED` | 审核发起问题件 | `ISSUE_PENDING` |
| `ISSUE_PENDING` | 租户重提并开新批次 | `PROCESSING` |
| `ACCEPTED` | 提交审核 | `SUBMITTED` |
| `SUBMITTED` | 案件创建成功 | `CASE_CREATED` |

其余转换一律抛 `IllegalStateTransitionException`。本期实现签收、结果回写、重受理三条；`SUBMITTED`、`CASE_CREATED` 只落枚举与转换能力，无触发入口。

结果回写只在主状态为 `PROCESSING` 时推进；问题件挂起后的同批次迟到结果丢弃并返回 `false`，子状态已终态的重复结果仍抛异常。

子状态：

| 枚举 | 取值 | 终态判定 |
| --- | --- | --- |
| `PolicyStatus` | `PENDING`、`PASSED`、`FAILED` | `PASSED`/`FAILED` |
| `ImageStatus` | `PENDING`、`COMPLETED`、`FAILED` | `COMPLETED`/`FAILED` |
| `AcceptanceStatus` | `PENDING`、`ACCEPTED`、`REJECTED` | 三者皆非终态 |
| `AuditSubmitStatus` | `PENDING`、`SUBMITTED`、`FAILED` | 三者皆非终态 |
| `IssueStatus` | `OPEN`、`RESOLVED`、`CLOSED` | `RESOLVED`/`CLOSED` |

## 接口契约

### POST /api/v1/claim-applications

请求头 `X-Tenant-Code: T001`（必填，≤64 字符）。

```json
{
  "tenantBizNo": "B20261202001",
  "applicationData": { "policyNo": "P123", "claimAmount": 1000 },
  "materials": [{ "materialType": "INVOICE", "materialUrl": "https://oss/a.jpg" }]
}
```

`applicationData` 原样序列化进 `application_data`；`materials` 可为空数组。成功返回 201：

```json
{
  "code": "OK",
  "message": "success",
  "data": {
    "signNo": "SN202612020001ABCD",
    "processBatchNo": "PB202612020001",
    "versionNo": 1,
    "status": "PROCESSING",
    "policyStatus": "PENDING",
    "imageStatus": "PENDING",
    "acceptanceStatus": "PENDING",
    "auditSubmitStatus": "PENDING",
    "duplicate": false,
    "createdAt": "2026-12-02T16:57:14"
  }
}
```

重复提交返回 200，`duplicate=true`，其余字段取首次记录。

### GET /api/v1/claim-applications/{signNo}

请求头 `X-Tenant-Code` 必填。返回申请当前状态、当前版本号与当前批次材料列表；租户不匹配返回 404。

## 设计模式与拆分

| 位置 | 模式 | 解决什么 |
| --- | --- | --- |
| `usecase/service/result` | 模板方法 + 策略 | 受理结果回写流程（加载聚合、记录原状态、条件更新、失效缓存）固定在基类；保单与影像只实现「如何推进聚合」，新增结果类型只加一个实现类 |
| `HandleClaimResultUseCase` | 注册表分派 | 构造时用 Stream 把 `List<ResultApplyHandler>` 收成 `Map<ResultType, Handler>`，取代 `if (type == POLICY)` 分支 |
| `ClaimResultCommand` | sealed 层次 | 结果命令只有保单、影像两种，编译期穷尽，扩展点显式 |
| `SignApplicationUseCase` / `ClaimSignWriter` | 职责拆分 | 前者做幂等查询与冲突重试（无事务），后者只做事务内写入，避免自调用绕过代理 |
| `ClaimViewAssembler` | 装配器 | 聚合 + 版本 + 材料 → 对外视图，controller 不碰领域对象 |
| `@LogExecution` + `LoggingAspect` | 注解 + 切面 | 用例方法的耗时、参数、结果统一记录，业务方法不写日志样板 |

## 关键决策

- **依赖方向**：`domain` 不出现框架注解。聚合根 `ClaimApplication` 为普通类，`SignNo`/`TenantId`/`ProcessBatchNo` 用 record 承载校验。
- **库表初始化**：`deploy/mysql/init/` 以只读方式挂到容器 `/docker-entrypoint-initdb.d`，MySQL 在数据目录为空时按文件名顺序执行脚本；库由 `MYSQL_DATABASE` 创建，脚本只建表。
- **服务不碰 DDL**：服务启动不做存在性判断、不建库建表，表缺失时直接由 SQL 报错暴露；应用不持有 DDL 权限。
- **脚本生效边界**：初始化脚本只在数据目录为空时执行一次，改 DDL 后必须 `docker-clean.sh` 删卷重建；这是「初始化」而非「迁移」，增量变更走新需求另议。
- **批次隔离**：`updateResult` 的 `WHERE` 带 `sign_no`、`tenant_code`、`current_process_batch_no`，并校验目标字段仍为 `PENDING`；影响 0 行返回 `false`，调用方只记日志。主状态不是 `PROCESSING` 时同样丢弃迟到结果，避免问题件挂起后被旧结果改写。
- **租户过滤**：`claim_application` 的查询与更新带 `tenant_code`；子表无该列，先用 `sign_no` 读取主表校验租户，再访问版本、材料、问题件与案件关联。
- **条件更新而非乐观锁**：DDL 无 version 列，用批次号与状态前置条件实现「旧批次结果不得推进新批次」。
- **签收幂等**：先按 `(tenant_code, tenant_biz_no)` 查，命中直接返回；插入捕获 `DuplicateKeyException` 后重查，取不到再重试签收号生成（最多 3 次），仍失败抛 409。
- **签收号生成**：`SN` + `yyyyMMddHHmmss` + 6 位随机数字，长度 22，落在 `VARCHAR(64)`；生成器为 `domain.repository.SignNoGenerator` 端口，实现放 `infrastructure`。
- **事务边界**：签收、受理结果回写各自一个 `@Transactional` 方法，覆盖「主表 + 版本 + 材料」（同属 `ClaimApplication` 聚合）与「主表条件更新 + 缓存删除」。MQ 发送在 `afterCommit` 回调里，不占事务。
- **缓存策略**：`QueryApplicationUseCase` 读缓存 → 未命中查库 → 回填；签收与结果回写成功后 `evict`。缓存读写包在 try/catch 内，异常只记 WARN。
- **消费幂等**：`RedisIdempotencyStore.tryAcquire` 用 `SET key 1 NX EX 86400`，返回 `false` 即重复。
- **消息体**：`ApplicationSignedEvent` 在领域层定义，`infrastructure.mq` 转成 `ApplicationSignedMessage` 发送；入站 `PolicyResultMessage` 解析后转 `PolicyResultCommand`，领域层不识别 MQ 类型。
- **统一响应与异常**：`foundation-common` 提供 `ApiResponse<T>`、`ErrorCode` 契约与 `BusinessException`；`foundation-web` 经自动配置注册通用异常处理（400、500 兜底），服务的 404、409 由 `ClaimErrorCode` 与 `ClaimExceptionHandler` 声明。
- **端口 8083**：避开 gateway（8080）与 RocketMQ dashboard（8082）。
- **测试**：只写不依赖 Spring 上下文的单元测试（聚合状态机、DDL 解析），保证任意机器 `mvn test` 可跑；端到端验证手工对本地 compose 执行。

## 已知偏差与后续归属

| 偏差 | 现状 | 归属 |
| --- | --- | --- |
| 签收事件在事务提交后直发，无 Outbox | 发送失败只记日志，可能丢消息 | REQ-003 引入 `claim_outbox` + 投递程序 |
| 消费幂等用 Redis，未落 `claim_event_consume` 表 | TTL 24 小时，过期后重复消息可能二次执行；业务侧仍有批次与状态条件兜底 | REQ-003 建表并替换端口实现 |
| `claim_issue`、`claim_case_relation` 只有模型与仓储 | 无写入口 | 问题件与审核提交需求 |
| `applicationData` 只做非空校验 | 不校验 JSON 结构、业务字段；JSON 合法性在阶段二用例解析时校验 | 租户协议适配需求 |

## 受影响文件

| 文件 | 用途 |
| --- | --- |
| `pom.xml` | 引入 Boot BOM、依赖版本、`<modules>`、Boot 插件 |
| `services/claim-application-service/pom.xml` | 子工程依赖与打包 |
| `foundation/foundation-common/**` | 响应体、错误码契约、业务异常 |
| `foundation/foundation-web/**` | 统一异常处理与自动配置 |
| `services/claim-application-service/src/main/resources/application.yml` | 端口、数据源、Redis、RocketMQ |
| `deploy/mysql/init/01-claim-application-schema.sql` | 建表语句原样保存，容器初始化时执行 |
| `deploy/docker-compose.yml` | MySQL 挂载初始化脚本目录 |
| `services/claim-application-service/src/main/java/**` | 四层代码；阶段一为架构与模型，阶段二为业务实现 |
| `services/claim-application-service/src/test/java/**` | 领域与 DDL 解析单测（阶段二） |
| `spec/02-claim-application-service/` | 需求、方案、任务 |
| `spec/shared/GLOBAL.md` | 阶段边界与已确定项回填 |
| `AGENTS.md` | 路由表指向新子工程 |

## 回滚方案

- 代码：删除 `services/claim-application-service/` 与根 POM 的 `<modules>`、BOM 段。
- 数据：`DROP DATABASE claim_db`，或 `./scripts/docker-clean.sh` 清卷重建。
- 配置：`application.yml` 删除即回到无业务服务状态。
