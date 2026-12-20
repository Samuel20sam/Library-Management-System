package com.airtribe.library.cli;

/** The input stream ended (Ctrl+Z / Ctrl+D, or the end of a script): the menu stops cleanly. */
public class InputClosedException extends RuntimeException {

    public InputClosedException() {
        super("input closed");
    }

    public InputClosedException(Throwable cause) {
        super("input closed", cause);
    }
}
