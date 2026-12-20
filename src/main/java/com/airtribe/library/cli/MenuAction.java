package com.airtribe.library.cli;

/** Command pattern: one menu entry, a label and the code it runs. */
public record MenuAction(String label, Runnable command) {
}
