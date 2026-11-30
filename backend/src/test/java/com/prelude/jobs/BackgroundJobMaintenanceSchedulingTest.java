package com.prelude.jobs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "PRELUDE_MYSQL_SMOKE", matches = "true")
@SpringBootTest(properties = {
    "prelude.jobs.scheduling-enabled=true",
    "prelude.jobs.report.consumer-enabled=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BackgroundJobMaintenanceSchedulingTest {

    @Autowired
    private ScheduledAnnotationBeanPostProcessor scheduling;

    @Test
    void bothMaintenancePassesAreScheduled() {
        var registered = scheduling.getScheduledTasks().stream()
            .map(task -> task.getTask())
            .map(String::valueOf)
            .toList();

        assertThat(registered)
            .as("stale-lease recovery and publication resubmission must both be scheduled")
            .contains(
                "com.prelude.jobs.infrastructure.BackgroundJobMaintenanceScheduler.recoverStaleRunning",
                "com.prelude.jobs.infrastructure.BackgroundJobMaintenanceScheduler.resubmitIncompletePublications");
    }
}
