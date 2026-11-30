package com.prelude.interview.infrastructure;

import com.prelude.interview.domain.AssessmentStatus;
import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.infrastructure.persistence.InterviewMessageEntity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewMessageEntityTest {

    @Test
    void newUserMessagesDefaultToPendingWhileOtherRolesRemainNull() {
        InterviewMessage user = new InterviewMessage();
        user.setRole("user");
        InterviewMessage assistant = new InterviewMessage();
        assistant.setRole("assistant");
        InterviewMessage system = new InterviewMessage();
        system.setRole("system");

        assertThat(InterviewMessageEntity.of(user).getAssessmentStatus()).isEqualTo(AssessmentStatus.PENDING);
        assertThat(InterviewMessageEntity.of(assistant).getAssessmentStatus()).isNull();
        assertThat(InterviewMessageEntity.of(system).getAssessmentStatus()).isNull();
    }

    @Test
    void entityMappingPreservesAssessmentState() {
        InterviewMessage message = new InterviewMessage();
        message.setAssessmentStatus(AssessmentStatus.UNSCORED);
        message.setAssessmentError("invalid judge output");

        InterviewMessage restored = InterviewMessageEntity.of(message).toDomain();

        assertThat(restored.getAssessmentStatus()).isEqualTo(AssessmentStatus.UNSCORED);
        assertThat(restored.getAssessmentError()).isEqualTo("invalid judge output");
    }
}
