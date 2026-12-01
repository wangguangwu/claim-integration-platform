# Claim Integration Platform

理赔业务集成平台（Claim Integration Platform）。

## 项目组成

平台包含五个业务系统：

- 理赔申请系统
- 理赔案件系统
- 理赔任务调度系统
- 理赔运营管理系统
- 理赔异常诊断系统

公共工程：

- 统一接入网关
- 公共基础组件
- 运营管理前端

## 项目结构

| 目录            | 职责     |
| ------------- | ------ |
| `services/`   | 业务服务   |
| `gateway/`    | 统一接入网关 |
| `foundation/` | 公共基础组件 |
| `frontend/`   | 前端应用   |
| `deploy/`     | 部署配置   |
| `docs/`       | 项目文档   |
| `spec/`       | Spec Coding 文档 |
