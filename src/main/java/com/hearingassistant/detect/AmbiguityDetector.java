package com.hearingassistant.detect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.hearingassistant.AppException;
import com.hearingassistant.domain.AmbiguityRule;
import com.hearingassistant.domain.Detection;

/**
 * Rule-based detector of ambiguous Japanese expressions.
 *
 * <p>Deliberately deterministic: the same input and rules always give the same result, which
 * makes the output explainable ("this rule matched here") and easy to test.
 *
 * <ul>
 *   <li>Works line by line; Markdown list/heading markers are ignored.</li>
 *   <li>Fenced code blocks (```) are skipped.</li>
 *   <li>When matches overlap on a line, the longest one wins (e.g. 同等 over 等).</li>
 * </ul>
 */
public final class AmbiguityDetector {

    /** Characters kept on each side of a match when building the excerpt. */
    private static final int EXCERPT_RADIUS = 20;
    private static final String ELLIPSIS = "…";

    /** Leading Markdown markers such as "## ", "- ", "1. " and "> ". */
    private static final Pattern MARKDOWN_PREFIX =
            Pattern.compile("^\\s*(?:(?:#{1,6}|[-*+]|\\d+[.)]|>)\\s+)*");

    private record CompiledRule(int order, AmbiguityRule rule, Pattern pattern) {
    }

    private record Candidate(CompiledRule rule, int start, int end) {
        int length() {
            return end - start;
        }
    }

    private final List<CompiledRule> rules;

    public AmbiguityDetector(List<AmbiguityRule> rules) {
        List<CompiledRule> compiled = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            compiled.add(compile(i, rules.get(i)));
        }
        this.rules = List.copyOf(compiled);
    }

    private static CompiledRule compile(int order, AmbiguityRule rule) {
        try {
            return new CompiledRule(order, rule, Pattern.compile(rule.pattern()));
        } catch (PatternSyntaxException e) {
            throw new AppException(
                    "検出ルール「%s」の正規表現が不正です：%s".formatted(rule.code(), e.getDescription()), e);
        }
    }

    /** Detects ambiguous phrases in the whole text, ordered by position. */
    public List<Detection> detect(String text) {
        List<Detection> detections = new ArrayList<>();
        String[] lines = text.split("\\R", -1);
        boolean inCodeBlock = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.strip().startsWith("```")) {
                inCodeBlock = !inCodeBlock;
                continue;
            }
            if (!inCodeBlock) {
                detections.addAll(detectInLine(line, i + 1));
            }
        }
        return detections;
    }

    private List<Detection> detectInLine(String rawLine, int lineNo) {
        Matcher prefix = MARKDOWN_PREFIX.matcher(rawLine);
        int offset = prefix.lookingAt() ? prefix.end() : 0;
        String body = rawLine.substring(offset).stripTrailing();
        if (body.isEmpty()) {
            return List.of();
        }

        List<Candidate> candidates = new ArrayList<>();
        for (CompiledRule rule : rules) {
            Matcher m = rule.pattern().matcher(body);
            while (m.find()) {
                if (m.end() > m.start()) {
                    candidates.add(new Candidate(rule, m.start(), m.end()));
                }
            }
        }
        candidates.sort(Comparator.comparingInt(Candidate::start)
                .thenComparing(Comparator.comparingInt(Candidate::length).reversed())
                .thenComparingInt(c -> c.rule().order()));

        List<Detection> result = new ArrayList<>();
        int coveredUntil = -1;
        for (Candidate c : candidates) {
            if (c.start() < coveredUntil) {
                continue; // overlaps a longer or earlier match
            }
            coveredUntil = c.end();
            result.add(new Detection(
                    c.rule().rule(),
                    lineNo,
                    offset + c.start() + 1,
                    body.substring(c.start(), c.end()),
                    body,
                    excerpt(body, c.start(), c.end())));
        }
        return result;
    }

    /**
     * Returns the part of the sentence around a match, limited to {@link #EXCERPT_RADIUS}
     * characters on each side and never crossing a "。". When the text must be cut, the cut is
     * moved to a "、" if possible so that words are not split. Cut parts are marked with "…".
     */
    static String excerpt(String line, int start, int end) {
        int sentenceStart = line.lastIndexOf('。', start - 1) + 1;
        int sentenceEndIndex = line.indexOf('。', end);
        int sentenceEnd = sentenceEndIndex < 0 ? line.length() : sentenceEndIndex;

        int from = Math.max(sentenceStart, start - EXCERPT_RADIUS);
        if (from > sentenceStart) {
            int comma = line.indexOf('、', from);
            if (comma >= 0 && comma < start) {
                from = comma + 1;
            }
        }
        int to = Math.min(sentenceEnd, end + EXCERPT_RADIUS);
        if (to < sentenceEnd) {
            int comma = line.lastIndexOf('、', to - 1);
            if (comma >= end) {
                to = comma;
            }
        }

        String text = line.substring(from, to).strip();
        if (from > sentenceStart) {
            text = ELLIPSIS + text;
        }
        if (to < sentenceEnd) {
            text = text + ELLIPSIS;
        }
        return text;
    }
}
