# AGENTS.md

Claim Integration Platform 的 Agent 入口，Java 17 工程。本文件定义仓库路由、上下文加载顺序与执行流程；版本配置见根 `pom.xml`，完整规范见 `docs/spec-coding-guide.md`，全局约束见 `spec/shared/GLOBAL.md`。

## 仓库路由

| 路径 | 内容 |
| --- | --- |
| `services/` | 五个业务服务子目录，当前均未初始化工程 |
| `gateway/` | 统一接入网关 |
| `foundation/` | 公共基础组件 |
| `frontend/claim-console/` | 运营管理前端 |
| `deploy/` | 部署及环境配置 |
| `docs/` | 项目文档，含 Spec Coding 实践指南 |
| `pom.xml` | 根 Maven 工程，packaging `pom` |
| `spec/` | Spec Coding 文档 |
| `spec/shared/GLOBAL.md` | 全局约束，常驻加载 |
| `spec/shared/golden/` | 参考实现 |
| `spec/adr/` | 架构决策记录 |
| `spec/<需求目录>/` | 一个目录 = 一个需求，含 `spec.md` / `plan.md` / `tasks.md` |
| `skills/` | 项目级 skills，见「项目级 Skill」节 |

## 上下文加载顺序

每次任务只加载当前所需内容，不整仓灌入：

1. `AGENTS.md`（本文件）
2. `spec/shared/GLOBAL.md` — 整份常驻
3. 当前任务 `spec.md` 的「业务规则 / 验收标准」段
4. 当前任务 `plan.md` 的「契约 / 受影响文件」段
5. 当前任务 `tasks.md` 的「当前任务」段
6. 参考文件，最多 2 个

反复缺失的通用信息补进 `GLOBAL.md`；只对当前任务有效的内容留在对应需求目录。

分支命名与「先拉取对应分支 → 修改 → 审核通过后合并 main」的流程约束见 `spec/shared/GLOBAL.md`「分支与合并流程」，不在本文件重复。

## 项目级 Skill

仓库随附 skill，供所有 agent 使用，与用户级 skill 无关。新增或升级时同步更新本节与 Git 跟踪。

| Skill | 路径 | 版本 | 触发场景 |
| --- | --- | --- | --- |
| `dev-god` | `skills/@ake/dev-god/` | 1.2.4 | 跨模块改动、疑难根因排查、重构、构建或运行验证 |
| `dev-expert` | `skills/@indiv-ebandao/dev-expert/` | 2.2.6 | 全栈工程任务、Spec 驱动、代码审查/测试、工程纪律门禁 |
| `humanizer` | `skills/@clawhub_biostartechnology/humanizer/` | 1.0.0 | 去除文本 AI 写作痕迹，润色为自然表达（非编程类） |

**互斥规则**：`dev-god` 与 `dev-expert` 都是完整的执行框架，不同时加载。默认用 `dev-god`；用户显式 `@dev-expert` 或任务需要 dev-expert 的工程纪律门禁（根因调试闭环、威胁建模、渐进式发布）时改用 dev-expert。纯概念咨询、单文件小改动、仅文档变更不加载任一编程 skill。`humanizer` 是文本润色 skill，与两者不冲突，按需独立使用。

**版本说明**：humanizer 的 SkillHub 包版本为 1.0.0（见 `_meta.json` 与锁文件），其 `SKILL.md` 内 `version: 2.1.1` 是作者自标的内部编号，以包版本为准。

**与 Spec Coding 的配合**：先按 `AGENTS.md` 分档并产出 spec/plan/tasks，再加载选中的 skill 执行 Implement。skill 负责实现与验证，所有改动仍受 `tasks.md` 允许范围约束；其内部工作流见各自的 `SKILL.md`，本文件不复述。skill 完成后回到 Verify 阶段，由非实现方逐条检查验收用例。

**安装方式**：`skillhub install <slug> --namespace <namespace> --dir skills`。现存 `skills/.skills_store_lock.json` 记录安装来源与路径，移动目录后需同步其中 `installDir`。

## 分档

| 场景 | 方式 | 判据 |
| --- | --- | --- |
| Demo、一次性脚本 | Vibe Coding | 寿命 < 1 周、无第二维护者 |
| 小改动 | 轻量 Spec | ≤ 3 文件、无新增库表、无外部契约变更 |
| 长期维护、多人协作、核心业务 | 完整流程 | 有第二维护者 / 涉及资金·权限·数据一致性 / 寿命 > 3 个月 |
| 跨模块重构、架构演进 | 人类主导，AI 做局部 | 跨 ≥ 3 模块或影响公共契约 |

按需求粒度分档，不按仓库统一分档。拿不准先按高一档准备，确认风险不高再删多余文档。轻量 Spec 将任务目标、关键约束、验收标准写在同一页。

## 工作流

| 阶段 | 产出 | 出口判据 |
| --- | --- | --- |
| Specify | `spec.md` | 每条规则可判定真伪，无「合理即可」表述 |
| Plan | `plan.md` | 技术决策收敛到唯一选项，无「可选」 |
| Tasks | `tasks.md` | 每任务有依赖、允许改动范围、验收用例 |
| Implement | 代码 + PR | 单次提交对应一个任务，diff 不超出允许范围 |
| Verify | 验收报告 | 逐条打勾；未通过项给出失败分类 |

顺序执行：先 `spec.md`，再 `plan.md`，最后 `tasks.md`。轻量 Spec 可合并三份。

任务粒度：单次提交 diff ≤ 5 文件、≤ 300 行；依赖显式列出并按拓扑序执行；验收引用用例编号，不重复抄写描述。

提交前一致性检查：命名与分层一致、错误码复用同一套、事务边界统一、无重复实现、无范围外文件。

验证由非实现方执行：跑测试、静态检查、审查 diff、逐条对照清单。结果只有通过与未通过。

## 编号

`REQ-xxx` → `DSN-xxx` → `TASK-xxx-xx` → `TC-xxx-xx`，分别对应需求、方案、任务、验收用例。编号写在文件头，不写进文件名。

## 失败路由

| 失败 | 症状 | 回退到 |
| --- | --- | --- |
| 需求歧义 | 实现符合描述但不符合预期 | `spec.md` |
| 设计错误 | 选型死锁、事务跨边界 | `plan.md` |
| 拆分过粗 | 同一任务反复失败且原因各异 | `tasks.md` |
| 范围失控 | 改了允许范围外文件 | `tasks.md`（收紧范围） |
| 实现缺陷 | 依赖与设计正确，代码错误 | 不改文档，重做本任务 |

需求或设计变更：改 `spec.md` / `plan.md` → 按编号列出受影响任务 → 改代码 → 验证 → 回填文档。任务完成在 `tasks.md` 打勾，PR 链接回该任务，条目只增不删。否决方案与理由保留。一次性代码失误不写入 Spec。
