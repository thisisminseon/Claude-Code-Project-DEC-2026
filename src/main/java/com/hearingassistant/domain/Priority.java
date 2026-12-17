package com.hearingassistant.domain;

/** A row of the {@code priorities} master table (e.g. MUST / 必須-開発ブロッカー / 必須). */
public record Priority(String code, String labelJa, String shortJa, int sortOrder) {
}
