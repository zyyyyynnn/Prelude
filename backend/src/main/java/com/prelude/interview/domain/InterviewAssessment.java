package com.prelude.interview.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class InterviewAssessment {

    private Long id;
    private Long accountId;
    private Long turnId;
    private Long userMessageId;
    private InterviewAssessmentStatus status;
    private Integer score;
    private String hint;
    private String error;
    private LocalDateTime assessedAt;
}
