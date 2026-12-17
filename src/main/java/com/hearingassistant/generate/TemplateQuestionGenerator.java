package com.hearingassistant.generate;

import java.util.List;

import com.hearingassistant.domain.AmbiguityRule;
import com.hearingassistant.domain.Detection;
import com.hearingassistant.domain.QuestionDraft;

/**
 * Offline generator: fills the Japanese templates stored with each rule.
 * Works without network access or an API key, so the tool can always be demoed.
 */
public final class TemplateQuestionGenerator implements QuestionGenerator {

    public static final String NAME = "TEMPLATE";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<QuestionDraft> generate(String documentContent, List<Detection> detections) {
        return detections.stream().map(TemplateQuestionGenerator::fromTemplate).toList();
    }

    private static QuestionDraft fromTemplate(Detection d) {
        AmbiguityRule rule = d.rule();
        return new QuestionDraft(
                rule.priorityCode(),
                fill(rule.questionTemplateJa(), d),
                List.of(fill(rule.optionAJa(), d), fill(rule.optionBJa(), d)),
                fill(rule.backgroundJa(), d),
                fill(rule.impactJa(), d));
    }

    /** Replaces {matched} and {context} placeholders. */
    static String fill(String template, Detection d) {
        return template
                .replace("{matched}", d.matchedText())
                .replace("{context}", d.excerpt());
    }
}
