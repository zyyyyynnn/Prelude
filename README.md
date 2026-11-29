<div align="center">
  <img src="frontend/src/shared/brand/brand-logo.png" width="96" alt="Prelude 品牌标识">
  <h1 align="center" style="border-bottom: none">Prelude</h1>
  <p><strong>AI 模拟面试与训练评估工作台</strong></p>
  <p>
    <a href="LICENSE"><img alt="MIT 许可证" height="24" src="https://img.shields.io/github/license/zyyyyynnn/Prelude?style=for-the-badge&amp;label=LICENSE&amp;labelColor=4B4A46&amp;color=786A63"></a>
    <img src="https://img.shields.io/badge/JDK-Java%2021-8D6352?style=for-the-badge&amp;labelColor=4B4A46" height="24" alt="Java 21" title="Java 21">
    <img src="https://img.shields.io/badge/-Spring%20Boot-63765A?style=for-the-badge&amp;logo=springboot&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="Spring Boot" title="Spring Boot">
    <img src="https://img.shields.io/badge/-Spring%20Modulith-6B7B62?style=for-the-badge&amp;logo=spring&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="Spring Modulith" title="Spring Modulith">
    <img src="https://img.shields.io/badge/-React%2019-5E7780?style=for-the-badge&amp;logo=react&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="React 19" title="React 19">
  </p>
  <p>
    <img src="https://img.shields.io/badge/-TypeScript-5B718A?style=for-the-badge&amp;logo=typescript&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="TypeScript" title="TypeScript">
    <img src="https://img.shields.io/badge/-Tailwind%20CSS-557B7F?style=for-the-badge&amp;logo=tailwindcss&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="Tailwind CSS" title="Tailwind CSS">
    <img src="https://img.shields.io/badge/SQL-MySQL-516F80?style=for-the-badge&amp;labelColor=4B4A46" height="24" alt="MySQL" title="MySQL">
    <img src="https://img.shields.io/badge/-Redis-9A615A?style=for-the-badge&amp;logo=redis&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="Redis" title="Redis">
    <img src="https://img.shields.io/badge/-RabbitMQ-936545?style=for-the-badge&amp;logo=rabbitmq&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="RabbitMQ" title="RabbitMQ">
    <img src="https://img.shields.io/badge/-Docker-4F708F?style=for-the-badge&amp;logo=docker&amp;logoColor=white&amp;labelColor=4B4A46" height="24" alt="Docker" title="Docker">
  </p>
</div>

## 项目概览

Prelude 以面试为核心，将面试准备、实时问答、结构化评估和训练分析组织在一个工作区中。简历、岗位、职位描述与通用附件作为面试上下文资源，为每场面试提供上下文输入。

应用支持服务端会话、历史会话、文字与语音交互，以及按账号保存的自带密钥模型配置。身份支持密码登录与 Google/GitHub OAuth 绑定，会话存于 Redis，附件与头像等二进制以 Asset 形式存于 S3 兼容对象存储。当前仓库定位为本地开发与可验证的模块化架构。

## 核心能力

- 账号与安全：密码（Argon2id）与 OAuth 登录、服务端会话、Session revoke 与账户隔离。
- 上下文面试准备：组合简历、岗位、职位描述与附件上下文。
- 文字与语音面试：提供流式文字回答与可安全释放资源的语音交互。
- 历史会话：服务端管理历史面试会话，支持浏览、置顶与永久删除；删除会一并移除该场会话的问答、评分与报告，不可恢复。
- 结构化评估：生成并安全展示结构化训练报告。
- 训练分析：查看能力雷达、趋势和薄弱点。
- 自带密钥模型配置：配置 DeepSeek 或受支持的自定义模型协议。
- 账号与偏好：管理账号资料、主题与模型配置。

## 系统架构

16 个应用模块的完整边界与依赖拓扑见[后端架构](docs/backend/architecture.md)。前端状态所有权与目录边界见[前端架构](docs/frontend/architecture.md)。陌生工程师从[60 分钟上手路径](docs/onboarding.md)开始，统一术语见[术语表](GLOSSARY.md)，当前架构决策见[ADR 索引](docs/adr/README.md)。

`agent`、`tools`、`settings`、`telemetry` 是拓扑占位模块，职责由后续能力契约定义。Artifact 发布契约与数据库表作为预留能力保留，当前无生产消费者。模块边界见[后端架构](docs/backend/architecture.md)，职责方向与接入边界见[架构决策记录](docs/adr/README.md)。

## 技术栈

