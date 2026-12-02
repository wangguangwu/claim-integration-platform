
# 理赔申请系统-项目介绍文档

## 1. 项目概述

### 1.1 项目背景

理赔申请系统位于外部业务租户与内部审核系统之间，负责理赔申请的统一接入和受理。

不同保险公司及业务渠道的申请协议、字段结构、材料编码和数据校验规则存在差异。随着接入渠道增加，重复开发、协议差异与业务流程耦合、异步处理缺少统一协调等问题逐渐突出。

系统通过统一接入和标准化处理，将外部协议差异与内部业务流程隔离，并将保单校验、影像处理等环节交由专业服务异步执行，形成统一的申请受理流程。

### 1.2 核心业务能力

|能力|核心职责|
|---|---|
|申请接入|适配租户协议，完成验签、解析和数据标准化|
|申请签收|业务幂等校验，生成签收号，快速响应租户|
|异步受理|协调保单校验、影像处理等专业服务，汇总处理结果|
|审核提交|受理条件满足后，向内部审核系统提交标准化申请|
|问题件处理|接收审核系统的问题件，支持租户修改后重新受理|
|申请查询|提供申请进度、受理结果和案件关联信息查询|

## 2. 整体架构

### 2.1 架构图

```mermaid
flowchart TB
    TENANT["外部租户"]

    subgraph ACCESS["接入层"]
        GATEWAY["统一接入网关<br/>claim-gateway"]
    end

    APP["理赔申请系统<br/>claim-application-service"]
    POLICY["保单有效性服务"]
    IMAGE["影像件服务"]
    AUDIT["内部审核系统"]
    LOG["日志服务"]

    subgraph INFRA["基础设施"]
        MQ[("RocketMQ")]
        REDIS[("Redis")]
        DB[("申请数据库 MySQL")]
    end

    TENANT --> GATEWAY
    GATEWAY --> APP

    APP <--> MQ
    MQ <--> POLICY
    MQ <--> IMAGE
    MQ <--> AUDIT
    MQ --> LOG

    APP --> DB
    APP <--> REDIS

    %% ---- 语义配色（obsidian-doc-polish）----
    classDef ext fill:#f4f5f7,stroke:#8a9099,stroke-width:1px,stroke-dasharray: 5 5,color:#3f4550,font-size:13px
    classDef gate fill:#e8f1fd,stroke:#4a86c8,stroke-width:1px,color:#1f5a99,font-size:13px
    classDef biz fill:#e9f6ee,stroke:#4a9d6a,stroke-width:1px,color:#226b3d,font-size:13px
    classDef infra fill:#eef4f5,stroke:#5d8f97,stroke-width:1px,color:#2f5f66,font-size:13px
    class TENANT,POLICY,IMAGE,AUDIT,LOG ext
    class APP biz
    class GATEWAY gate
    class MQ,REDIS,DB infra
```

## 3. 数据模型

### 3.1 核心实体

| 数据表                         | 核心职责                         |
| --------------------------- | ---------------------------- |
| `claim_application`         | 申请主表，保存当前申请信息和当前受理状态       |
| `claim_application_version` | 申请版本表，保存每轮受理开始时的申请数据快照     |
| `claim_material`            | 申请材料表，通过 `sign_no + process_batch_no` 归属对应轮次 |
| `claim_issue`               | 问题件表，记录审核系统发起的问题件及处理历史     |
| `claim_case_relation`       | 申请与审核案件关联表                 |
| `claim_outbox`              | 待发送事件表，保证本地事务与消息投递的最终一致性   |
| `claim_event_consume`       | 消息消费记录表，当前作为消费幂等实现方案       |

### 3.2 核心业务实体关系

`claim_outbox` 和 `claim_event_consume` 属于技术支撑表，不在业务实体关系图中展示。申请材料通过 `sign_no + process_batch_no` 关联对应申请版本，不使用物理外键。

