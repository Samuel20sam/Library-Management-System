package com.airtribe.library.exception;

/**
 * The parent of every business-rule failure. Each subclass has a short code, so the menu can
 * print {@code Error [LIMIT_EXCEEDED]: ...} and the logs can be searched by code. These are
 * unchecked: they describe a refused request, not a programming error the caller must handle.
 */
public abstract class LibraryException extends RuntimeException {

    private final String code;

    protected LibraryException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
