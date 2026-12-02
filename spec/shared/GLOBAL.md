# GLOBAL.md

spec_id: GLOBAL
状态：生效
适用范围：Claim Integration Platform 全仓
目录结构与加载顺序见 `AGENTS.md`。

## 技术栈（已确定）

| 项 | 值 | 来源 |
| --- | --- | --- |
| 项目正式名称 | Claim Integration Platform | `README.md` |
| 语言 | Java 17（`java.version`） | 根 `pom.xml` |
| 构建工具 | Maven（本机 3.9.9） | 根 `pom.xml` |
| 根坐标 | `com.wangguangwu.claim:claim-integration-platform:1.0.0-SNAPSHOT` | 根 `pom.xml` |
| 根 packaging | `pom` | 根 `pom.xml` |
| 编码 | UTF-8（`project.build.sourceEncoding` / `project.reporting.outputEncoding`） | 根 `pom.xml` |
| 插件版本 | compiler 3.14.1 / surefire 3.5.4 / clean 3.4.1 / resources 3.3.1 | 根 `pom.xml` `pluginManagement` |
| Web 框架 | Spring Boot 3.3.5，`spring-boot-dependencies` 以 BOM `import` 方式引入 | 根 `pom.xml` |
| 分层与包命名 | `interfaces / usecase / domain / infrastructure`，基础包 `com.wangguangwu.claim.application` | `spec/02-claim-application-service/plan.md` |
| 基础组件 | `foundation-common`（`ApiResponse`、`ErrorCode` 契约、`BusinessException`，纯 JDK）/ `foundation-web`（统一异常处理 + 自动配置） | `foundation/` |
| ORM | MyBatis-Plus 3.5.9（`mybatis-plus-spring-boot3-starter`） | 根 `pom.xml` |
| 样板代码 | Lombok 1.18.34，注解处理器在根 POM `annotationProcessorPaths` 声明（JDK 23 起 javac 默认不执行处理器）；DO / DTO / 消息体用 `@Data`，禁止手写 `get` / `set` | 根 `pom.xml` |
| 对象转换 | MapStruct 1.6.3，`@Mapper(componentModel = "spring")`；与 Lombok 并用需 `lombok-mapstruct-binding` 0.2.0，处理器顺序 lombok → binding → mapstruct | 根 `pom.xml` |
| 缓存 | Spring Data Redis，本地 Redis 7.4.11（带密码） | `deploy/docker-compose.yml` |
| 消息 | RocketMQ 5.3.2，客户端 `rocketmq-spring-boot-starter` 2.3.2 | 根 `pom.xml` |
| 库表初始化 | MySQL 容器初始化：`deploy/mysql/init/` 挂载到 `/docker-entrypoint-initdb.d`，数据目录为空时执行；服务不执行 DDL | `REQ-002` |

## 构建与验证

- `mvn validate`：根 POM 有效性检查，当前通过。
- `java` 命令为 OpenJDK 21.0.4，Maven 运行在 JDK 23.0.2 上；根 POM 以 `--release 17` 编译，与项目目标版本一致。

## 当前阶段边界

- 已完成：项目骨架、根 Maven 工程、本地开发基础设施编排（`REQ-001`，见 `spec/01-dev-infra/`）。
- 已完成：理赔申请服务架构骨架（`REQ-002`，见 `spec/02-claim-application-service/`）：`domain` 领域模型、五张表 DO 与 Mapper、MySQL 容器初始化建表脚本、`foundation` 基础组件（`foundation-common` / `foundation-web`）。**`usecase` 与 `interfaces` 两层及 cache / mq / converter / repository 尚未落地**（只有空目录占位），连同 Redis、RocketMQ、REST、测试一并归开发阶段，按 `tasks.md` TASK-002-07 起执行。
- 未引入：其余四个业务服务、Vue 前端、CI/CD。

## 架构规范（DDD 四层）

D1 分层与依赖方向：

```
interfaces ──→ usecase ──→ domain
                   ↑            ↑
                   └── infrastructure ──┘
```

依赖只能向内：`interfaces` 可依赖 `usecase` 与 `domain`；`usecase` 可依赖 `domain`；`infrastructure` 可依赖 `domain` 与 `usecase.port`；`domain` 只依赖 JDK。反向依赖一律通过端口接口由容器注入：`usecase` 不得 import `infrastructure` 的任何类，`domain` 不得 import Spring、MyBatis、Jackson、RocketMQ、Lombok。

D2 落位判定（不确定放哪层时按此表）：

| 内容 | 落位 |
| --- | --- |
| 状态流转、批次校验、结果归并等业务规则 | `domain` 聚合根的方法 |
| 事务边界、加载-改-存编排、串联多个端口 | `usecase.service` |
| HTTP / MQ 入参出参、参数校验、错误码到状态码映射 | `interfaces` |
| SQL、缓存读写、消息收发、序列化 | `infrastructure` |
| DO ↔ 领域对象转换 | `infrastructure.converter` |

判定顺序：先问「这条规则脱离框架还能不能描述」——能，属 `domain`；再问「这是不是一次完整业务动作的编排」——是，属 `usecase`；剩下的都是技术细节，属 `infrastructure` 或 `interfaces`。

D3 聚合与仓储：

- 一次事务只改一个聚合根；跨聚合只持 ID，不持对象引用。
- 一个聚合根一个仓储接口：接口在 `domain.repository`，实现在 `infrastructure.repository`。
- 仓储方法的入参与出参只用领域对象与值对象，不出现 DO、`Map`、JSON 字符串。
- 聚合根不暴露可变集合，对外返回不可变视图或副本。

