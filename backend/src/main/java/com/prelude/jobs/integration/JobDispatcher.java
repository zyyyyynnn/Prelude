package com.prelude.jobs.integration;

public interface JobDispatcher {

    BackgroundJobMessages.BackgroundJobRef request(BackgroundJobMessages.BackgroundJobRequest request);

    BackgroundJobMessages.BackgroundJobView cancel(String jobId, Long accountId);
}
