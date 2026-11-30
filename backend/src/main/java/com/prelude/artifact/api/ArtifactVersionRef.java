package com.prelude.artifact.api;

public record ArtifactVersionRef(
    Long artifactId,
    Long versionId,
    int versionNumber,
    AssetRefView asset
) {
}
