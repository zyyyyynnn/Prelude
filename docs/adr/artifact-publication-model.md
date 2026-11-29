# Artifact 发布模型

## Context

Artifact 定义正式成果与 Asset 的边界。当前面试报告直接存入 InterviewSession 并供 Analytics 使用，Artifact 发布 API 与数据库表作为预留能力保留，当前无生产消费者。

## Decision

- 保留 `artifact`、`artifact_version`、`ArtifactCommandApi`、`ArtifactQueryApi` 与 `ArtifactPublishService`。
- 正式成果通过 `ArtifactCommandApi.publishVersion(PublishVersionCommand)` 发布；`PublishVersionCommand` 包含 accountId、kind、可选 assetId 与 provenanceJson。
- Artifact 按 `(accountId, kind)` 定位；服务端递增分配版本号，数据库唯一约束处理并发冲突并有限重试。每次发布创建不可变版本。
- 可选 `assetId` 必须属于同一账户且为 READY；provenance 使用业务 ID/revision。
- 出现生产消费者时接入 Named Interface/API，并验证跨模块账户隔离、版本不可变、Asset 生命周期与 provenance。
- 后续架构决策明确替代该契约，且无消费者、无已发布数据时移除；有数据时先完成迁移与保留审批，再同次删除表、API、类型与旧测试。

## Consequences

Artifact 契约与表提供正式成果发布入口，当前报告生成链路继续使用 `interview_session.summary_report`。生产消费者接入时定义成果内容与 Asset 的所有权，保持单一真源。

## Validation

`ArtifactPublishServiceTest` 验证服务端递增不可变版本、账户与 READY Asset 校验；Flyway 验证表与约束存在；源码检索确认当前无生产调用方。接入或移除时以对应消费者集成测试和迁移验证作为门禁。
