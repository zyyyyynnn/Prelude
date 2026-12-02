package com.prelude.jobs.integration;

public interface JobQuery {

    BackgroundJobMessages.BackgroundJobView view(String jobId, Long accountId);
}
