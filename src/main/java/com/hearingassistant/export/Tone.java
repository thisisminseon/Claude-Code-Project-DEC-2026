package com.hearingassistant.export;

/** Which message styles to include in the question sheet. */
public enum Tone {
    /** Short version for chat tools (Slack / Teams). */
    CHAT,
    /** Formal version for e-mail and regular meetings. */
    MAIL,
    /** Both versions. */
    BOTH;

    boolean includesChat() {
        return this == CHAT || this == BOTH;
    }

    boolean includesMail() {
        return this == MAIL || this == BOTH;
    }
}
