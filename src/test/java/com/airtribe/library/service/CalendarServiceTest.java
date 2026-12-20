package com.airtribe.library.service;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.Patron;
import com.airtribe.library.service.CalendarService.DayReport;
import org.junit.jupiter.api.Test;

import static com.airtribe.library.TestLibrary.DUNE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalendarServiceTest {

    private final TestLibrary t = new TestLibrary();
    private final CalendarService calendar = t.lib.calendar();

    @Test
    void advancingRunsTheChecksForEveryDay() {
        t.dune(2);
        Patron asha = t.student("Asha Rao");
        Patron meera = t.standard("Meera Iyer");
        t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());  // due in 14 days
        t.lib.lending().checkout(meera.getId(), DUNE, t.central.getId()); // due in 21 days

        DayReport report = calendar.advanceDays(30);

        assertEquals(TestLibrary.TODAY.plusDays(30), report.date());
        assertEquals(2, report.overdueNotices(), "one notice per loan, on the first overdue day");
        assertEquals(1, t.count(LibraryEventType.DATE_ADVANCED));
    }

    @Test
    void daysMustBeBetweenOneAndAYear() {
        assertThrows(ValidationException.class, () -> calendar.advanceDays(0));
        assertThrows(ValidationException.class, () -> calendar.advanceDays(366));
        assertEquals(TestLibrary.TODAY, calendar.today());
    }

    @Test
    void runDailyChecksDoesNotMoveTheDate() {
        DayReport report = calendar.runDailyChecks();
        assertEquals(TestLibrary.TODAY, report.date());
        assertEquals(0, report.expiredHolds());
    }
}
