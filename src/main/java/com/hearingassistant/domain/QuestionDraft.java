package com.hearingassistant.domain;

import java.util.List;
import java.util.Objects;

/**
 * A drafted question before it is stored.
 *
 * <p>Enforces quality rule #1 of the project: never ask an open question; always offer
 * at least two concrete options (A案 / B案).
 */
public record QuestionDraft(
        String priorityCode,
        String questionJa,
        List<String> optionsJa,
        String backgroundJa,
        String impactJa) {

    public static final int MIN_OPTIONS = 2;

    public QuestionDraft {
        Objects.requireNonNull(priorityCode, "priorityCode");
        Objects.requireNonNull(questionJa, "questionJa");
        Objects.requireNonNull(backgroundJa, "backgroundJa");
        Objects.requireNonNull(impactJa, "impactJa");
        optionsJa = List.copyOf(optionsJa);
        if (optionsJa.size() < MIN_OPTIONS) {
            throw new IllegalArgumentException(
                    "質問には選択肢を" + MIN_OPTIONS + "つ以上設定してください：" + questionJa);
        }
    }
}
