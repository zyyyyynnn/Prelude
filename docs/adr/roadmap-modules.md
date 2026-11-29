# 路线图占位模块

## Context

`agent`、`tools`、`settings`、`telemetry` 只保留 `package-info.java` 拓扑占位，由 `ApplicationModulesTest` 锁定为 16 模块契约。当前运行时由既有模块承担相关职责，具体能力职责与验收由后续能力契约定义。

## Decision

- 保留四个拓扑占位，职责方向如下：
  - `agent`：LangGraph4j 面试执行、durable checkpoint、HITL 与可恢复 Run。
  - `tools`：ToolDefinition、权限、风险与 MCP。
  - `settings`：模型 Configuration 与 BYOK 凭据的用户体验；配置读写经 `llm`，Profile 归 `identity`，Composer 保留 per-run 模型选择。
  - `telemetry`：Trace、不可变 Usage、Eval 与可选 Langfuse。
- 运行时仅声明 LangGraph4j 依赖，`src/main` 当前无引用；MCP SDK 尚未引入。
- 模块状态由 GitHub 跟踪。填充或删除占位时，同步 `allowedDependencies`、拓扑测试与 Runtime 文档。

## Consequences

当前 `interview`/`llm` 承担回合编排与模型执行，Tool binding 经 `ModelExecutionPort.ToolBinding` 传入，`llm` 发布 `LlmUsageRecorded`。Profile 由 `identity` 读写，模型 Configuration 由 `llm` 读写，Composer 保存每场面试的模型选择。

## Validation

`ApplicationModulesTest` 钉住 16 模块集合与依赖；`FrameworkLeakageTest` 禁止 LangGraph4j 与未来 MCP 类型进入 domain，并禁止根包消费四个占位模块。能力落地或移除时，以对应能力契约的验收项作为验证清单。
