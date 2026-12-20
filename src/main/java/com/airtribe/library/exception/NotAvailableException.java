package com.airtribe.library.exception;

/** No copy can be lent right now. The message says where copies are, or suggests a reservation. */
public class NotAvailableException extends LibraryException {

    public NotAvailableException(String message) {
        super("NOT_AVAILABLE", message);
    }
}
