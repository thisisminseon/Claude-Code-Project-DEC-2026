package com.hearingassistant;

/**
 * Base class for expected errors whose message can be shown to the user as is.
 *
 * <p>Messages must be written in Japanese because every user of this tool is Japanese.
 * Unexpected errors (any other exception) are reported with a stack trace instead.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
