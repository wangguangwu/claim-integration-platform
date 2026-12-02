# 理赔申请服务工程骨架与领域模型

spec_id: REQ-002
状态：accepted
优先级：核心业务服务首个工程
对应分支：02-claim-application-service
上游依据：`docs/arch/claim-application-service.md`

## 目标

建立 `services/claim-application-service` 的架构骨架：DDD 四层包结构、五张业务表的持久化实体与领域模型、MyBatis-Plus Mapper。建表语句作为 MySQL 容器的初始化脚本，容器首次启动即建好库表；服务自身不读写 DDL、不建库建表。

本期只交付架构与模型，不写业务实现（应用服务、仓储实现、REST、Redis、MQ 落地、测试）。业务实现按 `tasks.md` 阶段二的任务编号续做，架构层不再变更。

## 背景与约束

- 架构文档已确定数据模型、状态字段、批次隔离、多租户隔离；本需求把文档落成代码，不重新设计。
- 五张业务表的建表语句由人给定（见附录），原样保存为资源文件，不在代码里重写 DDL。
- 本期不实现完整受理编排（多服务并行协调、审核提交、问题件闭环），只落骨架与领域模型。
- 仓库当前只有根 POM 与基础设施编排，`services/claim-application-service/` 为空目录。

## 业务规则

R1：需求目录 `spec/02-claim-application-service/` 与分支 `02-claim-application-service`、编号 `REQ-002` 一一对应，改动只在该分支。

R2：技术栈锁定，不得替换：Java 17、Spring Boot 3.3.5、MyBatis-Plus 3.5.9（`mybatis-plus-spring-boot3-starter`）、`rocketmq-spring-boot-starter` 2.3.2、`spring-boot-starter-data-redis`、`mysql-connector-j`（版本由 Boot BOM 管理）、Lombok 1.18.34、MapStruct 1.6.3。不引入 Spring Cloud、Flyway、Liquibase。DO、消息体、DTO 一律用 Lombok 生成访问器，不手写 `get` / `set`；领域模型不依赖 Lombok，行为显式书写。DO↔领域对象、消息体↔领域对象的转换一律用 MapStruct，禁止手写逐字段赋值。注解处理器必须在根 POM `annotationProcessorPaths` 声明（JDK 23 起 javac 默认不执行处理器），顺序为 lombok → lombok-mapstruct-binding → mapstruct-processor。

R3：目标包结构为四层，依赖方向单向：`interfaces` → `usecase` → `domain`，`infrastructure` 依赖 `domain` 与 `usecase` 的端口。`domain` 包只依赖 JDK 与自身，不得出现 Spring、MyBatis、Jackson、RocketMQ 的 import。应用层包名用 `usecase`（不用 `app`：语义上是用例编排，且避免与 `application` 前缀混淆）。阶段一只落 `domain` 与 `infrastructure` 下的 `dataobject` / `mapper`，其余包建空目录并以 `.gitkeep` 占位，不写代码；`usecase.support` 与 `infrastructure.support` 随阶段二实现创建。

公共响应体 `ApiResponse`、错误码契约 `ErrorCode`、业务异常 `BusinessException` 放在 `foundation-common`（只依赖 JDK），四层都可引用；统一异常处理放在 `foundation-web`，由自动配置注册，业务代码不得出现 `@RestControllerAdvice` 兜底实现。

R4：聚合边界固定：`ClaimApplication` 是状态唯一写入口；`ApplicationVersion` 与其同批次的 `ClaimMaterial` 位于 `ClaimApplication` 聚合内，同生共死、一起写入，签收事务只改这一个聚合根；`ClaimIssue`、`ClaimCaseRelation` 为独立聚合。

R5：状态机固定，转换表见 `plan.md`。非法转换抛领域异常（映射 HTTP 409）；`process_batch_no` 与当前批次不一致，或主状态不是 `PROCESSING` 时的迟到处理结果直接丢弃，返回 `false`，不抛异常、不落库；子状态已终态的重复结果仍抛领域异常。处理结果只接受终态值，收到 `PENDING` 视为非法报文，丢弃并返回 `false`。

