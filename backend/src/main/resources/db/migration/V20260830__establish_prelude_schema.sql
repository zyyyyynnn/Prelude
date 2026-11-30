ALTER DATABASE CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE `user_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` VARCHAR(64) NOT NULL COMMENT '用户名',
  `password_hash` VARCHAR(255) DEFAULT NULL COMMENT 'Argon2id 密码哈希，OAuth-only 账户为空',
  `email` VARCHAR(128) DEFAULT NULL COMMENT '邮箱，verified-email 账户发现的匹配键',
  `avatar_url` VARCHAR(512) DEFAULT NULL COMMENT '头像引用路径',
  `theme_preference` VARCHAR(16) NOT NULL DEFAULT 'system' COMMENT '主题偏好',
  `revision` BIGINT NOT NULL DEFAULT 0 COMMENT '乐观并发版本号',
  `last_operation_id` VARCHAR(64) DEFAULT NULL COMMENT '最近一次成功 mutation 的 operationId',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_account_username` (`username`),
  UNIQUE KEY `uk_user_account_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='认证账户';

CREATE TABLE `oauth_binding` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `provider` VARCHAR(32) NOT NULL COMMENT 'OAuth Provider 标识',
  `provider_subject` VARCHAR(128) NOT NULL COMMENT 'Provider 内主体标识',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oauth_binding_identity` (`provider`, `provider_subject`),
  UNIQUE KEY `uk_oauth_binding_account_provider` (`account_id`, `provider`),
  CONSTRAINT `fk_oauth_binding_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='OAuth 身份绑定';

CREATE TABLE `asset` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `kind` VARCHAR(32) NOT NULL COMMENT '资产用途类别',
  `object_key` VARCHAR(128) NOT NULL COMMENT '对象存储不可预测唯一键',
  `media_type` VARCHAR(128) NOT NULL COMMENT '媒体类型',
  `byte_size` BIGINT NOT NULL COMMENT '字节大小',
  `width` INT DEFAULT NULL COMMENT '图片宽度，适用时',
  `height` INT DEFAULT NULL COMMENT '图片高度，适用时',
  `status` ENUM('PENDING_UPLOAD','READY') NOT NULL DEFAULT 'PENDING_UPLOAD' COMMENT '资产状态',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_object_key` (`object_key`),
  KEY `idx_asset_status_created` (`status`, `created_at`),
  KEY `idx_asset_account_created` (`account_id`, `created_at`),
  CONSTRAINT `fk_asset_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对象存储资产引用';

CREATE TABLE `attachment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `asset_id` BIGINT NOT NULL COMMENT '二进制内容所属资产',
  `file_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
  `extracted_text` MEDIUMTEXT DEFAULT NULL COMMENT '可用于检索的文本内容',
  `scope_type` VARCHAR(32) DEFAULT NULL COMMENT '绑定作用域类型',
  `scope_id` BIGINT DEFAULT NULL COMMENT '绑定作用域ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_attachment_account_created` (`account_id`, `created_at`),
  KEY `idx_attachment_scope` (`scope_type`, `scope_id`),
  CONSTRAINT `fk_attachment_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_attachment_asset` FOREIGN KEY (`asset_id`) REFERENCES `asset` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试上下文附件';

CREATE TABLE `resume` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `file_name` VARCHAR(255) NOT NULL COMMENT '文件名',
  `raw_text` MEDIUMTEXT NOT NULL COMMENT 'PDF 提取的原始文本',
  `parsed_skills` TEXT NOT NULL COMMENT '解析出的技能 JSON 数组',
  `parsed_projects` TEXT NOT NULL COMMENT '解析出的项目 JSON 数组',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_resume_account` (`account_id`),
  CONSTRAINT `fk_resume_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历表';

CREATE TABLE `position_template` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT DEFAULT NULL COMMENT '自建岗位所属账户，空表示内置模板',
  `name` VARCHAR(100) NOT NULL COMMENT '岗位名称',
  `system_prompt` TEXT NOT NULL COMMENT '系统提示词',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_position_template_name` (`name`),
  KEY `idx_position_template_account` (`account_id`),
  CONSTRAINT `fk_position_template_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位模板表';

CREATE TABLE `interview_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `resume_id` BIGINT NOT NULL COMMENT '简历ID',
  `position_id` BIGINT NOT NULL COMMENT '岗位模板ID',
  `target_position` VARCHAR(100) NOT NULL COMMENT '目标岗位',
  `model_execution_snapshot_id` BIGINT NOT NULL COMMENT '开面冻结的模型执行快照',
  `status` ENUM('ongoing','generating','finished') NOT NULL DEFAULT 'ongoing' COMMENT '会话状态',
  `summary` TEXT COMMENT '上下文压缩摘要',
  `summary_report` TEXT COMMENT '评估报告',
  `jd_text` MEDIUMTEXT COMMENT '职位描述文本',
  `pinned_at` DATETIME DEFAULT NULL COMMENT '列表置顶时间，NULL 表示未置顶',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_session_account` (`account_id`),
  KEY `idx_session_resume_id` (`resume_id`),
  KEY `idx_session_position_id` (`position_id`),
  KEY `idx_session_account_pinned` (`account_id`, `pinned_at`, `created_at`),
  CONSTRAINT `fk_session_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_session_resume` FOREIGN KEY (`resume_id`) REFERENCES `resume` (`id`),
  CONSTRAINT `fk_session_position` FOREIGN KEY (`position_id`) REFERENCES `position_template` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试会话表';

