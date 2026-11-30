package com.prelude.artifact.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ArtifactVersionMapper extends BaseMapper<ArtifactVersionEntity> {

    @Select("SELECT COALESCE(MAX(version_number), 0) FROM artifact_version WHERE artifact_id = #{artifactId}")
    int highestVersionNumber(@Param("artifactId") Long artifactId);
}
