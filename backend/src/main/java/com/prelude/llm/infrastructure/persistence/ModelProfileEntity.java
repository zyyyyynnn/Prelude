package com.prelude.llm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("model_profile")
public class ModelProfileEntity {

    private Long id;
    private Long accountId;
    private String provider;
    private String model;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long credentialId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String customEndpointUrl;
    private String reasoningLevel;
    private String effectiveParametersJson;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String modelCapabilityJson;
    private String fallbackCapabilitiesJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
