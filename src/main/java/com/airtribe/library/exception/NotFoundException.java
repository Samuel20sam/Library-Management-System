package com.airtribe.library.exception;

/** No book, patron, copy, loan, branch, reservation or transfer has that ID. */
public class NotFoundException extends LibraryException {

    public NotFoundException(String entity, String id) {
        super("NOT_FOUND", entity + " " + id + " not found");
    }
}
