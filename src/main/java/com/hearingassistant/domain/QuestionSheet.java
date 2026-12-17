package com.hearingassistant.domain;

import java.time.LocalDateTime;
import java.util.List;

/** Everything needed to render the question sheet of one analysis run. */
public record QuestionSheet(
        long runId,
        String documentTitle,
        int versionNo,
        String generator,
        LocalDateTime generatedAt,
        List<Row> rows) {

    public QuestionSheet {
        rows = List.copyOf(rows);
    }

    /** One question as shown on the sheet. Finding fields are null for questions without a phrase. */
    public record Row(
            int questionNo,
            String priorityCode,
            String priorityLabelJa,
            String priorityShortJa,
            String categoryNameJa,
            Integer lineNo,
            String matchedText,
            String contextText,
            String questionJa,
            List<Option> options,
            String backgroundJa,
            String impactJa) {

        public Row {
            options = List.copyOf(options);
        }
    }

    /** A choice such as "A" / "既存仕様をそのまま踏襲する". */
    public record Option(String label, String textJa) {
    }
}
