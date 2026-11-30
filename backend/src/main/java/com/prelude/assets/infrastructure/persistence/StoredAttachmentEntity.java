package com.prelude.assets.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("attachment")
public class StoredAttachmentEntity {

    private Long id;
    private Long accountId;
    private Long assetId;
    private String fileName;
    private String extractedText;
    private String scopeType;
    private Long scopeId;
    private LocalDateTime createdAt;
}
