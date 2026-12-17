package com.hearingassistant.domain;

/**
 * A detection rule loaded from the {@code ambiguity_rules} table.
 *
 * <p>The *Ja template fields may contain the placeholders {@code {matched}} and {@code {context}}.
 */
public record AmbiguityRule(
        long id,
        String code,
        String categoryCode,
        String categoryNameJa,
        String pattern,
        String priorityCode,
        String descriptionJa,
        String questionTemplateJa,
        String optionAJa,
        String optionBJa,
        String backgroundJa,
        String impactJa) {
}
