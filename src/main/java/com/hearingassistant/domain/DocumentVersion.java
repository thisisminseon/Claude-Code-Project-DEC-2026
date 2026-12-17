package com.hearingassistant.domain;

/**
 * A stored revision of an input document.
 *
 * @param createdNow false when the content was unchanged and the latest version was reused
 */
public record DocumentVersion(
        long id,
        long documentId,
        String title,
        int versionNo,
        String contentHash,
        boolean createdNow) {
}
