package com.airtribe.library.model;

import java.time.LocalDate;
import java.util.Objects;

/** A message to one patron, kept in their in-app inbox. */
public final class Notification implements Identifiable {

    private final String id;
    private final String patronId;
    private final String subject;
    private final String message;
    private final LocalDate date;
    private boolean read;

    public Notification(String id, String patronId, String subject, String message, LocalDate date) {
        this.id = Objects.requireNonNull(id, "id");
        this.patronId = Objects.requireNonNull(patronId, "patronId");
        this.subject = Objects.requireNonNull(subject, "subject");
        this.message = Objects.requireNonNull(message, "message");
        this.date = Objects.requireNonNull(date, "date");
    }

    public void markRead() {
        read = true;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getPatronId() {
        return patronId;
    }

    public String getSubject() {
        return subject;
    }

    public String getMessage() {
        return message;
    }

    public LocalDate getDate() {
        return date;
    }

    public boolean isRead() {
        return read;
    }

    @Override
    public String toString() {
        return id + " to " + patronId + ": " + subject + " - " + message;
    }
}
