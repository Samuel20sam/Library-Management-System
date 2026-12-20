package com.airtribe.library.exception;

/** A membership limit was reached: too many books out, or too many renewals. */
public class LimitExceededException extends LibraryException {

    public LimitExceededException(String message) {
        super("LIMIT_EXCEEDED", message);
    }
}
