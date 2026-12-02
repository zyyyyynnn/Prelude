package com.prelude.artifact.api;

public interface ArtifactCommandApi {

    ArtifactVersionRef publishVersion(PublishVersionCommand command);

    record PublishVersionCommand(
        Long accountId,
        String kind,
        Long assetId,
        String provenanceJson
    ) {
    }
}