R6：库表由 MySQL 容器初始化，不由服务初始化：`deploy/mysql/init/` 挂载到 `/docker-entrypoint-initdb.d`，数据目录为空时按文件名顺序执行；库由 `MYSQL_DATABASE` 创建，脚本只建表。数据目录已有数据时脚本不执行，容器与服务都不做增量迁移。

R7：DDL 唯一来源为 `deploy/mysql/init/01-claim-application-schema.sql`，内容与附录逐字一致。表结构变更必须改该文件并走新需求，运行时不执行任何 ALTER；脚本改动后必须 `docker-clean.sh` 删卷重建才生效。

R8：Redis 只承担查询缓存：key `claim:application:{tenantCode}:{signNo}`，TTL 600 秒，读时回填，签收与受理结果变更后删除。Redis 不可用时降级为直连数据库并记 WARN，不得因此返回业务错误。

R9：RocketMQ 消息契约固定：出站 topic `claim-application-signed`，入站 topic `claim-policy-result` 与 `claim-image-result`，消费组分别为 `claim-application-service-policy` 与 `claim-application-service-image`（同一消费组不得订阅不同 topic）。消息体为 JSON，字段含 `eventId`、`tenantCode`、`signNo`、`processBatchNo`、`occurredAt`。签收事件在本地事务提交后发送；发送失败只记 ERROR，不回滚签收。Outbox 投递归 REQ-003，本期不实现。

R10：消费幂等以 `eventId` 为键，Redis `claim:idem:{eventId}` SETNX，TTL 24 小时；键已存在视为重复投递，直接确认消费、不重复执行业务。

R11：对外接口两个，前缀 `/api/v1/claim-applications`：`POST` 签收、`GET /{signNo}` 查询。响应统一为 `{code, message, data}`。租户从请求头 `X-Tenant-Code` 读取（生产由网关注入，本期直连同样必填）。

R12：签收幂等以 `(tenant_code, tenant_biz_no)` 唯一索引为准：重复提交返回首次签收结果且 `duplicate=true`；并发插入触发唯一键冲突时重新查询并返回原记录，不报错、不产生第二条申请。

R13：所有更新语句带 `sign_no` 与 `current_process_batch_no` 条件；影响行数为 0 视为批次已失效，返回 `false`，不抛异常。

R14：服务端口 8083。数据库、Redis、RocketMQ 连接参数默认值对应 `deploy/docker-compose.yml`，全部可由环境变量覆盖。

R15：多租户隔离：`claim_application` 的查询与更新必须同时带 `tenant_code`；`claim_application_version`、`claim_material`、`claim_issue`、`claim_case_relation` 无 `tenant_code` 列，通过全局唯一 `sign_no` 定位，访问前先按租户校验 `claim_application`；缓存 key 与 MQ 消息体都带租户编码。

R16：编码规范按 `spec/shared/GLOBAL.md`「编码规范」C1~C5 执行：类与方法有 Javadoc 且类注释标 `@author wangguangwu`；可替换行为用策略 + 模板方法，横切关注点用注解与切面。

## 边界条件

| 场景 | 期望行为 |
| --- | --- |
| 数据目录为空，初始化脚本执行 | 建库建表一次完成；日志出现 `running /docker-entrypoint-initdb.d/01-claim-application-schema.sql` |
| 数据目录已有数据 | 初始化脚本不执行，已有表与数据不变 |
| 初始化脚本语法错误 | MySQL 容器启动失败，日志指向出错语句；服务因连不上库启动失败 |
| 表缺失但容器已初始化过 | 服务启动不失败（数据源懒加载），首个访问表的请求报 SQL 错误；不补建、不静默 |
| 重复提交同一 `tenant_biz_no` | 返回首次 `signNo`、`duplicate=true`，库内仍一条记录 |
| 两请求并发提交同一 `tenant_biz_no` | 一个成功、一个按唯一键冲突走重新查询，均返回同一 `signNo` |
| 处理结果的 `process_batch_no` 与当前批次不一致 | 丢弃并返回 `false`；当前批次状态不变 |
| 处理结果携带 `PENDING` | 视为非法报文，丢弃并返回 `false`，不刷新 `updated_at` |
| 问题件挂起后，同批次迟到处理结果到达 | 主状态非 `PROCESSING`，结果丢弃并返回 `false`；子状态已终态的重复结果仍抛 409 |
| 保单失败后影像再回传成功 | 整体受理结果保持 `REJECTED`，不回退为 `ACCEPTED` |
| 对已终态申请重复应用同一结果 | 抛领域异常（409），不静默覆盖 |
| Redis 不可用 | 查询直接读库并返回 200；写路径不因缓存失败回滚 |
| RocketMQ 不可用 | 签收仍成功返回 201；日志 ERROR 记录发送失败，不重试 |
| 同一 `eventId` 重复投递 | 第二次直接确认，业务状态不变 |
| 请求头缺失 `X-Tenant-Code` | 400，`code=PARAM_INVALID` |
| 查询他人租户的签收号 | 404，不返回 403、不泄露存在性 |

