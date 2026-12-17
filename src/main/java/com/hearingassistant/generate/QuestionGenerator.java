package com.hearingassistant.generate;

import java.util.List;

import com.hearingassistant.domain.Detection;
import com.hearingassistant.domain.QuestionDraft;

/**
 * Turns detected phrases into question drafts.
 *
 * <p>Implementations:
 * <ul>
 *   <li>{@link TemplateQuestionGenerator}: offline, fills the templates stored with each rule.</li>
 *   <li>ClaudeQuestionGenerator (planned): asks the Claude API for context-aware wording.</li>
 * </ul>
 */
public interface QuestionGenerator {

    /** Identifier stored in analysis_runs.generator ("TEMPLATE" or "CLAUDE"). */
    String name();

    /**
     * Generates one draft per detection.
     *
     * @param documentContent full text of the document, available for context-aware generators
     * @param detections      detected phrases
     * @return drafts in the same order and of the same size as {@code detections}
     */
    List<QuestionDraft> generate(String documentContent, List<Detection> detections);
}