```mermaid
erDiagram
    CLAIM_APPLICATION ||--o{ CLAIM_APPLICATION_VERSION : versions
    CLAIM_APPLICATION ||--o{ CLAIM_MATERIAL : owns
    CLAIM_APPLICATION ||--o{ CLAIM_ISSUE : receives
    CLAIM_APPLICATION ||--o{ CLAIM_CASE_RELATION : relates
    CLAIM_APPLICATION_VERSION ||--o{ CLAIM_MATERIAL : contains

    CLAIM_APPLICATION {
        bigint id PK
        varchar sign_no UK "全平台唯一签收号"
        varchar tenant_code
        varchar tenant_biz_no "租户外部申请号"
        varchar current_process_batch_no "当前受理批次号"
        varchar policy_status "保单校验状态"
        varchar image_status "影像处理状态"
        varchar acceptance_status "当前批次整体受理结果"
        varchar audit_submit_status "审核提交状态"
        varchar status "申请生命周期主状态，对外展示与业务流转依据"
        datetime created_at
        datetime updated_at
    }

    CLAIM_APPLICATION_VERSION {
        bigint id PK
        varchar sign_no FK
        varchar process_batch_no
        int version_no
        json application_data
        datetime created_at
    }

    CLAIM_MATERIAL {
        bigint id PK
        varchar sign_no FK
        varchar process_batch_no
        varchar material_type
        varchar material_url
        datetime created_at
    }

    CLAIM_ISSUE {
        bigint id PK
        varchar issue_no UK
        varchar sign_no FK
        varchar issue_status
        json issue_data
        datetime created_at
        datetime updated_at
    }

    CLAIM_CASE_RELATION {
        bigint id PK
        varchar sign_no FK
        varchar case_id UK
        datetime created_at
    }
```

### 3.3 唯一索引与关联关系

| 表                           | 索引                                             | 说明           |
| --------------------------- | ---------------------------------------------- | ------------ |
| `claim_application`         | `uk_sign_no(sign_no)`                          | 签收号全平台唯一     |
| `claim_application`         | `uk_tenant_biz_no(tenant_code, tenant_biz_no)` | 外部申请号租户内唯一   |
| `claim_application_version` | `uk_sign_batch(sign_no, process_batch_no)`     | 每轮受理批次唯一对应一份申请快照 |
| `claim_application_version` | `uk_sign_version(sign_no, version_no)`         | 申请版本号唯一      |
| `claim_material`            | `idx_sign_batch(sign_no, process_batch_no)`    | 按申请和受理轮次查询材料 |
| `claim_issue`               | `uk_issue_no(issue_no)`                        | 问题件编号全局唯一    |
| `claim_case_relation`       | `uk_case_id(case_id)`                          | 案件关联唯一       |

## 4. 核心业务流程

### 4.1 申请签收

```mermaid
sequenceDiagram
    autonumber
    participant T as 外部租户
    participant G as 接入网关
    participant A as 理赔申请系统
    participant DB as MySQL

    T->>G: 提交理赔申请
    G->>A: 转发请求及租户上下文

    A->>A: 协议解析、验签、参数校验
    A->>DB: 根据 tenant_code + tenant_biz_no 查询

    alt 已存在申请
        DB-->>A: 返回原申请记录
        A-->>G: 返回原签收结果
    else 首次签收
        A->>A: 生成 sign_no、process_batch_no、version_no
        A->>DB: 保存申请、申请版本快照及待发送事件
        DB-->>A: 提交成功
        A-->>G: 返回签收号
    end

    G-->>T: 返回签收结果
```

### 4.2 申请受理

```mermaid
sequenceDiagram
    autonumber
    participant A as 理赔申请系统
    participant MQ as RocketMQ
    participant P as 保单有效性服务
    participant I as 影像件服务
    participant L as 日志服务
    participant DB as MySQL
    participant AUDIT as 内部审核系统

    MQ->>P: 申请签收事件
    MQ->>I: 申请签收事件
    MQ->>L: 申请签收事件

    par 并行处理
        P->>P: 保单校验、自动承保判断
        P->>MQ: 发布保单处理结果
    and
        I->>I: 影像处理
        I->>MQ: 发布影像处理结果
    end

    MQ->>A: 保单处理结果
    A->>DB: 更新当前申请受理状态

    MQ->>A: 影像处理结果
    A->>DB: 更新当前申请受理状态

    A->>A: 汇总受理结果并判断提交条件
    A->>MQ: 发布审核申请提交事件

    MQ->>AUDIT: 提交标准化理赔申请
    AUDIT->>MQ: 发布案件创建结果
    MQ->>A: 案件创建结果
    A->>DB: 保存申请与案件关联
```

