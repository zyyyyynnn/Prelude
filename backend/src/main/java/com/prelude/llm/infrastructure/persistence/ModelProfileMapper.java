package com.prelude.llm.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Update;

public interface ModelProfileMapper extends BaseMapper<ModelProfileEntity> {

    @Insert("""
        INSERT INTO model_profile (
          account_id, provider, model, custom_endpoint_url, reasoning_level,
          effective_parameters_json, model_capability_json, fallback_capabilities_json,
          credential_id, created_at, updated_at
        ) VALUES (
          #{accountId}, #{provider}, #{model}, #{customEndpointUrl}, #{reasoningLevel},
          #{effectiveParametersJson}, #{modelCapabilityJson}, #{fallbackCapabilitiesJson},
          #{credentialId}, NOW(), NOW()
        )
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertProfile(ModelProfileEntity profile);

    @Update("""
        UPDATE model_profile SET
          provider = #{provider},
          model = #{model},
          custom_endpoint_url = #{customEndpointUrl},
          reasoning_level = #{reasoningLevel},
          effective_parameters_json = #{effectiveParametersJson},
          model_capability_json = #{modelCapabilityJson},
          fallback_capabilities_json = #{fallbackCapabilitiesJson},
          credential_id = #{credentialId}
        WHERE id = #{id}
        """)
    int updateProfile(ModelProfileEntity profile);
}