## 验收用例

阶段一验收 TC-002-01、TC-002-02、TC-002-03（容器初始化建表）、TC-002-15（状态守卫补丁）与 `mvn compile` 通过；其余用例随阶段二实现逐条关闭。

| 用例 | 判定方式 |
| --- | --- |
| TC-002-01 | `docker-clean.sh` 清卷后 `docker-start.sh`，`claim-db` 日志出现 `running /docker-entrypoint-initdb.d/01-claim-application-schema.sql`，`information_schema.tables` 查到 5 张表 |
| TC-002-02 | 已有数据的库再次启动，初始化脚本不执行，表数量与列结构不变 |
| TC-002-03 | 库表不存在时服务仍可启动（数据源懒加载），首个查询报 SQL 错误；服务不自行建库建表 |
| TC-002-04 | `POST /api/v1/claim-applications` 返回 201，库内 `claim_application`、`claim_application_version`、`claim_material` 各一条 |
| TC-002-05 | 相同 `tenantBizNo` 再发一次，返回同一 `signNo` 且 `duplicate=true`，三张表记录数不变 |
| TC-002-06 | `GET /api/v1/claim-applications/{signNo}` 返回的状态、版本号、材料列表与库内一致 |
| TC-002-07 | 查询携带其他租户头，返回 404 |
| TC-002-08 | 向 `claim-policy-result` 发送 `PASSED` 结果，库内 `policy_status=PASSED`；再发影像 `COMPLETED`，`acceptance_status=ACCEPTED`、`status=ACCEPTED` |
| TC-002-09 | 用过期 `processBatchNo` 发送结果，返回消费成功但库内状态不变 |
| TC-002-10 | 同一 `eventId` 连发两次，第二次不改变 `updated_at` |
| TC-002-11 | 停掉 Redis 容器后查询接口仍返回 200，日志 WARN 记录降级 |
| TC-002-12 | `mvn -q test` 全绿；`mvn -q package` 产出可执行 jar；jar 启动后 `POST`/`GET` 均按契约返回 |
| TC-002-13 | 签收后 `mqadmin queryMsgByKey -t claim-application-signed -k {signNo}` 能查到消息 |
| TC-002-14 | 全部类含 `@author wangguangwu`；`HandleClaimResultUseCase` 无结果类型分支，新增结果类型只需新增一个策略实现 |
| TC-002-15 | 申请处于 `ISSUE_PENDING` 时投递同批次保单/影像终态结果，主状态仍为 `ISSUE_PENDING` 且 `updated_at` 不变；子状态已终态的重复结果返回 409；投递 `PENDING` 结果返回 `false` 且不刷新 `updated_at` |

## 本期范围

### 阶段一：架构骨架（已交付）

1. 根 POM 纳入子工程；`services/claim-application-service/pom.xml` 依赖基线。
2. 包结构定版与依赖方向约束；`foundation-common` / `foundation-web` 基础组件与服务侧接入。
3. 五张表的数据对象（`XxxDO`）与五个 `BaseMapper`，Mapper 用 `@Mapper` 注册。
4. 领域模型：`ClaimApplication` 聚合、`ApplicationVersion` / `ClaimMaterial` / `ClaimIssue` / `ClaimCaseRelation`、值对象、五个状态枚举、四个仓储接口与两个编号生成端口。
5. `deploy/mysql/init/01-claim-application-schema.sql` 原样保存建表语句，由 MySQL 容器初始化执行。
6. 配置基线：数据源、Redis、RocketMQ，全部走环境变量。
7. REQ-002 三份文档。

