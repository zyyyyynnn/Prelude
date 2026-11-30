package com.prelude.artifact.api;

public interface ArtifactCommandApi {

    /**
     * Publishes the next immutable version of the artifact identified by
     * (accountId, kind), creating the artifact on first publish.
     */
    ArtifactVersionRef publishVersion(PublishVersionCommand command);

    record PublishVersionCommand(
        Long accountId,
        String kind,
        Long assetId,
        String provenanceJson
    ) {
    }
}
