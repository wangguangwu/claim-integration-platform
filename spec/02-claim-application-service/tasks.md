# 理赔申请服务工程骨架与领域模型 —— 任务清单

spec: ./spec.md
plan: ./plan.md

交付分两阶段：阶段一只落架构与模型，阶段二补业务实现。阶段一的架构层在阶段二不得重排，只允许新增实现类挂到既有接口上。

## 阶段一：架构骨架（已完成）

### TASK-002-01 建立子工程与依赖基线 ✅

上游：REQ-002 / DSN-002
依赖：无
允许改动范围：`pom.xml`、`services/claim-application-service/pom.xml`
内容：根 POM 引入 `spring-boot-dependencies:3.3.5` BOM、锁定 mybatis-plus 3.5.9 与 rocketmq-spring 2.3.2、增加 `<modules>` 与 `spring-boot-maven-plugin`；子工程以根 POM 为 parent，声明 web/validation/data-redis/mybatis-plus/mysql/rocketmq/test 依赖。
验收：`mvn -q package` 通过

### TASK-002-02 配置与启动类 ✅

上游：REQ-002 / DSN-002
依赖：TASK-002-01
允许改动范围：`ClaimApplicationServiceApplication.java`、`src/main/resources/application.yml`
内容：启动类、端口 8083、数据源/Redis/RocketMQ 配置，全部走环境变量并带 compose 对应默认值。
验收：jar 可启动至 `Started ClaimApplicationServiceApplication`

### TASK-002-03 基础组件 foundation ✅

上游：REQ-002 / DSN-002
依赖：TASK-002-02
允许改动范围：`pom.xml`、`foundation/**`、`services/claim-application-service/pom.xml`、`domain/exception/`
内容：新建 `foundation-common`（`ApiResponse`、`ErrorCode` 接口、`CommonErrorCode`、`BusinessException`，纯 JDK 无框架依赖）与 `foundation-web`（`GlobalExceptionHandler` + `AutoConfiguration.imports`，服务引入依赖即生效）；服务侧只保留领域异常 `IllegalStateTransitionException`，错误码与异常 advice 归 TASK-002-10。
验收：`mvn compile` 通过；以 `--debug` 启动可见 `FoundationWebAutoConfiguration matched`，且 `GlobalExceptionHandler` 为 Bean

### TASK-002-04 领域模型 ✅

上游：REQ-002 / DSN-002
依赖：TASK-002-03
允许改动范围：`domain/model/**`、`domain/event/`、`domain/repository/`
内容：`ClaimApplication` 聚合（`sign` / `restore` / `applyPolicyResult` / `applyImageResult` / `markIssuePending` / `reopen` / `markSubmitted` / `markCaseCreated` / `evaluateAcceptance`）、`ApplicationVersion` + `ApplicationSnapshot` + `ClaimMaterial`、`ClaimIssue`、`ClaimCaseRelation`、五个状态枚举、`SignNo`/`TenantId`/`ProcessBatchNo` 值对象、四个仓储接口、`SignNoGenerator` 与 `ProcessBatchNoGenerator` 端口、`ApplicationSignedEvent`。
验收：`mvn compile` 通过；`domain` 包无 Spring / MyBatis / Jackson / RocketMQ import

### TASK-002-05 持久化骨架 ✅

上游：REQ-002 / DSN-002
依赖：TASK-002-04
允许改动范围：`infrastructure/dataobject/**`、`infrastructure/mapper/**`
内容：5 个 DO（`@TableName` / `@TableId`，`@Data` 生成访问器）、5 个 `BaseMapper`，用 `@Mapper` 注解注册，不建 `@MapperScan` 配置类。
验收：`mvn compile` 通过；启动后五个 Mapper 均为 Spring Bean

### TASK-002-06 建表脚本与容器初始化 ✅

上游：REQ-002 / DSN-002
依赖：TASK-002-02
允许改动范围：`deploy/mysql/init/**`、`deploy/docker-compose.yml`
内容：DDL 原样保存为 `01-claim-application-schema.sql`，只读挂载到 `claim-db` 的 `/docker-entrypoint-initdb.d`；库由 `MYSQL_DATABASE` 创建，脚本只建表；服务侧不保留任何自举代码与配置。
验收：清卷后启动，容器日志出现 `running /docker-entrypoint-initdb.d/01-claim-application-schema.sql`，`information_schema.tables` 查到 5 张表；已有数据时再次启动脚本不执行

### TASK-002-07 应用层契约 ⏸ 推迟到开发阶段

上游：REQ-002 / DSN-002
依赖：TASK-002-04
允许改动范围：`usecase/command/**`、`usecase/dto/**`、`usecase/port/**`
内容：`SignApplicationCommand`、`PolicyResultCommand`；`SignResultView`、`ApplicationDetailView`、`MaterialView`；`ApplicationCachePort`、`IdempotencyPort`、`ClaimEventPublisherPort` 三个出站端口。
验收：`mvn compile` 通过；`usecase` 不依赖 `infrastructure`

