package com.airtribe.library.event;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Something that happened, as told to every {@link LibraryEventListener}.
 *
 * @param type          what happened
 * @param timestamp     the library's date and time when it happened
 * @param message       a description for staff and the log
 * @param patronId      the patron it concerns, or null
 * @param isbn          the book it concerns, or null
 * @param patronNotice  what to tell the patron, or null when the patron needs no notification
 */
public record LibraryEvent(LibraryEventType type, LocalDateTime timestamp, String message,
                           String patronId, String isbn, String patronNotice) {

    public LibraryEvent {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(message, "message");
    }

    public boolean hasPatronNotice() {
        return patronId != null && patronNotice != null;
    }

    @Override
    public String toString() {
        return type + ": " + message;
    }
}
