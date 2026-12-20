package com.airtribe.library.exception;

import java.util.List;
import java.util.stream.Collectors;

/** The input breaks one or more rules. Every broken rule is listed, not just the first. */
public class ValidationException extends LibraryException {

    private final List<FieldError> errors;

    public ValidationException(List<FieldError> errors) {
        super("VALIDATION_ERROR", "Validation failed: "
                + errors.stream().map(FieldError::toString).collect(Collectors.joining("; ")));
        this.errors = List.copyOf(errors);
    }

    public ValidationException(String field, String issue) {
        this(List.of(new FieldError(field, issue)));
    }

    public List<FieldError> getErrors() {
        return errors;
    }
}
