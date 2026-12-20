package com.airtribe.library.cli;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Patron;
import com.airtribe.library.util.Text;

/** One-line descriptions shared by the menu and the demo. */
final class Formats {

    private Formats() {
    }

    static String book(Book book) {
        return Text.quote(book.getTitle()) + " by " + book.getAuthor() + " (" + book.getPublicationYear() + ", "
                + book.getGenre().label() + ") [" + book.getIsbn() + "]";
    }

    static String patron(Patron patron) {
        return patron.getId() + " " + patron.getName() + " (" + patron.getMembershipType().label() + ", "
                + patron.getEmail() + ")";
    }

    static String limits(Patron patron) {
        return patron.getMaxActiveLoans() + " books at a time, " + patron.getLoanPeriodDays() + " days per loan, "
                + patron.getMaxRenewals() + " renewals, late fee " + Text.money(patron.getDailyLateFee()) + " a day";
    }
}
