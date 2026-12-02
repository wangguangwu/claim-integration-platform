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

- 已完成：项目骨架、根 Maven 工程、本地开发基础设施编排（`REQ-001`，见 `spec/01-dev-infra/`）。
- 未引入：业务子工程、Spring Boot、Foundation 模块、Vue 前端、CI/CD。

## 分支与合并流程

编号前缀：需求目录命名为 `spec/NN-<小写英文短名>/`，NN 为两位数字，与 `spec_id: REQ-0NN` 的序号一致，按需求创建顺序递增；对应功能分支必须同名 `NN-<小写英文短名>`。当前已用：`01-dev-infra` ↔ `spec/01-dev-infra/` ↔ `REQ-001`。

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
- 不提前引入 Spring Boot、Vue 或 CI/CD。Docker Compose 已由 `REQ-001` 引入，仅限 `deploy/` 下的本地开发编排；新增服务须先有对应需求。
- `tasks.md` 是唯一任务清单，不在别处另建 TODO。
- 本文件硬上限 400 行。可由工具检查的规则（格式、命名、类型、分层依赖、禁用 API、覆盖率、Git Hook）交给工具链，不写入本文件。
