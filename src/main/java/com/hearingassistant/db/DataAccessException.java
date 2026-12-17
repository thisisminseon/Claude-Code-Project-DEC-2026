package com.hearingassistant.db;

import com.hearingassistant.AppException;

/** Unchecked wrapper for database failures. The message is shown to the user, so it is Japanese. */
public class DataAccessException extends AppException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
