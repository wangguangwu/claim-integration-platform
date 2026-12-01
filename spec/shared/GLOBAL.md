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

## 构建与验证

- `mvn validate`：根 POM 有效性检查，当前通过。
- 本机默认 `java` 为 OpenJDK 17.0.14，与项目目标版本一致。Maven 当前运行在 JVM 23 上，`--release 17` 可向下编译。

## 当前阶段边界

- 已完成：项目骨架、根 Maven 工程。
- 未引入：业务子工程、Spring Boot、Foundation 模块、Docker Compose、Vue 前端、CI/CD。

## 未确定项（实现前须由人确认，不得自行补值）

- Web 框架及版本
- 分层结构与包命名
- 数据模型、数据库与迁移方式
- 接口契约、幂等语义、错误码体系
- 日志规范、事务策略、并发策略
- 安全约束与鉴权方式
- 性能要求与验收指标

## 禁止事项

- 未确认规则不得自行补一个看似合理的值；先列缺失信息并暂停实现。
- 验收标准不得使用「合理」「适当」「友好」「尽量」「完善的处理」「必要的优化」等不可判定表述。
- 根 POM 无 `<modules>` 前不创建子工程；子工程建立时再纳入聚合。
- 不提前引入 Spring Boot、Docker Compose、Vue 或 CI/CD。
- `tasks.md` 是唯一任务清单，不在别处另建 TODO。
- 本文件硬上限 400 行。可由工具检查的规则（格式、命名、类型、分层依赖、禁用 API、覆盖率、Git Hook）交给工具链，不写入本文件。