| 层级           | 技术                                                     | 职责                                                             |
| -------------- | -------------------------------------------------------- | ---------------------------------------------------------------- |
| 前端应用       | React 19、React Router、TypeScript、Vite+、Rolldown、Oxc | 页面组合、路由导航、类型契约和统一前端工具链                     |
| 界面基础       | Base UI、Tailwind CSS                                    | 浮层、焦点与键盘交互原语，以及设计令牌和布局样式                 |
| 服务端状态     | TanStack Query                                           | 请求生命周期、缓存、失效与乐观更新                               |
| 模块化后端     | Java 21、Spring Boot 4.1、Spring Modulith                | 接口边界、模块化业务用例与依赖拓扑验证                           |
| 身份与安全     | Spring Security 7、Spring Session Redis                  | 密码（Argon2id）与 OAuth 登录、服务端会话、CSRF/Origin、账户隔离 |
| 模型与数据访问 | Spring AI、MyBatis-Plus                                  | 模型协议接入、模型网关与持久化适配                               |
| 对象存储       | AWS SDK for Java v2（S3 兼容）、VersityGW                | Asset 二进制存储，local/CI 使用 VersityGW                        |
| 持久化         | MySQL 8.4、Flyway                                        | 业务数据与数据库版本治理                                         |
| 实时与消息     | Redis 7.4、RabbitMQ 4.1                                  | 认证会话、实时发布与订阅、异步报告任务                           |
| 训练分析       | ECharts                                                  | 能力雷达、分数趋势与薄弱点呈现                                   |
| 本地运行       | Docker Compose                                           | 本地基础设施与完整容器栈                                         |

shadcn/ui 与 Beautiful UI 仅提供已采用组件的源码结构或组合参考；本地源码、视觉语义与维护责任归 Prelude 所有。

## 快速开始

### 环境要求

- Windows 11 与 PowerShell 7+
- Java 与 Maven，具体要求见 `backend/pom.xml`
- Node.js 与 npm，具体要求见 `frontend/package.json`
- Docker Desktop

### 启动基础设施

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
docker compose up -d mysql redis rabbitmq versitygw
docker compose ps
```

### 启动应用

分别在两个 PowerShell 窗口启动后端和前端：

```powershell
mvn -f backend/pom.xml -Dspring-boot.run.profiles=dev spring-boot:run
```

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

默认访问 `http://127.0.0.1:5173`，后端健康检查位于 `http://127.0.0.1:8080/actuator/health`。Windows 下也可运行 `start-dev.bat` 启动本地应用，或运行 `start-docker.bat` 构建完整容器栈。

## 验证

完整验证命令以 [本地开发](docs/setup.md#验证) 与 [界面质量体系](docs/quality/ui-quality-system.md) 为准。CI 先由 `detect` 识别代码与视觉证据变更；代码变更时，`runtime-images`、`backend-tests`、`frontend-checks`、`frontend-browser` 并行执行，`runtime-images` 成功后 `supply-chain` 与 `release-smoke` 并行执行。`backend` 与 `frontend` 是始终完成的必需聚合检查，`frontend` 在代码变更时要求供应链成功；文档-only 变更会跳过重任务，聚合检查仍报告状态。顺序与本地 Grype 复现见 [CI 顺序](docs/setup.md#ci-顺序)。

## 仓库结构

```text
backend/   Spring Modulith 后端、Flyway 数据库迁移与后端测试
frontend/  React 客户端、设计令牌、浏览器测试与第三方许可声明
docs/      环境、架构、质量体系与产品文档资产
.github/   CI 工作流与拉取请求模板
```

## 文档

| 文档                                              | 范围                                                           |
| ------------------------------------------------- | -------------------------------------------------------------- |
| [60 分钟上手](docs/onboarding.md)                 | 启动顺序、面试调用链、状态真源、修改落点与排障                 |
| [术语表](GLOSSARY.md)                             | Account、Artifact、Session、Snapshot、Job、Evidence 等统一语义 |
| [本地开发](docs/setup.md)                         | 工具链、启动模式、CI 顺序与完整验证命令                        |
| [后端架构](docs/backend/architecture.md)          | 应用模块、依赖边界、状态机与持久化规则                         |
| [前端架构](docs/frontend/architecture.md)         | React 目录、公共入口、状态所有权与界面源码所有权               |
| [ADR 索引](docs/adr/README.md)                    | 当前架构决策、后果与验证方式                                   |
| [界面质量体系](docs/quality/ui-quality-system.md) | 设计令牌、主题、可访问性与视觉验证                             |
| [设计规范](DESIGN.md)                             | Prelude 视觉与交互规范                                         |

## 许可证

Prelude 自有源码采用 [MIT License](LICENSE)。采用或打包的第三方源码与运行时组件保留各自条款；shadcn/ui、Beautiful UI 和 Paper Design Shaders 的分发许可声明位于 [frontend/public/licenses](frontend/public/licenses)。其中 Paper Design Shaders 使用 Apache-2.0，不属于 Prelude 的 MIT 授权范围。
