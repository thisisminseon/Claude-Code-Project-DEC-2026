package com.hearingassistant.domain;

/**
 * One ambiguous phrase found in a document.
 *
 * @param rule        rule that matched
 * @param lineNo      1-based line number in the source file
 * @param columnNo    1-based column of the match in the source line
 * @param matchedText the phrase itself (e.g. 適宜)
 * @param lineText    the whole line without Markdown markers; stored as context
 * @param excerpt     a short excerpt around the phrase, used inside question sentences
 */
public record Detection(
        AmbiguityRule rule,
        int lineNo,
        int columnNo,
        String matchedText,
        String lineText,
        String excerpt) {
}