阶段一**不含** `usecase`、`interfaces` 两层与 `infrastructure` 下的 cache / mq / converter / repository / aspect。这些属于开发阶段，按 `tasks.md` 的 TASK-002-04 起续做；在对应任务启动前不得提前落代码。

### 阶段二：业务实现（未开始）

按 `tasks.md` 的 TASK-002-04 起续做，顺序即编号顺序：

1. 应用层契约与实现：命令、视图 DTO、三个出站端口、签收/查询/结果分派三个用例类（`SignApplicationUseCase`、`QueryApplicationUseCase`、`HandleClaimResultUseCase`）。
2. 持久化实现：DO↔领域转换器、四个仓储实现（更新语句带租户与批次条件）。
3. REST 接口与错误码、领域异常 advice。
4. Redis 查询缓存与消费幂等键。
5. RocketMQ 签收事件发布与保单结果、影像结果消费。
6. 领域模型单元测试、端到端验收。

### 不做

1. Outbox 投递、`claim_outbox` / `claim_event_consume` 两张技术表（归 REQ-003 受理编排）。
2. 影像结果、审核提交、问题件、案件关联的接口与消费（本需求只到保单与影像两类结果回写）。
3. 网关工程、前端、鉴权验签（网关归独立需求）。
4. 分布式锁、限流、灰度、监控指标。
5. 数据库版本迁移工具与增量脚本。

## 附录：建表语句（原样保存为 `deploy/mysql/init/01-claim-application-schema.sql`）

```sql
-- ============================================================
-- 理赔申请系统
-- Database: MySQL 8.0
-- Engine: InnoDB
-- Charset: utf8mb4
-- ============================================================


-- 1. 理赔申请主表
CREATE TABLE `claim_application` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '全平台唯一签收号',
    `tenant_code` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '租户编码',
    `tenant_biz_no` VARCHAR(128) COLLATE utf8mb4_bin NOT NULL COMMENT '租户外部申请号',

    `current_process_batch_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '当前受理批次号',

    `policy_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '保单校验状态',
    `image_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '影像处理状态',
    `acceptance_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '当前批次整体受理结果',
    `audit_submit_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '审核提交状态',
    `status` VARCHAR(32) NOT NULL DEFAULT 'PROCESSING' COMMENT '申请生命周期主状态',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_sign_no` (`sign_no`),
    UNIQUE KEY `uk_tenant_biz_no` (`tenant_code`, `tenant_biz_no`),

    KEY `idx_tenant_status` (`tenant_code`, `status`),
    KEY `idx_created_at` (`created_at`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请主表';


-- 2. 理赔申请版本表
CREATE TABLE `claim_application_version` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',
    `process_batch_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '受理批次号',
    `version_no` INT UNSIGNED NOT NULL COMMENT '申请版本号',

    `application_data` JSON NOT NULL COMMENT '完整申请数据快照',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_sign_batch` (`sign_no`, `process_batch_no`),
    UNIQUE KEY `uk_sign_version` (`sign_no`, `version_no`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请版本表';


-- 3. 理赔申请材料表
CREATE TABLE `claim_material` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',
    `process_batch_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '受理批次号',

    `material_type` VARCHAR(64) NOT NULL COMMENT '材料类型',
    `material_url` VARCHAR(1024) NOT NULL COMMENT '材料存储地址',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (`id`),

    KEY `idx_sign_batch` (`sign_no`, `process_batch_no`),
    KEY `idx_sign_batch_type` (`sign_no`, `process_batch_no`, `material_type`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请材料表';


-- 4. 理赔问题件表
CREATE TABLE `claim_issue` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `issue_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '全局唯一问题件编号',
    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',

    `issue_status` VARCHAR(32) NOT NULL DEFAULT 'OPEN' COMMENT '问题件状态',
    `issue_data` JSON NOT NULL COMMENT '问题件详细信息',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_issue_no` (`issue_no`),
    KEY `idx_sign_no` (`sign_no`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔问题件表';


-- 5. 理赔申请与案件关联表
CREATE TABLE `claim_case_relation` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',
    `case_id` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '内部审核案件编号',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_case_id` (`case_id`),
    KEY `idx_sign_no` (`sign_no`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请与案件关联表';
```
