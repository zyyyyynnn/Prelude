package com.prelude.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.scheduling.annotation.EnableScheduling;

class SchedulingEnabledTest {

    @Test
    void theApplicationEnablesScheduling() {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(EnableScheduling.class));

        assertThat(scanner.findCandidateComponents("com.prelude"))
            .as("a configuration under com.prelude must carry @EnableScheduling, or the "
                + "job-lease recovery and publication resubmission passes never run")
            .isNotEmpty();
    }
}
