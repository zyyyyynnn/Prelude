package com.prelude.artifact.domain;

import java.util.List;

public interface ReportParser {

    InterviewReportDraft parseDraft(String content);

    <T> List<T> parseItems(String content, Class<T> itemType);
}
