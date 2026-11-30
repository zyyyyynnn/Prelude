package com.prelude.artifact.application.port;

import com.prelude.artifact.domain.Artifact;
import com.prelude.artifact.domain.ArtifactVersion;

import java.util.List;
import java.util.Optional;

public interface ArtifactRepository {

    Optional<Artifact> find(Long accountId, String kind);

    Artifact findById(Long artifactId);

    void add(Artifact artifact);

    ArtifactVersion addVersion(ArtifactVersion version);

    int highestVersionNumber(Long artifactId);

    List<ArtifactVersion> listVersions(Long artifactId);
}
