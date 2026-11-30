package com.prelude.assets.infrastructure;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.prelude.assets.infrastructure.persistence.AttachmentMapper;
import com.prelude.assets.infrastructure.persistence.StoredAttachmentEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MybatisAttachmentStorageTest {

    @Test
    void unboundBatchLookupOrdersRowsById() {
        TableInfoHelper.initTableInfo(
            new MapperBuilderAssistant(new MybatisConfiguration(), ""), StoredAttachmentEntity.class);
        AttachmentMapper mapper = mock(AttachmentMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of());
        MybatisAttachmentStorage storage = new MybatisAttachmentStorage(mapper);

        storage.findUnboundOwned(7L, List.of(9L, 3L));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<StoredAttachmentEntity>> query =
            ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(query.capture());
        assertThat(query.getValue().getSqlSegment()).contains("ORDER BY id ASC");
    }
}
