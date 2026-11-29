package com.prelude.interview.infrastructure;

import com.prelude.interview.infrastructure.persistence.InterviewAssessmentEntity;
import com.prelude.interview.infrastructure.persistence.InterviewAssessmentMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MybatisInterviewAssessmentRepositoryTest {

    @Test
    void pendingAssessmentBindsTheUserMessageId() {
        InterviewAssessmentMapper mapper = mock(InterviewAssessmentMapper.class);
        when(mapper.insertPendingForUserMessage(any())).thenReturn(1);
        MybatisInterviewAssessmentRepository repository = new MybatisInterviewAssessmentRepository(mapper);

        assertThat(repository.addPendingForUserMessage(41L)).isOne();

        ArgumentCaptor<InterviewAssessmentEntity> entity =
            ArgumentCaptor.forClass(InterviewAssessmentEntity.class);
        verify(mapper).insertPendingForUserMessage(entity.capture());
        assertThat(entity.getValue().getUserMessageId()).isEqualTo(41L);
    }
}
