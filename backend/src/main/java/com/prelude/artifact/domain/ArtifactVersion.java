package com.prelude.artifact.domain;

import lombok.Value;

import java.time.LocalDateTime;

@Value
public class ArtifactVersion {

    private Long id;
    private Long artifactId;
    private Integer versionNumber;
    private Long assetId;
    private String provenanceJson;
    private LocalDateTime createdAt;
}
