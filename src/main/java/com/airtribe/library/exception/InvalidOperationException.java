package com.airtribe.library.exception;

/** The request is not allowed in the current state, for example returning a copy that is not on loan. */
public class InvalidOperationException extends LibraryException {

    public InvalidOperationException(String message) {
        super("INVALID_OPERATION", message);
    }
}