D4 对象转换统一用 MapStruct：

- DO ↔ 领域对象、消息体 ↔ 领域对象，一律用 MapStruct `@Mapper(componentModel = "spring")`，禁止手写逐字段 `set`。
- 转换器只做字段搬运与枚举、值对象映射；不查库、不发消息、不写业务分支。确需派生字段用 `@AfterMapping`，且必须是纯函数。
- DO 不得出现在 `usecase` 与 `interfaces`；领域对象不得出现在 SQL 与缓存序列化中。
- MapStruct 与 Lombok 并用时，注解处理器路径顺序必须是 lombok → lombok-mapstruct-binding → mapstruct-processor，顺序错了会读不到 Lombok 生成的访问器。

D5 命名：

- 用例类以 `UseCase` 结尾（`SignApplicationUseCase`、`QueryApplicationUseCase`、`HandlePolicyResultUseCase`），结果回写策略以 `Handler` 结尾。
- 领域方法用业务动词（`acceptPolicyResult`、`resetForNewBatch`），不用 `setXxx` 表达业务动作。


## 编码规范

C1：每个类、接口、枚举、注解必须有 Javadoc，并标注 `@author wangguangwu`；业务方法必须有说明职责与返回的 Javadoc。DO 的访问器由 Lombok 生成，不逐条注释，字段含义写在类注释里。

C2：遵循 SOLID。可替换行为用策略接口 + 多实现，由容器注入并按类型分派，不写随类型增长的分支堆叠；公共流程用模板方法收口，差异留在子类。

C3：横切关注点（日志、事务、幂等、缓存）用注解与切面承载，业务方法不重复写样板代码。

C4：集合处理优先 Stream；只有需要索引控制或性能敏感时才用显式循环。

C5：引入设计模式必须有第二个使用方或明确的扩展点。只有一个实现且无扩展计划时直接写具体类，不为模式而模式。

C6：DO、DTO、消息体用 Lombok `@Data`（或 `@Getter` / `@Setter`）生成访问器，禁止手写 `get` / `set` / `toString`；构造注入用 `@RequiredArgsConstructor`，日志用 `@Slf4j`。领域模型不用 Lombok，行为与不变量校验显式书写，避免生成的无参构造破坏聚合完整性。注解处理器必须在根 POM 的 `annotationProcessorPaths` 中声明，否则在 JDK 23+ 下静默失效。对象之间的字段转换不手写，按 D4 交给 MapStruct。


## 分支与合并流程

编号前缀：需求目录命名为 `spec/NN-<小写英文短名>/`，NN 为两位数字，与 `spec_id: REQ-0NN` 的序号一致，按需求创建顺序递增；对应功能分支必须同名 `NN-<小写英文短名>`。当前已用：`01-dev-infra` ↔ `spec/01-dev-infra/` ↔ `REQ-001`；`02-claim-application-service` ↔ `spec/02-claim-application-service/` ↔ `REQ-002`。

B1：每个需求的改动只能在其对应功能分支上完成。禁止在 `main` 分支上直接修改或提交需求相关文件。

B2：每次调整前必须先同步该需求分支：`git fetch origin` → `git switch NN-xxx` → `git pull --ff-only`。本地已有未推送提交时改用 `git rebase origin/NN-xxx`。禁止基于过期本地分支直接修改。

B3：改动在功能分支提交后推送到远端同名分支，通过 Pull Request 合并到 `main`。

B4：PR 必须获得至少一名审核人批准后才可合并。未通过审核不得合并，不得用本地 fast-forward、直接 push 或强推绕过。

B5：审核驳回时在该需求分支上继续修改并重新推送，原 PR 自动更新，不另建分支。

边界：远端尚无对应分支时，先从 `main` 创建分支并推送，再按 B2 同步后开始修改。

## Review 门禁

G1：每个需求先写 `spec.md` → `plan.md` → `tasks.md`，三份全部就位后交人 review。

G2：未经人明确确认，不得进入 Implement——不改代码、不改配置、不删文件、不建脚本、不提交。不得把「看起来合理」当作确认。

G3：review 提出调整时，先改文档，再次 review 确认后才执行。文档未更新的执行一律视为越界。

G4：确认后严格按 `tasks.md` 的允许改动范围执行；超出范围先改文档并重新 review。

## 未确定项（实现前须由人确认，不得自行补值）

- 其余四个业务服务的技术选型与边界
- 网关的鉴权、验签与租户上下文注入方式
- 审核提交与问题件闭环的接口契约
- 日志采集、监控指标与告警阈值
- 性能要求与验收指标


## 禁止事项

- 未确认规则不得自行补一个看似合理的值；先列缺失信息并暂停实现。
- 验收标准不得使用「合理」「适当」「友好」「尽量」「完善的处理」「必要的优化」等不可判定表述。
- 根 POM 无 `<modules>` 前不创建子工程；子工程建立时再纳入聚合。
- 不提前引入 Spring Boot、Vue 或 CI/CD。Docker Compose 已由 `REQ-001` 引入，仅限 `deploy/` 下的本地开发编排；新增服务须先有对应需求。
- `tasks.md` 是唯一任务清单，不在别处另建 TODO。
- 本文件硬上限 400 行。可由工具检查的规则（格式、命名、类型、分层依赖、禁用 API、覆盖率、Git Hook）交给工具链，不写入本文件。
