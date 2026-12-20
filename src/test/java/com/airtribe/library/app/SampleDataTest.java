package com.airtribe.library.app;

import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.ReservationStatus;
import com.airtribe.library.recommendation.RecommendationType;
import com.airtribe.library.util.LibraryClock;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SampleDataTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    private final LibrarySystem lib = new LibrarySystem(LibraryClock.fixed(TODAY));

    @Test
    void loadsAConsistentLibraryEndingToday() {
        SampleData.load(lib);

        assertEquals(TODAY, lib.clock().today());
        assertEquals(3, lib.branches().list().size());
        assertEquals(28, lib.catalog().bookCount());
        assertEquals(39, lib.inventory().summary().copies().total());
        assertEquals(SampleData.patronKeys().size(), lib.patrons().patronCount());
        assertEquals(1, lib.branches().inTransit().size());
        // Meera 1984, Karan Pragmatic Programmer + Head First, Rahul Brief History, Asha Harry Potter + Foundation, Priya Cosmos
        assertEquals(7, lib.lending().activeLoans().size());
    }

    @Test
    void meeraHasOneOverdueBookAndGetsANoticeOnTheFirstDailyCheck() {
        SampleData.load(lib);
        List<Loan> overdue = lib.lending().overdueLoans();
        assertEquals(1, overdue.size());
        assertEquals("Nineteen Eighty-Four", overdue.get(0).getBookTitle());
        assertEquals(3, overdue.get(0).daysOverdue(TODAY));

        assertEquals(1, lib.calendar().runDailyChecks().overdueNotices());
        Patron meera = lib.patrons().get(overdue.get(0).getPatronId());
        assertEquals("Overdue book", lib.notifications().inbox(meera.getId()).get(0).getSubject());
    }

    @Test
    void arjunIsWaitingForHarryPotterAndStillGetsRecommendations() {
        SampleData.load(lib);
        Patron arjun = lib.patrons().list().get(5);
        assertEquals("Arjun Das", arjun.getName());
        assertEquals(ReservationStatus.WAITING, lib.reservations().reservationsOf(arjun.getId()).get(0).getStatus());
        assertFalse(lib.recommendations().recommend(arjun.getId(), RecommendationType.HYBRID, 5).isEmpty());
    }
}
