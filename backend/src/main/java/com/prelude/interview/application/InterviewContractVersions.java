package com.prelude.interview.application;

import com.prelude.llm.api.PromptIds;

public final class InterviewContractVersions {

    public static final String WORKFLOW = "interview-chat";
    public static final String CHAT_PROMPT = PromptIds.CHAT;
    public static final String JUDGE_PROMPT = PromptIds.JUDGE;
    public static final String REPORT_PROMPT = PromptIds.REPORT;
    public static final String SUMMARY_PROMPT = PromptIds.SUMMARY;

    private InterviewContractVersions() {
    }
}