### 4.3 问题件处理

```mermaid
sequenceDiagram
    autonumber
    participant AUDIT as 内部审核系统
    participant MQ as RocketMQ
    participant A as 理赔申请系统
    participant T as 外部租户
    participant DB as MySQL

    AUDIT->>MQ: 发布问题件事件
    MQ->>A: 接收问题件
    A->>DB: 保存问题件记录
    A->>T: 通知租户处理问题件

    T->>A: 提交修改后的申请信息和材料
    A->>A: 校验租户、申请及问题件
    A->>DB: 更新当前申请数据、新增版本快照及本轮材料记录
    A-->>T: 返回处理受理结果

    Note over A,DB: sign_no 保持不变

    A->>MQ: 发布申请签收事件
    Note over A,MQ: 重新执行完整受理流程
```

问题件处理不改变 `sign_no`，生成新的 `process_batch_no`，重新执行完整受理流程，并保留历史问题件和申请版本。

### 4.4 申请查询

```mermaid
sequenceDiagram
    autonumber
    participant T as 外部租户
    participant G as 接入网关
    participant A as 理赔申请系统
    participant DB as MySQL

    T->>G: 根据签收号查询申请
    G->>A: 转发查询请求
    A->>A: 获取可信租户上下文
    A->>DB: 根据租户和签收号查询
    DB-->>A: 返回申请及当前版本信息

    A-->>G: 返回申请状态及处理进度
    G-->>T: 返回查询结果
```

## 5. 核心技术设计

### 5.1 申请签收幂等与唯一性保障

**问题**

租户重复提交、多节点并发签收可能创建重复申请；`sign_no` 作为全局业务标识，还需要在全平台唯一。

**设计**

使用 `tenant_code + tenant_biz_no` 实现业务幂等，通过数据库唯一索引解决多节点并发插入：

```
UNIQUE KEY uk_tenant_biz_no (tenant_code, tenant_biz_no)
```

`sign_no` 使用自定义编码生成，通过全局唯一索引保证唯一性；发生唯一键冲突时重新生成并重试，不覆盖已有记录：

```
UNIQUE KEY uk_sign_no (sign_no)
```

**设计价值**

将重复请求收敛到同一笔业务申请，不依赖分布式锁；签收号生成策略与数据唯一性保障分离，可独立演进。


### 5.2 本地事务与消息可靠性

**问题**

申请签收需要同时保存申请数据和待发送事件，但数据库提交与 RocketMQ 消息发送属于不同系统操作，可能出现数据库提交成功而消息发送失败、消息发送成功而 Outbox 状态更新失败等情况。

**设计**

采用 Outbox 保证本地业务数据与待发送事件的最终一致性。同一个本地事务中完成：

- 保存申请主表。
- 新增申请版本快照。
- 保存相关业务数据。
- 写入 Outbox 事件。

事务提交后，由独立投递程序读取 Outbox 并发送到 RocketMQ。投递、消费和业务处理三个环节的失败恢复机制不同：

| 环节 | 异常场景 | 处理方式 |
|---|---|---|
| 本地事务 | 事务提交失败 | 业务数据与 Outbox 一起回滚 |
| Outbox 投递 | 消息发送失败 | 保留待发送状态，由投递程序重试 |
| MQ 消费 | 消费失败 | 由 MQ 重试机制处理 |
| MQ 消费 | 消息重复投递 | 消费端幂等处理 |
| 业务处理 | 长时间未完成 | 定时检测业务状态，触发业务补偿 |

**设计价值**

Outbox 解决本地事务与消息投递之间的一致性问题；Outbox 不保证消息只投递一次，消费端仍然需要具备幂等能力。


### 5.3 MQ 消费幂等与业务重复执行控制

**问题**

