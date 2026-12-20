package com.airtribe.library.exception;

/** One problem with one input field, for example {@code title: must not be empty}. */
public record FieldError(String field, String issue) {

    @Override
    public String toString() {
        return field + " " + issue;
    }
}
