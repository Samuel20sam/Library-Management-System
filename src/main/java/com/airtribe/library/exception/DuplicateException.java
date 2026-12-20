package com.airtribe.library.exception;

/** The same ISBN, email, branch name or reservation already exists. */
public class DuplicateException extends LibraryException {

    public DuplicateException(String message) {
        super("DUPLICATE", message);
    }
}