RocketMQ 可能重复投递消息。例如，消费者已经完成业务数据库更新，但在确认消费成功之前发生异常，消息再次投递后可能重复执行业务逻辑。

**设计**

基于 `event_id` 识别同一消息事件，消费记录与业务更新处于同一个本地事务中，避免消费记录和业务状态不一致。

区分消息幂等和业务幂等：

|类型|解决的问题|
|---|---|
|消息幂等|同一个 `event_id` 不重复处理|
|业务幂等|不同事件触发相同业务操作时，不产生重复业务结果|

例如，两个不同事件都可能触发同一批次的审核提交。此时仅靠 `event_id` 无法避免重复提交，还需要通过业务状态、条件更新和唯一约束控制。

**设计价值**

将消息重复投递与业务重复执行分开治理，**避免把 MQ 的投递机制当作业务幂等保障**。


### 5.4 多轮受理的批次隔离

**问题**

问题件处理后，租户可能修改申请信息、保单信息、材料及其他业务数据，需要重新执行完整受理流程。

如果直接覆盖原处理记录，无法保留历史过程；如果只根据 `sign_no` 更新状态，旧批次异步结果还可能污染新一轮处理。

例如：

1. 第一轮受理正在执行影像处理。
2. 审核系统发起问题件。
3. 租户修改申请信息，创建第二轮申请版本快照。
4. 第二轮受理已经完成。
5. 第一轮影像处理结果才返回。

第一轮结果不能更新第二轮状态。

**设计**

将申请身份和处理过程分离：

|对象|处理方式|
|---|---|
|`sign_no`|保持不变|
|`process_batch_no`|每轮重新生成|
|`claim_application_version`|每轮新增申请数据快照|
|`claim_issue`|保留问题件历史|
|`claim_material`|按批次号区分每轮材料|
|保单校验结果|主表 `policy_status` 保存当前批次结果|
|影像处理结果|主表 `image_status` 保存当前批次结果|
|审核提交状态|主表 `audit_submit_status` 保存当前批次结果|

这些状态字段只保存当前批次结果，历史轮次的处理结果不逐轮持久化；历史申请数据由 `claim_application_version` 按轮次保存。

所有异步事件携带：

```
sign_no
process_batch_no
event_id
```

处理结果时需要校验申请、处理批次和当前业务状态，避免旧批次结果推进新批次状态。

### 5.5 并行受理与状态机协调

**问题**

保单校验、影像处理及其他申请校验由不同服务独立执行，完成顺序不确定。

申请系统需要汇总这些处理结果，在所有受理条件满足后提交审核。如果多个结果事件同时到达，可能出现状态推进竞争或重复提交审核的问题。

**设计**

由申请系统统一协调业务状态：

```
保单校验完成 ─┐
              ├── 汇总受理结果 ── 判断提交条件 ── 提交审核
影像处理完成 ─┘
```

- 各专业服务负责自身业务处理并发布结果事件，申请系统统一汇总并维护当前受理状态。
- 通过数据库条件更新控制状态转换。
- 状态更新和审核提交事件写入 Outbox 处于同一个本地事务。
- 审核提交需区分事件幂等和业务幂等。即使申请系统只生成一次事件，也不能保证审核系统只创建一次案件，审核系统还需识别重复提交、处理确认丢失后的重复请求。

**设计价值**

通过事件驱动和状态机协调，将专业服务的并行处理转化为统一的业务状态推进过程，**避免各服务直接修改申请状态**。


### 5.6 多租户数据隔离与资源治理

**问题**

多个外部租户共享应用节点、数据库、Redis 和 MQ，需要避免数据越权及单个租户流量过大造成资源竞争。

**设计**

|维度|设计方式|
|---|---|
|身份识别|Gateway 建立可信租户上下文|
|数据访问|数据访问层统一增加租户过滤条件|
|业务唯一性|根据业务标识的唯一范围设计数据库唯一约束，租户内唯一的业务标识使用 `tenant_code` 作为联合索引字段|
|缓存隔离|Redis Key 包含 `tenant_code`|
|入口流量|租户维度限流|
|业务配额|按租户管理业务量配额|
|并发资源|统一控制全局并发和租户资源占用|
