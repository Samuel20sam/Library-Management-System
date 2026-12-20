package com.airtribe.library.service;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Reservation;

import java.util.Optional;

/**
 * What the lending, catalogue and branch services need from reservations, and nothing more
 * (Interface Segregation). {@link ReservationService} implements it. Depending on this small
 * interface keeps those services free of reservation details, and lets tests pass a stub.
 */
public interface HoldManager {

    /**
     * A copy has just become available (returned, received from a transfer, newly added, or
     * released from an expired hold). If someone is waiting for this book at the copy's branch,
     * the copy is put on hold for the first of them and that reservation is returned.
     */
    Optional<Reservation> offerCopy(BookCopy copy);

    /** A patron borrowed a copy: their reservation for that book, if any, is fulfilled. */
    void onCheckout(String patronId, BookCopy copy);

    /** True when at least one patron is waiting for this book (at any branch). */
    boolean hasWaitingReservations(String isbn);

    /** The book is leaving the catalogue: its active reservations are cancelled. Returns how many. */
    int cancelForRemovedBook(Book book);
}