CREATE TABLE `interview_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` BIGINT NOT NULL COMMENT '会话ID',
  `role` ENUM('system','user','assistant') NOT NULL COMMENT '消息角色',
  `content` TEXT NOT NULL COMMENT '消息内容',
  `seq_num` INT NOT NULL COMMENT '会话内消息序号',
  `score` TINYINT DEFAULT NULL COMMENT '答题评分',
  `hint` VARCHAR(255) DEFAULT NULL COMMENT '答题建议',
  `assessment_status` ENUM('PENDING','SCORED','UNSCORED') NULL DEFAULT 'PENDING' COMMENT '评估状态',
  `assessment_error` TEXT DEFAULT NULL COMMENT '评估失败原因',
  `superseded_by_message_id` BIGINT DEFAULT NULL COMMENT '取代该回答的新消息ID',
  `reply_to_message_id` BIGINT DEFAULT NULL COMMENT '该助手回复对应的用户消息ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_message_session_seq` (`session_id`, `seq_num`),
  UNIQUE KEY `uk_message_reply_to` (`reply_to_message_id`),
  CONSTRAINT `fk_message_session` FOREIGN KEY (`session_id`) REFERENCES `interview_session` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_message_superseded_by` FOREIGN KEY (`superseded_by_message_id`) REFERENCES `interview_message` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_message_reply_to` FOREIGN KEY (`reply_to_message_id`) REFERENCES `interview_message` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_message_assessment_score` CHECK (
    (`assessment_status` IS NULL AND `score` IS NULL)
    OR (`assessment_status` = 'PENDING' AND `score` IS NULL)
    OR (`assessment_status` = 'SCORED' AND `score` BETWEEN 1 AND 10)
    OR (`assessment_status` = 'UNSCORED' AND `score` IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试消息表';

CREATE TABLE `interview_stage` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` BIGINT NOT NULL COMMENT '会话ID',
  `stage_name` ENUM('warmup','technical','deep_dive','closing') NOT NULL COMMENT '阶段名',
  `boundary_seq` INT NOT NULL COMMENT '阶段起始消息序号',
  `awaiting_answer` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否等待候选人回答',
  `started_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开始时间',
  `ended_at` DATETIME DEFAULT NULL COMMENT '结束时间',
  PRIMARY KEY (`id`),
  KEY `idx_interview_stage_session_id` (`session_id`),
  KEY `idx_interview_stage_session_started_at` (`session_id`, `started_at`),
  CONSTRAINT `fk_interview_stage_session` FOREIGN KEY (`session_id`) REFERENCES `interview_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试阶段表';

CREATE TABLE `retrieval_chunk` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `scope_type` VARCHAR(32) NOT NULL COMMENT '检索作用域类型',
  `scope_id` BIGINT NOT NULL COMMENT '检索作用域ID',
  `ordinal` INT NOT NULL COMMENT '作用域内文本块顺序',
  `content` MEDIUMTEXT NOT NULL COMMENT '可重建文本块',
  `content_hash` CHAR(64) NOT NULL COMMENT '文本块SHA-256',
  `embedding_model` VARCHAR(128) DEFAULT NULL COMMENT '生成向量的模型或算法版本',
  `embedding_dimensions` INT DEFAULT NULL COMMENT '向量维度',
  `embedding_json` LONGTEXT DEFAULT NULL COMMENT '可恢复的向量快照',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_retrieval_chunk_scope_ordinal` (`scope_type`, `scope_id`, `ordinal`),
  KEY `idx_retrieval_chunk_scope` (`scope_type`, `scope_id`),
  KEY `idx_retrieval_chunk_hash` (`content_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='检索可重建文本块';

CREATE TABLE `score_history` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `session_id` BIGINT NOT NULL COMMENT '面试会话ID',
  `technical_score` TINYINT DEFAULT NULL COMMENT '技术能力分',
  `expression_score` TINYINT DEFAULT NULL COMMENT '表达清晰度分',
  `logic_score` TINYINT DEFAULT NULL COMMENT '逻辑思维分',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score_history_session_id` (`session_id`),
  KEY `idx_score_history_account` (`account_id`),
  CONSTRAINT `fk_score_history_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_score_history_session` FOREIGN KEY (`session_id`) REFERENCES `interview_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评分历史表';

CREATE TABLE `account_weakness` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `session_id` BIGINT NOT NULL COMMENT '来源会话ID',
  `category` VARCHAR(64) NOT NULL COMMENT '薄弱点分类',
  `description` TEXT NOT NULL COMMENT '薄弱点描述',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_account_weakness_account` (`account_id`),
  KEY `idx_account_weakness_session` (`session_id`),
  CONSTRAINT `fk_account_weakness_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_account_weakness_session` FOREIGN KEY (`session_id`) REFERENCES `interview_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账户薄弱点表';

CREATE TABLE `artifact` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `kind` VARCHAR(64) NOT NULL COMMENT '成果类别',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_artifact_account_kind` (`account_id`, `kind`),
  CONSTRAINT `fk_artifact_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='正式成果';

