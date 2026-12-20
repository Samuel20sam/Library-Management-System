package com.airtribe.library.util;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * The library's "today". It wraps a {@link Clock} and adds an offset in days, so the menu can
 * move the date forward to show due dates, overdue loans, late fees and expired holds without
 * waiting. Every service asks this clock, never {@code LocalDate.now()}, so tests can fix the date.
 */
public final class LibraryClock {

    private final Clock base;
    private long offsetDays;

    public LibraryClock(Clock base) {
        this.base = Objects.requireNonNull(base, "base");
    }

    public static LibraryClock system() {
        return new LibraryClock(Clock.systemDefaultZone());
    }

    public static LibraryClock fixed(LocalDate date) {
        return new LibraryClock(Clock.fixed(date.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));
    }

    public LocalDate today() {
        return LocalDate.now(base).plusDays(offsetDays);
    }

    public LocalDateTime now() {
        return LocalDateTime.now(base).plusDays(offsetDays);
    }

    public void advanceDays(int days) {
        if (days < 0) {
            throw new IllegalArgumentException("days must not be negative");
        }
        offsetDays += days;
    }

    /** Moves the date back. Only used to load the sample history, which starts in the past. */
    public void rewindDays(int days) {
        if (days < 0) {
            throw new IllegalArgumentException("days must not be negative");
        }
        offsetDays -= days;
    }

    public long offsetDays() {
        return offsetDays;
    }
}
