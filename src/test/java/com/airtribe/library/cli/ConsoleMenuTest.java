package com.airtribe.library.cli;

import com.airtribe.library.app.LibrarySystem;
import com.airtribe.library.app.SampleData;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.ReservationStatus;
import com.airtribe.library.util.LibraryClock;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drives the real menu with typed answers, one per line, and checks what it printed. */
class ConsoleMenuTest {

    private final LibrarySystem lib = new LibrarySystem(LibraryClock.fixed(LocalDate.of(2026, 12, 20)));

    private String run(String... lines) {
        String input = String.join("\n", lines) + "\n";
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
        ConsoleIO io = new ConsoleIO(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), out);
        ConsoleApp.create(lib, io).run();
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void showsTheMainMenuAndExits() {
        SampleData.load(lib);
        String output = run("0");
        assertTrue(output.contains("==================== Library Management System ===================="));
        assertTrue(output.contains("Date 2026-12-20 | Working branch: BR-01 Central Library | Overdue loans: 1"));
        assertTrue(output.contains("   7. Library date, activity and demo"));
        assertTrue(output.endsWith("Goodbye." + System.lineSeparator()));
    }

    @Test
    void asksAgainForAnInvalidChoice() {
        String output = run("abc", "9", "0");
        assertEquals(2, output.split("Please enter a whole number from 0 to 7\\.", -1).length - 1);
    }

    @Test
    void checkoutByNameAndSearchWords() {
        SampleData.load(lib);
        String output = run("3", "1", "arjun", "martian", "0", "0");
        assertTrue(output.contains("Selected: 'The Martian' by Andy Weir"), output);
        assertTrue(output.contains("Checked out 'The Martian' (copy "), output);
        assertTrue(output.contains("[event] Arjun Das (P-006) borrowed 'The Martian'"), output);
    }

    @Test
    void validationErrorsAreListedAndTheMenuCarriesOn() {
        SampleData.load(lib);
        String output = run("1", "1", "123", "", "", "1200", "1", "", "", "0", "0");
        assertTrue(output.contains("Error [VALIDATION_ERROR]: please fix these and try again:"), output);
        assertTrue(output.contains("  - isbn: must be a valid ISBN-10 or ISBN-13"), output);
        assertTrue(output.contains("  - title: must not be empty"), output);
        assertTrue(output.contains("  - author: must not be empty"), output);
        assertTrue(output.contains("  - publicationYear: must be between 1450 and"), output);
        assertEquals(28, lib.catalog().bookCount());
    }

    @Test
    void returnFromTheListHoldsTheCopyForTheWaitingPatron() {
        SampleData.load(lib);
        Loan harryPotter = lib.lending().activeLoans().stream()
                .filter(l -> l.getBookTitle().startsWith("Harry Potter")).findFirst().orElseThrow();
        String output = run("3", "2", harryPotter.getCopyId(), "0", "0");
        assertTrue(output.contains("on time, no fee."), output);
        assertTrue(output.contains("This copy is now on hold for Arjun Das"), output);
        assertTrue(output.contains("[notify] To Arjun Das <arjun.das@example.com>: Your reserved book is ready"), output);
        assertEquals(ReservationStatus.READY, lib.reservations().activeReservations().get(0).getStatus());
    }

    @Test
    void refusedRequestsPrintTheErrorCode() {
        SampleData.load(lib);
        // Meera has an overdue book, so she cannot borrow
        String output = run("3", "1", "meera", "dune", "0", "0");
        assertTrue(output.contains("Error [INVALID_OPERATION]: Meera Iyer has 1 overdue book ('Nineteen Eighty-Four')"), output);
    }

    @Test
    void movingTheDateForwardReportsExpiredHoldsAndNotices() {
        SampleData.load(lib);
        String output = run("7", "1", "10", "0", "0");
        assertTrue(output.contains("Today is now 2026-12-30:"), output);
        assertEquals(LocalDate.of(2026, 12, 30), lib.clock().today());
    }

    @Test
    void emptyLibraryExplainsWhatToDoFirst() {
        String output = run("3", "1", "0", "0");
        assertTrue(output.contains("Error [INVALID_OPERATION]: There is no branch yet."), output);
        assertTrue(output.contains("Working branch: none yet"), output);
    }

    @Test
    void endOfInputStopsCleanly() {
        String output = run("1");
        assertTrue(output.contains("Input closed. Goodbye."), output);
        assertFalse(output.contains("Unexpected error"));
    }
}
