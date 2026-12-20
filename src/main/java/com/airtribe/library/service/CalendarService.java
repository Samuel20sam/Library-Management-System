package com.airtribe.library.service;

import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Text;
import com.airtribe.library.util.Validator;

import java.time.LocalDate;
import java.util.Objects;

/**
 * The library day. Each day the uncollected holds expire and the newly overdue loans get a
 * notice. The menu can move the date forward to show this without waiting.
 */
public class CalendarService {

    public static final int MAX_DAYS = 365;

    /** What the daily checks did. */
    public record DayReport(LocalDate date, int expiredHolds, int overdueNotices) {
    }

    private final LibraryClock clock;
    private final ReservationService reservations;
    private final LendingService lending;
    private final EventPublisher events;

    public CalendarService(LibraryClock clock, ReservationService reservations, LendingService lending,
                           EventPublisher events) {
        this.clock = Objects.requireNonNull(clock);
        this.reservations = Objects.requireNonNull(reservations);
        this.lending = Objects.requireNonNull(lending);
        this.events = Objects.requireNonNull(events);
    }

    public LocalDate today() {
        return clock.today();
    }

    /** Runs today's checks: expire holds, send overdue notices. */
    public DayReport runDailyChecks() {
        int expired = reservations.expireHolds();
        int notices = lending.sendOverdueNotices();
        return new DayReport(clock.today(), expired, notices);
    }

    /** Moves the date forward one day at a time, running the daily checks for each day. */
    public DayReport advanceDays(int days) {
        new Validator().range("days", days, 1, MAX_DAYS).throwIfInvalid();
        int expired = 0;
        int notices = 0;
        for (int i = 0; i < days; i++) {
            clock.advanceDays(1);
            DayReport day = runDailyChecks();
            expired += day.expiredHolds();
            notices += day.overdueNotices();
        }
        DayReport report = new DayReport(clock.today(), expired, notices);
        events.publish(LibraryEventType.DATE_ADVANCED, "Library date moved forward " + Text.plural(days, "day", "days")
                + " to " + report.date() + ": " + Text.plural(expired, "hold", "holds") + " expired, "
                + Text.plural(notices, "overdue notice", "overdue notices") + " sent");
        return report;
    }
}
