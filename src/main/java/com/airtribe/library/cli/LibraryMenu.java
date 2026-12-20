package com.airtribe.library.cli;

import com.airtribe.library.event.ActivityLog;
import com.airtribe.library.event.LibraryEvent;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.service.CalendarService;
import com.airtribe.library.service.CalendarService.DayReport;
import com.airtribe.library.util.Text;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** The library date, the activity log, and the guided demo. */
final class LibraryMenu extends BaseSection {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CalendarService calendar;
    private final ActivityLog activityLog;

    LibraryMenu(ConsoleIO io, Pickers pick, LibrarySession session, CalendarService calendar, ActivityLog activityLog) {
        super(io, pick, session);
        this.calendar = calendar;
        this.activityLog = activityLog;
        add("Move the library date forward", this::advance);
        add("Show recent activity", this::recent);
        add("Count events by type", this::counts);
        add("Run the guided demo (uses its own library, your data is not touched)", this::demo);
    }

    @Override
    public String title() {
        return "Library date, activity and demo";
    }

    private void advance() {
        io.println("Today is " + calendar.today() + ". Each day, uncollected holds expire and newly overdue loans get a notice.");
        int days = io.readInt("Days to move forward (1-" + CalendarService.MAX_DAYS + ", press Enter for 1): ",
                1, CalendarService.MAX_DAYS, 1);
        DayReport report = calendar.advanceDays(days);
        io.println("Today is now " + report.date() + ": " + Text.plural(report.expiredHolds(), "hold", "holds")
                + " expired, " + Text.plural(report.overdueNotices(), "overdue notice", "overdue notices") + " sent.");
    }

    private void recent() {
        List<LibraryEvent> events = activityLog.recent(20);
        table(List.of("When", "Event", "Details"), events.stream()
                .map(e -> List.of(e.timestamp().format(TIME), e.type().name(), e.message())).toList());
        io.println("  Newest first. The full audit trail is in logs/library.log.");
    }

    private void counts() {
        Map<LibraryEventType, Integer> counts = activityLog.counts();
        table(List.of("Event", "Count"), counts.entrySet().stream()
                .map(e -> List.of(e.getKey().name(), String.valueOf(e.getValue()))).toList());
        io.println("  Total: " + activityLog.total());
    }

    private void demo() {
        new GuidedDemo(io.out()).run();
    }
}