状态说明：曾随架构骨架一并落过，现已按「未到开发阶段、只保留 DO/domain/mapper」的要求整体移除，回到未开始状态，与 TASK-002-10 一并执行。

### TASK-002-15 修正受理结果的状态守卫（阶段一补丁）

上游：REQ-002 / DSN-002
依赖：TASK-002-04
允许改动范围：`domain/model/application/ClaimApplication.java`、`src/test/java/**`
内容：按 R5 修正 `applyPolicyResult` / `applyImageResult`：子状态已终态的重复结果仍抛 `IllegalStateTransitionException`；`PENDING` 结果与主状态非 `PROCESSING` 的迟到结果返回 `false`，不推进状态、不刷新 `updated_at`；补对应单元测试。
验收：TC-002-15
状态：done（`ClaimApplicationStateGuardTest` 5/5 通过；`mvn -q -pl services/claim-application-service -am test` 退出 0）

## 阶段二：业务实现（未开始）

### TASK-002-08 持久化实现

上游：REQ-002 / DSN-002
依赖：TASK-002-05、TASK-002-07
允许改动范围：`infrastructure/converter/**`、`infrastructure/repository/**`、`infrastructure/support/**`
内容：DO↔领域转换器；四个仓储接口实现；编号生成器实现（`SignNoGenerator` / `ProcessBatchNoGenerator`）；更新语句带 `sign_no + tenant_code + current_process_batch_no` 条件。
验收：TC-002-04、TC-002-05、TC-002-09

### TASK-002-09 Redis 缓存与消费幂等

上游：REQ-002 / DSN-002
依赖：TASK-002-08
允许改动范围：`infrastructure/cache/**`
内容：key `claim:application:{tenant}:{signNo}`、TTL 600s、读穿回填；`SET NX EX 86400` 幂等键；Redis 异常降级只记 WARN。
验收：TC-002-10、TC-002-11

### TASK-002-10 应用服务与 REST 接口

上游：REQ-002 / DSN-002
依赖：TASK-002-08、TASK-002-09
允许改动范围：`usecase/service/**`、`usecase/support/**`、`interfaces/rest/**`
内容：签收（幂等查询 → 建聚合并保存 → 删缓存 → 提交后发事件）、查询（缓存优先）、保单结果回写；`POST`/`GET` 两个接口与请求头租户校验；`interfaces/rest` 下 `ClaimErrorCode` 与 `ClaimExceptionHandler`（领域异常映射 409、租户不匹配映射 404），不新增兜底 `@RestControllerAdvice`。
验收：TC-002-04 至 TC-002-07

### TASK-002-11 RocketMQ 发布与消费

上游：REQ-002 / DSN-002
依赖：TASK-002-10
允许改动范围：`infrastructure/mq/**`
内容：`RocketMQTemplate` 发布签收事件（`afterCommit`）；两个 `@RocketMQMessageListener` 分别消费 `claim-policy-result` 与 `claim-image-result`，共用抽象监听模板：先取幂等键再交给结果处理策略，业务失败释放幂等键交 MQ 重试，不可应用的报文按毒消息丢弃。
验收：TC-002-08、TC-002-13

### TASK-002-12 单元测试

上游：REQ-002 / DSN-002
依赖：TASK-002-04、TASK-002-06、TASK-002-15
允许改动范围：`src/test/java/**`
内容：聚合状态机（初始态、批次不匹配丢弃、双结果归并、失败不回退、重受理重置）、非法转换抛异常、值对象入参校验。
验收：`mvn test` 全绿

### TASK-002-13 编码规范落地

上游：REQ-002 / DSN-002 / GLOBAL C1~C5
依赖：TASK-002-10
允许改动范围：`src/main/java/**`、`services/claim-application-service/pom.xml`
内容：全部类补 `@author wangguangwu` 与 Javadoc、业务方法补方法注释；结果回写改为模板方法 + 策略 + 注册表分派；新增 `@LogExecution` 注解与日志切面；集合处理改用 Stream；补 `spring-boot-starter-aop` 依赖。
验收：TC-002-14

### TASK-002-14 端到端验证与文档回填

上游：REQ-002 / DSN-002
依赖：TASK-002-11、TASK-002-12、TASK-002-13
允许改动范围：`spec/02-claim-application-service/`、`spec/shared/GLOBAL.md`、`AGENTS.md`
内容：对本地 compose 验证 TC-002-01 至 TC-002-15；回填任务状态、GLOBAL 阶段边界与已确定项、AGENTS 路由。
验收：TC-002-01 至 TC-002-15