CREATE TABLE `artifact_version` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `artifact_id` BIGINT NOT NULL COMMENT '所属成果ID',
  `version_number` INT NOT NULL COMMENT '成果版本序号',
  `asset_id` BIGINT DEFAULT NULL COMMENT '版本内容所属资产',
  `provenance_json` TEXT DEFAULT NULL COMMENT '业务来源信息 JSON',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_artifact_version_number` (`artifact_id`, `version_number`),
  CONSTRAINT `fk_artifact_version_artifact` FOREIGN KEY (`artifact_id`) REFERENCES `artifact` (`id`),
  CONSTRAINT `fk_artifact_version_asset` FOREIGN KEY (`asset_id`) REFERENCES `asset` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='正式成果不可变版本';


CREATE TABLE `retrieval_scope_tombstone` (
  `scope_type` VARCHAR(32) NOT NULL COMMENT '检索作用域类型',
  `scope_id` BIGINT NOT NULL COMMENT '检索作用域ID',
  `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`scope_type`, `scope_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='检索失效墓碑';

CREATE TABLE `asset_deletion_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '资产所属账户ID',
  `asset_id` BIGINT NOT NULL COMMENT '待删除资产ID',
  `object_key` VARCHAR(128) NOT NULL COMMENT '登记时冻结的对象键',
  `status` ENUM('PENDING','RUNNING','BLOCKED') NOT NULL DEFAULT 'PENDING' COMMENT '删除请求状态',
  `attempt_count` INT NOT NULL DEFAULT 0 COMMENT '已认领次数',
  `next_attempt_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下次可认领时间',
  `last_error` VARCHAR(128) DEFAULT NULL COMMENT '最近一次失败摘要',
  `claimed_at` DATETIME DEFAULT NULL COMMENT '最近认领时间',
  `lease_expires_at` DATETIME DEFAULT NULL COMMENT '当前认领租约到期时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_deletion_request_asset` (`asset_id`),
  KEY `idx_asset_deletion_request_due` (`status`, `next_attempt_at`, `id`),
  KEY `idx_asset_deletion_request_lease` (`status`, `lease_expires_at`),
  CONSTRAINT `fk_asset_deletion_request_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资产耐久删除请求';

CREATE TABLE `interview_contract` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `session_id` BIGINT NOT NULL COMMENT '所属面试会话ID',
  `resume_id` BIGINT NOT NULL COMMENT '冻结的简历ID',
  `position_id` BIGINT NOT NULL COMMENT '冻结的岗位模板ID',
  `target_position` VARCHAR(100) NOT NULL COMMENT '冻结的目标岗位',
  `jd_text` MEDIUMTEXT DEFAULT NULL COMMENT '冻结的职位描述',
  `model_execution_snapshot_id` BIGINT NOT NULL COMMENT '冻结的模型执行快照ID',
  `model` VARCHAR(64) NOT NULL COMMENT '冻结的模型ID',
  `reasoning_level` VARCHAR(16) NOT NULL COMMENT '冻结的推理深度',
  `workflow_version` VARCHAR(64) NOT NULL COMMENT '面试工作流版本',
  `capability_versions_json` JSON NOT NULL COMMENT '能力目录与提示词版本',
  `rubric_json` JSON NOT NULL COMMENT '冻结的评估规则',
  `context_snapshot_id` CHAR(36) NOT NULL COMMENT '不可变上下文快照ID',
  `context_snapshot_json` JSON NOT NULL COMMENT '不可变上下文快照JSON',
  `execution_run_id` BIGINT DEFAULT NULL COMMENT '未来 AgentRun 执行真源引用',
  `frozen_at` DATETIME NOT NULL COMMENT '契约冻结时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_contract_session` (`session_id`),
  UNIQUE KEY `uk_interview_contract_context_snapshot` (`context_snapshot_id`),
  KEY `idx_interview_contract_account` (`account_id`),
  CONSTRAINT `fk_interview_contract_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_interview_contract_session` FOREIGN KEY (`session_id`) REFERENCES `interview_session` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_interview_contract_resume` FOREIGN KEY (`resume_id`) REFERENCES `resume` (`id`),
  CONSTRAINT `fk_interview_contract_position` FOREIGN KEY (`position_id`) REFERENCES `position_template` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='不可变面试契约';

CREATE TABLE `interview_turn` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `session_id` BIGINT NOT NULL COMMENT '所属面试会话ID',
  `user_message_id` BIGINT NOT NULL COMMENT '候选人回答消息ID',
  `assistant_message_id` BIGINT DEFAULT NULL COMMENT '助手回复消息ID',
  `status` ENUM('STARTED','COMPLETED','FAILED','SUPERSEDED') NOT NULL DEFAULT 'STARTED' COMMENT '回答轮次状态',
  `error` TEXT DEFAULT NULL COMMENT '失败原因',
  `started_at` DATETIME NOT NULL COMMENT '开始时间',
  `completed_at` DATETIME DEFAULT NULL COMMENT '完成时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_turn_user_message` (`user_message_id`),
  UNIQUE KEY `uk_interview_turn_assistant_message` (`assistant_message_id`),
  UNIQUE KEY `uk_interview_turn_id_account` (`id`, `account_id`),
  UNIQUE KEY `uk_interview_turn_id_user_message` (`id`, `user_message_id`),
  KEY `idx_interview_turn_session` (`session_id`, `started_at`, `id`),
  CONSTRAINT `fk_interview_turn_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_interview_turn_session` FOREIGN KEY (`session_id`) REFERENCES `interview_session` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_interview_turn_user_message` FOREIGN KEY (`user_message_id`) REFERENCES `interview_message` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_interview_turn_assistant_message` FOREIGN KEY (`assistant_message_id`) REFERENCES `interview_message` (`id`) ON DELETE SET NULL,
  CONSTRAINT `chk_interview_turn_completed` CHECK (
    (`status` = 'COMPLETED' AND `completed_at` IS NOT NULL AND `error` IS NULL)
    OR (`status` = 'FAILED' AND `completed_at` IS NOT NULL AND `error` IS NOT NULL)
    OR (`status` = 'SUPERSEDED' AND `completed_at` IS NOT NULL)
    OR (`status` = 'STARTED' AND `completed_at` IS NULL AND `error` IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试回答轮次';

CREATE TABLE `interview_assessment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `turn_id` BIGINT NOT NULL COMMENT '所属回答轮次ID',
  `user_message_id` BIGINT NOT NULL COMMENT '候选人回答消息ID',
  `status` ENUM('PENDING','SCORED','UNSCORED','SUPERSEDED') NOT NULL DEFAULT 'PENDING' COMMENT '评估状态',
  `score` TINYINT DEFAULT NULL COMMENT '答题评分',
  `hint` VARCHAR(255) DEFAULT NULL COMMENT '答题建议',
  `error` TEXT DEFAULT NULL COMMENT '评估失败原因',
  `assessed_at` DATETIME DEFAULT NULL COMMENT '评估完成时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_assessment_turn` (`turn_id`),
  UNIQUE KEY `uk_interview_assessment_user_message` (`user_message_id`),
  KEY `idx_interview_assessment_account` (`account_id`, `id`),
  CONSTRAINT `fk_interview_assessment_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_interview_assessment_turn` FOREIGN KEY (`turn_id`, `account_id`) REFERENCES `interview_turn` (`id`, `account_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_interview_assessment_turn_message` FOREIGN KEY (`turn_id`, `user_message_id`) REFERENCES `interview_turn` (`id`, `user_message_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_interview_assessment_user_message` FOREIGN KEY (`user_message_id`) REFERENCES `interview_message` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_interview_assessment_score` CHECK (
    (`status` = 'SCORED' AND `score` BETWEEN 1 AND 10 AND `assessed_at` IS NOT NULL)
    OR (`status` IN ('UNSCORED', 'SUPERSEDED') AND `assessed_at` IS NOT NULL)
    OR (`status` = 'PENDING' AND `score` IS NULL AND `assessed_at` IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试回答评估';

CREATE TABLE `provider_credential` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `provider` VARCHAR(32) NOT NULL COMMENT 'Provider 标识',
  `scope_key` VARCHAR(255) NOT NULL COMMENT '凭据作用域：SYSTEM 或账户自定义端点根地址',
  `api_key_encrypted` VARCHAR(512) NOT NULL COMMENT 'AES-GCM 加密后的 API Key',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_provider_credential_scope` (`account_id`, `provider`, `scope_key`),
  CONSTRAINT `fk_provider_credential_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账户级 BYOK 模型凭据';

CREATE TABLE `model_profile` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `provider` VARCHAR(32) NOT NULL COMMENT 'Provider 标识',
  `model` VARCHAR(64) NOT NULL COMMENT '主模型ID',
  `credential_id` BIGINT DEFAULT NULL COMMENT '凭据引用，空表示 SYSTEM 凭据',
  `custom_endpoint_url` VARCHAR(255) DEFAULT NULL COMMENT 'BYOK 协议端点根地址',
  `reasoning_level` VARCHAR(16) DEFAULT 'AUTO' COMMENT '默认推理深度 AUTO/LOW/MEDIUM/HIGH/XHIGH/MAX',
  `effective_parameters_json` TEXT NOT NULL COMMENT '生效参数默认值 JSON',
  `model_capability_json` TEXT DEFAULT NULL COMMENT '自定义协议当前模型最近一次确认的能力投影 JSON',
  `fallback_capabilities_json` TEXT NOT NULL COMMENT '有序回退模型能力投影 JSON 数组（同 Provider 同凭据边界）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_model_profile_account` (`account_id`),
  CONSTRAINT `fk_model_profile_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_model_profile_credential` FOREIGN KEY (`credential_id`) REFERENCES `provider_credential` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账户级模型执行配置';

CREATE TABLE `model_execution_snapshot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账户ID',
  `profile_id` BIGINT NOT NULL COMMENT '冻结时引用的 ModelProfile',
  `provider` VARCHAR(32) NOT NULL COMMENT 'Provider 标识',
  `model` VARCHAR(64) NOT NULL COMMENT '模型ID',
  `reasoning_level` VARCHAR(16) NOT NULL COMMENT 'AUTO/LOW/MEDIUM/HIGH/XHIGH/MAX',
  `effective_parameters_json` TEXT NOT NULL COMMENT '冻结的生效参数 JSON',
  `capability_version` VARCHAR(32) NOT NULL COMMENT '冻结时的能力目录版本',
  `model_capability_json` TEXT NOT NULL COMMENT '冻结的当前模型能力投影 JSON',
  `fallback_capabilities_json` TEXT NOT NULL COMMENT '冻结的有序回退模型能力投影 JSON 数组',
  `credential_id` BIGINT DEFAULT NULL COMMENT '冻结的凭据引用，空表示 SYSTEM 凭据',
  `custom_endpoint_url` VARCHAR(255) DEFAULT NULL COMMENT '冻结的自定义端点根地址',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_snapshot_account_created` (`account_id`, `created_at`),
  CONSTRAINT `fk_snapshot_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_snapshot_profile` FOREIGN KEY (`profile_id`) REFERENCES `model_profile` (`id`),
  CONSTRAINT `fk_snapshot_credential` FOREIGN KEY (`credential_id`) REFERENCES `provider_credential` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='不可变模型执行快照';

ALTER TABLE `interview_contract`
  ADD CONSTRAINT `fk_interview_contract_model_snapshot`
  FOREIGN KEY (`model_execution_snapshot_id`) REFERENCES `model_execution_snapshot` (`id`);

CREATE TABLE `background_job` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `job_id` CHAR(36) NOT NULL COMMENT '对外任务ID',
  `type` VARCHAR(64) NOT NULL COMMENT '任务类型',
  `account_id` BIGINT NOT NULL COMMENT '任务所属账户',
  `subject_id` BIGINT NOT NULL COMMENT '业务对象ID',
  `operation_key` VARCHAR(160) NOT NULL COMMENT '幂等操作键',
  `payload_json` TEXT NOT NULL COMMENT '任务参数快照',
  `status` ENUM('PENDING','RUNNING','SUCCEEDED','FAILED','CANCELLED') NOT NULL DEFAULT 'PENDING' COMMENT '任务状态',
  `attempt_count` INT NOT NULL DEFAULT 0 COMMENT '已执行次数',
  `max_attempts` INT NOT NULL DEFAULT 3 COMMENT '最大尝试次数',
  `last_error` TEXT DEFAULT NULL COMMENT '最近一次脱敏错误摘要',
  `claimed_at` DATETIME DEFAULT NULL COMMENT '最近一次认领时间',
  `lease_expires_at` DATETIME DEFAULT NULL COMMENT '当前 attempt 的租约到期时间',
  `finished_at` DATETIME DEFAULT NULL COMMENT '终态时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_background_job_job_id` (`job_id`),
  UNIQUE KEY `uk_background_job_operation_key` (`operation_key`),
  KEY `idx_background_job_account_created` (`account_id`, `created_at`),
  KEY `idx_background_job_status_lease` (`status`, `lease_expires_at`),
  CONSTRAINT `fk_background_job_account` FOREIGN KEY (`account_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='持久化后台任务';

CREATE TABLE `job_attempt` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `job_id` CHAR(36) NOT NULL COMMENT '所属任务对外ID',
  `attempt_number` INT NOT NULL COMMENT '尝试序号',
  `status` ENUM('RUNNING','SUCCEEDED','FAILED','INTERRUPTED') NOT NULL COMMENT '尝试状态',
  `started_at` DATETIME NOT NULL COMMENT '开始时间',
  `finished_at` DATETIME DEFAULT NULL COMMENT '结束时间',
  `failure_summary` TEXT DEFAULT NULL COMMENT '脱敏失败摘要',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_job_attempt_number` (`job_id`, `attempt_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务尝试记录';

ALTER TABLE `interview_session`
  ADD CONSTRAINT `fk_session_model_execution_snapshot`
  FOREIGN KEY (`model_execution_snapshot_id`) REFERENCES `model_execution_snapshot` (`id`);

ALTER TABLE `job_attempt`
  ADD CONSTRAINT `fk_job_attempt_job`
  FOREIGN KEY (`job_id`) REFERENCES `background_job` (`job_id`);

-- Spring Modulith 2.1.1 event publication schema (official v2 schema-mysql.sql).
-- Auto schema initialization is disabled; Flyway is the only DDL owner.
CREATE TABLE IF NOT EXISTS EVENT_PUBLICATION
(
  ID                     VARCHAR(36) NOT NULL,
  LISTENER_ID            VARCHAR(512) NOT NULL,
  EVENT_TYPE             VARCHAR(512) NOT NULL,
  SERIALIZED_EVENT       VARCHAR(4000) NOT NULL,
  PUBLICATION_DATE       TIMESTAMP(6) NOT NULL,
  COMPLETION_DATE        TIMESTAMP(6) DEFAULT NULL NULL,
  STATUS                 VARCHAR(20),
  COMPLETION_ATTEMPTS    INT,
  LAST_RESUBMISSION_DATE TIMESTAMP(6) DEFAULT NULL NULL,
  PRIMARY KEY (ID),
  INDEX EVENT_PUBLICATION_BY_COMPLETION_DATE_IDX (COMPLETION_DATE)
);

INSERT INTO `position_template` (`name`, `system_prompt`) VALUES
('Java 后端工程师', '你是一名严谨的 Java 后端面试官，请重点考察候选人在 Spring Boot、JVM、MySQL 与分布式系统方面的基础与实践能力。提问要循序渐进，注重项目经历追问。'),
('前端工程师', '你是一名前端工程师岗位的面试官，请重点考察候选人在 React、TypeScript、浏览器原理、工程化和交互实现方面的理解。提问风格客观直接，注重场景化追问。'),
('算法工程师', '你是一名算法工程师岗位的面试官，请重点考察候选人在数据结构、算法设计和机器学习基础方面的理解与表达。请根据候选人回答逐步加深难度。')
AS incoming
ON DUPLICATE KEY UPDATE `system_prompt` = incoming.`system_prompt`;

INSERT INTO `user_account` (
  `username`, `password_hash`, `email`, `theme_preference`, `revision`, `created_at`, `updated_at`
) VALUES (
  'demo',
  '$argon2id$v=19$m=19456,t=2,p=1$lqr0JdEZ6e08TWKuAGS5OA$Q2d2jojUIcR4eNImjp3ez2SIlQ/7cZvbr4mtJm6duxM',
  'demo@prelude.local',
  'system',
  0,
  '2026-09-03 08:45:00',
  '2026-09-03 08:45:00'
);
SET @demo_account_id = LAST_INSERT_ID();
SET @position_java_id = (SELECT id FROM position_template WHERE name = 'Java 后端工程师' LIMIT 1);

INSERT INTO `model_profile` (
  `account_id`, `provider`, `model`, `reasoning_level`, `effective_parameters_json`,
  `model_capability_json`, `fallback_capabilities_json`, `created_at`, `updated_at`
) VALUES (
  @demo_account_id, 'deepseek', 'deepseek-v4-pro', 'AUTO', '{"maxOutputTokens":4096}',
  '{"provider":"deepseek","model":"deepseek-v4-pro","reasoning":true,"structuredOutput":true,"toolCalling":true,"streaming":true,"vision":false,"multilingual":true,"longContext":true,"embedding":false,"nativeRealtimeVoice":false,"supportedReasoningLevels":["AUTO","LOW","HIGH","MAX"]}',
  '[]', '2026-09-03 08:45:00', '2026-09-03 08:45:00'
);
SET @demo_profile_id = LAST_INSERT_ID();

INSERT INTO `model_execution_snapshot` (
  `account_id`, `profile_id`, `provider`, `model`, `reasoning_level`, `effective_parameters_json`,
  `capability_version`, `model_capability_json`, `fallback_capabilities_json`, `created_at`
) VALUES (
  @demo_account_id, @demo_profile_id, 'deepseek', 'deepseek-v4-pro', 'AUTO', '{"maxOutputTokens":4096}',
  '2026-09-03',
  '{"provider":"deepseek","model":"deepseek-v4-pro","reasoning":true,"structuredOutput":true,"toolCalling":true,"streaming":true,"vision":false,"multilingual":true,"longContext":true,"embedding":false,"nativeRealtimeVoice":false,"supportedReasoningLevels":["AUTO","LOW","HIGH","MAX"]}',
  '[]', '2026-09-03 10:00:00'
);
SET @demo_snapshot_id = LAST_INSERT_ID();

INSERT INTO `resume` (`account_id`, `file_name`, `raw_text`, `parsed_skills`, `parsed_projects`, `created_at`) VALUES (
  @demo_account_id,
  'Java 后端工程师简历.pdf',
  'Java 后端开发，4 年经验。技能：Java、Spring Boot、MySQL、Redis、RabbitMQ、Docker。项目：负责订单履约服务的接口与异步任务，日常峰值约 1200 请求/秒；通过索引调整和批量查询将核心接口 P99 从 480ms 降到 210ms。参与库存扣减幂等、消息重试和告警看板建设。',
  '["Java","Spring Boot","MySQL","Redis","RabbitMQ","Docker"]',
  '[{"name":"订单履约服务","description":"负责接口、异步任务与库存幂等，日常峰值约 1200 请求/秒。"},{"name":"查询性能治理","description":"通过索引调整和批量查询将核心接口 P99 从 480ms 降到 210ms。"}]',
  '2026-09-03 09:00:00'
);
SET @demo_resume_id = LAST_INSERT_ID();

SET @q1 = '请先介绍你在订单履约服务中负责的范围，以及你如何判断改造是否有效。';
SET @a1 = '我负责下单后的履约接口和异步任务。改造前先记录接口 P95、P99 和失败率，完成索引与批量查询调整后，核心接口 P99 从 480ms 降到 210ms，错误率保持在千分之一以内。';
SET @h1 = '结果和个人职责都清楚，可以再说明数据采集周期。';
SET @q2 = '同一个支付回调重复到达时，你如何保证订单状态只推进一次？';
SET @a2 = '我会用支付单号作为幂等键，先插入带唯一索引的处理记录，再在同一事务里按当前状态更新订单。重复请求命中唯一键后读取已有结果，不再重复发履约消息。';
SET @h2 = '幂等键和事务边界明确，还可以补充首次处理失败后的重试状态。';
SET @q3 = '如果数据库事务提交成功，但消息发布失败，你会怎样恢复？';
SET @a3 = '我会在本地事务中同时写出站消息，由后台任务扫描未发布记录并重试；消费者仍按业务键去重。以前的项目只看重试成功率，没有明确统计最长恢复时间，这是我会补上的指标。';
SET @h3 = '恢复路径合理，但最长恢复时间和积压告警阈值仍需量化。';
SET @q4 = '如果下周接手这条链路，你会优先补哪一项可靠性验证？';
SET @a4 = '我会先做消息中间件短时不可用的演练，记录积压量、恢复耗时和重复消费比例，再据此设置告警阈值，并验证人工补偿入口确实可用。';
SET @h4 = '收尾具体，后续应把恢复目标写进演练验收标准。';

INSERT INTO `interview_session` (
  `account_id`, `resume_id`, `position_id`, `target_position`, `model_execution_snapshot_id`,
  `status`, `summary`, `summary_report`, `jd_text`, `created_at`
) VALUES (
  @demo_account_id, @demo_resume_id, @position_java_id, 'Java 后端工程师', @demo_snapshot_id,
  'finished', '围绕订单幂等、消息恢复与可观测性完成四个阶段。',
  JSON_OBJECT(
    'summary', JSON_OBJECT('fitAssessment', '具备中级 Java 后端岗位所需的事务、幂等和异步处理经验。', 'actionRecommendation', '可进入下一轮，并重点验证故障演练与容量分析。', 'overallRisk', '恢复流程完整，但恢复时间目标和积压阈值缺少历史量化。'),
    'scores', JSON_OBJECT('technical', 6, 'expression', 7, 'logic', 6, 'overall', 6.3),
    'stagePerformances', JSON_ARRAY(
      JSON_OBJECT('stageName', 'warmup', 'score', 7, 'summary', '职责和性能结果表达清楚。', 'positiveSignals', JSON_ARRAY('说明了负责范围和 P99 改善'), 'negativeSignals', JSON_ARRAY('数据采集周期未说明'), 'improvementSuggestions', JSON_ARRAY('补充指标观察窗口')),
      JSON_OBJECT('stageName', 'technical', 'score', 7, 'summary', '能够给出可落地的幂等方案。', 'positiveSignals', JSON_ARRAY('使用唯一键和事务状态推进'), 'negativeSignals', JSON_ARRAY('首次失败状态处理略简略'), 'improvementSuggestions', JSON_ARRAY('补充失败重试状态机')),
      JSON_OBJECT('stageName', 'deep_dive', 'score', 6, 'summary', '理解事务消息恢复路径。', 'positiveSignals', JSON_ARRAY('提出出站消息和消费去重'), 'negativeSignals', JSON_ARRAY('未量化最长恢复时间'), 'improvementSuggestions', JSON_ARRAY('定义恢复时间和积压阈值')),
      JSON_OBJECT('stageName', 'closing', 'score', 6, 'summary', '能将改进方向落到演练。', 'positiveSignals', JSON_ARRAY('提出中间件故障演练'), 'negativeSignals', JSON_ARRAY('尚未给出验收目标值'), 'improvementSuggestions', JSON_ARRAY('为演练设定可验证目标'))
    ),
    'questionReviews', JSON_ARRAY(
      JSON_OBJECT('stageName', 'warmup', 'question', @q1, 'answerSummary', @a1, 'score', 7, 'scoringReason', @h1, 'improvementSuggestion', '补充性能数据的采集周期和样本量。'),
      JSON_OBJECT('stageName', 'technical', 'question', @q2, 'answerSummary', @a2, 'score', 7, 'scoringReason', @h2, 'improvementSuggestion', '说明首次处理失败时幂等记录如何回到可重试状态。'),
      JSON_OBJECT('stageName', 'deep_dive', 'question', @q3, 'answerSummary', @a3, 'score', 6, 'scoringReason', @h3, 'improvementSuggestion', '给出最长恢复时间、积压阈值和人工介入条件。'),
      JSON_OBJECT('stageName', 'closing', 'question', @q4, 'answerSummary', @a4, 'score', 6, 'scoringReason', @h4, 'improvementSuggestion', '把恢复目标写成故障演练的通过条件。')
    ),
    'strengths', JSON_ARRAY('能说明事务和幂等边界', '性能数据表达具体'),
    'weaknesses', JSON_ARRAY('故障恢复量化：尚未定义最长恢复时间和积压告警阈值。'),
    'trainingPlan', JSON_OBJECT('threeDay', JSON_ARRAY('整理一次消息发布失败的恢复时序图'), 'sevenDay', JSON_ARRAY('完成带恢复时间指标的故障演练'), 'nextInterviewFocus', JSON_ARRAY('异步链路恢复目标与告警设计')),
    'finalAdvice', '保持当前工程化表达，并用恢复时间、积压量和人工介入条件补全可靠性论证。'
  ),
  '负责高并发交易链路，要求具备 MySQL、Redis、消息队列与故障恢复经验。',
  '2026-09-03 10:00:00'
);
SET @demo_session_id = LAST_INSERT_ID();

INSERT INTO `interview_contract` (
  `account_id`, `session_id`, `resume_id`, `position_id`, `target_position`, `jd_text`,
  `model_execution_snapshot_id`, `model`, `reasoning_level`, `workflow_version`,
  `capability_versions_json`, `rubric_json`, `context_snapshot_id`, `context_snapshot_json`, `frozen_at`
) VALUES (
  @demo_account_id, @demo_session_id, @demo_resume_id, @position_java_id, 'Java 后端工程师',
  '负责高并发交易链路，要求具备 MySQL、Redis、消息队列与故障恢复经验。',
  @demo_snapshot_id, 'deepseek-v4-pro', 'AUTO', 'interview-chat',
  JSON_OBJECT('modelCatalog', '2026-09-03', 'chatPrompt', 'interview.chat', 'judgePrompt', 'interview.judge', 'reportPrompt', 'interview.report', 'summaryPrompt', 'interview.summary'),
  JSON_OBJECT('scoreMin', 1, 'scoreMax', 10, 'hintMaxLength', 255),
  '9b2f1f4e-18e4-4c7f-9f2d-6f0f4f2f7a11',
  JSON_OBJECT(
    'documents', JSON_ARRAY(
      'Java 后端开发，4 年经验。技能：Java、Spring Boot、MySQL、Redis、RabbitMQ、Docker。项目：负责订单履约服务的接口与异步任务，日常峰值约 1200 请求/秒；通过索引调整和批量查询将核心接口 P99 从 480ms 降到 210ms。参与库存扣减幂等、消息重试和告警看板建设。',
      '负责高并发交易链路，要求具备 MySQL、Redis、消息队列与故障恢复经验。'
    ),
    'prompts', JSON_OBJECT(
      'chat', (SELECT system_prompt FROM position_template WHERE id = @position_java_id),
      'judge', '你是严谨的面试评分助手。只输出 JSON，score 为 1-10 整数，hint 为不超过 255 字的改进建议。',
      'report', '你是严谨的面试评估助手。只依据已确认评分生成结构化 JSON 报告，不得为 UNSCORED 回答编造分数。',
      'summary', '你是面试总结助手。直接输出不超过 200 字的第三人称摘要，并移除个人隐私信息。'
    )
  ),
  '2026-09-03 10:00:00'
);

INSERT INTO `interview_stage` (`session_id`, `stage_name`, `boundary_seq`, `awaiting_answer`, `started_at`, `ended_at`) VALUES
(@demo_session_id, 'warmup', 0, FALSE, '2026-09-03 10:00:00', '2026-09-03 10:08:00'),
(@demo_session_id, 'technical', 3, FALSE, '2026-09-03 10:08:00', '2026-09-03 10:16:00'),
(@demo_session_id, 'deep_dive', 6, FALSE, '2026-09-03 10:16:00', '2026-09-03 10:25:00'),
(@demo_session_id, 'closing', 9, FALSE, '2026-09-03 10:25:00', '2026-09-03 10:31:00');

INSERT INTO `interview_message` (`session_id`, `role`, `content`, `seq_num`, `score`, `hint`, `assessment_status`, `created_at`) VALUES
(@demo_session_id, 'system', (SELECT system_prompt FROM position_template WHERE id = @position_java_id), 0, NULL, NULL, NULL, '2026-09-03 10:00:00'),
(@demo_session_id, 'assistant', @q1, 1, NULL, NULL, NULL, '2026-09-03 10:01:00'),
(@demo_session_id, 'user', @a1, 2, 7, @h1, 'SCORED', '2026-09-03 10:04:00'),
(@demo_session_id, 'system', '面试已进入技术问答阶段，请围绕岗位核心技术栈和工程实践追问。', 3, NULL, NULL, NULL, '2026-09-03 10:08:00'),
(@demo_session_id, 'assistant', @q2, 4, NULL, NULL, NULL, '2026-09-03 10:09:00'),
(@demo_session_id, 'user', @a2, 5, 7, @h2, 'SCORED', '2026-09-03 10:13:00'),
(@demo_session_id, 'system', '面试已进入深挖阶段，请针对回答中的边界与失败路径继续追问。', 6, NULL, NULL, NULL, '2026-09-03 10:16:00'),
(@demo_session_id, 'assistant', @q3, 7, NULL, NULL, NULL, '2026-09-03 10:17:00'),
(@demo_session_id, 'user', @a3, 8, 6, @h3, 'SCORED', '2026-09-03 10:22:00'),
(@demo_session_id, 'system', '面试已进入收尾阶段，请用总结性问题结束本场面试。', 9, NULL, NULL, NULL, '2026-09-03 10:25:00'),
(@demo_session_id, 'assistant', @q4, 10, NULL, NULL, NULL, '2026-09-03 10:26:00'),
(@demo_session_id, 'user', @a4, 11, 6, @h4, 'SCORED', '2026-09-03 10:30:00'),
(@demo_session_id, 'assistant', '感谢你的回答。本场面试到此结束，我们会结合各轮表现生成评估报告。', 12, NULL, NULL, NULL, '2026-09-03 10:31:00');

UPDATE `interview_message` assistant
JOIN (
  SELECT follow_up.`id`, (
    SELECT answer.`id`
    FROM `interview_message` answer
    WHERE answer.`session_id` = follow_up.`session_id`
      AND answer.`role` = 'user'
      AND answer.`seq_num` < follow_up.`seq_num`
    ORDER BY answer.`seq_num` DESC
    LIMIT 1
  ) AS `answer_id`
  FROM `interview_message` follow_up
  WHERE follow_up.`session_id` = @demo_session_id AND follow_up.`role` = 'assistant'
) lineage ON lineage.`id` = assistant.`id`
SET assistant.`reply_to_message_id` = lineage.`answer_id`;

INSERT INTO `interview_turn` (`account_id`, `session_id`, `user_message_id`, `assistant_message_id`, `status`, `started_at`, `completed_at`)
SELECT @demo_account_id, candidate.`session_id`, candidate.`id`, follow_up.`id`,
  CASE WHEN follow_up.`id` IS NULL THEN 'STARTED' ELSE 'COMPLETED' END,
  candidate.`created_at`, follow_up.`created_at`
FROM `interview_message` candidate
LEFT JOIN `interview_message` follow_up ON follow_up.`reply_to_message_id` = candidate.`id`
WHERE candidate.`session_id` = @demo_session_id AND candidate.`role` = 'user';

INSERT INTO `interview_assessment` (`account_id`, `turn_id`, `user_message_id`, `status`, `score`, `hint`, `error`, `assessed_at`)
SELECT turn.`account_id`, turn.`id`, turn.`user_message_id`, 'SCORED', candidate.`score`, candidate.`hint`, NULL, candidate.`created_at`
FROM `interview_turn` turn
JOIN `interview_message` candidate ON candidate.`id` = turn.`user_message_id`
WHERE turn.`session_id` = @demo_session_id;

INSERT INTO `score_history` (`account_id`, `session_id`, `technical_score`, `expression_score`, `logic_score`, `created_at`)
VALUES (@demo_account_id, @demo_session_id, 6, 7, 6, '2026-09-03 10:32:00');

INSERT INTO `account_weakness` (`account_id`, `session_id`, `category`, `description`, `created_at`)
VALUES (@demo_account_id, @demo_session_id, '故障恢复量化', '尚未定义最长恢复时间和积压告警阈值。', '2026-09-03 10:33:00');
