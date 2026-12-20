package com.airtribe.library.service;

import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.model.ReservationStatus;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.Isbn;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The reservation system. Patrons queue for a book that is not on the shelf at their branch;
 * the queue is first come, first served per book and pickup branch. When a copy becomes
 * available there, it is held for the first patron in the queue and a {@code RESERVATION_READY}
 * event is published. The {@link com.airtribe.library.notification.NotificationService} hears
 * that event and tells the patron (Observer). A hold not collected within {@link #holdDays}
 * days expires, and the copy goes to the next patron.
 */
public class ReservationService implements HoldManager {

    public static final int DEFAULT_HOLD_DAYS = 3;
    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

    private final Repository<Reservation> reservations;
    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Patron> patrons;
    private final Repository<Branch> branches;
    private final Repository<Loan> loans;
    private final IdGenerator reservationIds;
    private final EventPublisher events;
    private final LibraryClock clock;
    private final int holdDays;

    public ReservationService(Repository<Reservation> reservations, Repository<Book> books, Repository<BookCopy> copies,
                              Repository<Patron> patrons, Repository<Branch> branches, Repository<Loan> loans,
                              IdGenerator reservationIds, EventPublisher events, LibraryClock clock, int holdDays) {
        this.reservations = Objects.requireNonNull(reservations);
        this.books = Objects.requireNonNull(books);
        this.copies = Objects.requireNonNull(copies);
        this.patrons = Objects.requireNonNull(patrons);
        this.branches = Objects.requireNonNull(branches);
        this.loans = Objects.requireNonNull(loans);
        this.reservationIds = Objects.requireNonNull(reservationIds);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
        if (holdDays < 1) {
            throw new IllegalArgumentException("holdDays must be at least 1");
        }
        this.holdDays = holdDays;
    }

    /**
     * Puts the patron in the queue for the book, to collect it at the pickup branch. Allowed only
     * when no copy is on the shelf at that branch (otherwise they can just borrow it).
     */
    public Reservation reserve(String patronId, String isbn, String pickupBranchId) {
        Patron patron = patrons.getRequired(patronId, "Patron");
        Book book = findBook(isbn);
        Branch branch = branches.getRequired(pickupBranchId, "Branch");
        List<BookCopy> bookCopies = copies.findAll(c -> c.getIsbn().equals(book.getIsbn()));
        if (bookCopies.isEmpty()) {
            throw new InvalidOperationException("The library has no copies of " + Text.quote(book.getTitle()) + " to reserve");
        }
        if (bookCopies.stream().anyMatch(c -> c.isAvailable() && c.getBranchId().equals(branch.getId()))) {
            throw new InvalidOperationException("A copy of " + Text.quote(book.getTitle()) + " is on the shelf at "
                    + branch.getName() + " now: check it out instead of reserving it");
        }
        boolean hasIt = !loans.findAll(l -> l.isActive() && l.getPatronId().equals(patron.getId())
                && l.getIsbn().equals(book.getIsbn())).isEmpty();
        if (hasIt) {
            throw new InvalidOperationException(patron.getName() + " already has " + Text.quote(book.getTitle()) + " on loan");
        }
        reservations.findAll(r -> r.isActive() && r.getPatronId().equals(patron.getId()) && r.getIsbn().equals(book.getIsbn()))
                .stream().findFirst().ifPresent(existing -> {
                    throw new DuplicateException(patron.getName() + " already has reservation " + existing.getId()
                            + " for " + Text.quote(book.getTitle()) + " (" + existing.getStatus().label().toLowerCase() + ")");
                });

        Reservation reservation = new Reservation(reservationIds.next(), book.getIsbn(), book.getTitle(), patron.getId(),
                branch.getId(), clock.today());
        reservations.save(reservation);
        events.publish(LibraryEventType.RESERVATION_PLACED, reservation.getId() + ": " + patron.getName() + " reserved "
                + Text.quote(book.getTitle()) + " for pickup at " + branch.getName() + " (position "
                + queuePosition(reservation) + " in the queue)", patron.getId(), book.getIsbn());
        return reservation;
    }

    /** Cancels a waiting or ready reservation. A held copy goes to the next patron in the queue. */
    public Reservation cancel(String reservationId) {
        Reservation reservation = reservations.getRequired(reservationId, "Reservation");
        if (!reservation.isActive()) {
            throw new InvalidOperationException("Reservation " + reservation.getId() + " is already "
                    + reservation.getStatus().label().toLowerCase());
        }
        boolean wasReady = reservation.getStatus() == ReservationStatus.READY;
        reservation.cancel(clock.today());
        events.publish(LibraryEventType.RESERVATION_CANCELLED, "Cancelled " + reservation.getId() + ": "
                        + Text.quote(reservation.getBookTitle()) + " for " + patronName(reservation),
                reservation.getPatronId(), reservation.getIsbn(),
                "your reservation " + reservation.getId() + " for " + Text.quote(reservation.getBookTitle()) + " was cancelled.");
        if (wasReady) {
            copies.findById(reservation.getHeldCopyId()).ifPresent(copy -> {
                copy.releaseHold();
                offerCopy(copy);
            });
        }
        return reservation;
    }

    /** Expires holds that were not collected in time; each freed copy goes to the next patron. */
    public int expireHolds() {
        LocalDate today = clock.today();
        List<Reservation> expired = reservations.findAll(r -> r.isHoldExpired(today));
        for (Reservation reservation : expired) {
            LocalDate lastDay = reservation.getHoldExpiresOn();
            reservation.expire(today);
            events.publish(LibraryEventType.RESERVATION_EXPIRED, "Hold expired: " + reservation.getId() + " "
                            + Text.quote(reservation.getBookTitle()) + " for " + patronName(reservation)
                            + " was not collected by " + lastDay,
                    reservation.getPatronId(), reservation.getIsbn(),
                    "your hold on " + Text.quote(reservation.getBookTitle()) + " expired because it was not collected by "
                            + lastDay + ". You can reserve it again.");
            copies.findById(reservation.getHeldCopyId()).ifPresent(copy -> {
                copy.releaseHold();
                offerCopy(copy);
            });
        }
        return expired.size();
    }

    @Override
    public Optional<Reservation> offerCopy(BookCopy copy) {
        if (copy == null || !copy.isAvailable()) {
            return Optional.empty();
        }
        Optional<Reservation> next = reservations.findAll(r -> r.getStatus() == ReservationStatus.WAITING
                        && r.getIsbn().equals(copy.getIsbn()) && r.getPickupBranchId().equals(copy.getBranchId()))
                .stream().findFirst();
        if (next.isEmpty()) {
            long waitingElsewhere = reservations.findAll(r -> r.getStatus() == ReservationStatus.WAITING
                    && r.getIsbn().equals(copy.getIsbn())).size();
            if (waitingElsewhere > 0) {
                log.info("Copy {} is available at {} while {} patron(s) wait for it at other branches; a transfer would help",
                        copy.getId(), copy.getBranchId(), waitingElsewhere);
            }
            return Optional.empty();
        }
        Reservation reservation = next.get();
        LocalDate today = clock.today();
        copy.placeOnHold(reservation.getPatronId());
        reservation.markReady(copy.getId(), today, today.plusDays(holdDays));
        String branchName = branches.findById(copy.getBranchId()).map(Branch::getName).orElse(copy.getBranchId());
        events.publish(LibraryEventType.RESERVATION_READY, reservation.getId() + ": " + Text.quote(reservation.getBookTitle())
                        + " (copy " + copy.getId() + ") is on hold for " + patronName(reservation) + " at " + branchName
                        + " until " + reservation.getHoldExpiresOn(),
                reservation.getPatronId(), reservation.getIsbn(),
                Text.quote(reservation.getBookTitle()) + " is ready for you at " + branchName + ". We will keep it until "
                        + reservation.getHoldExpiresOn() + " (reservation " + reservation.getId() + ").");
        return Optional.of(reservation);
    }

    @Override
    public void onCheckout(String patronId, BookCopy copy) {
        LocalDate today = clock.today();
        List<BookCopy> released = new ArrayList<>();
        for (Reservation reservation : reservations.findAll(r -> r.isActive() && r.getPatronId().equals(patronId)
                && r.getIsbn().equals(copy.getIsbn()))) {
            boolean heldCopyBorrowed = copy.getId().equals(reservation.getHeldCopyId());
            if (reservation.getStatus() == ReservationStatus.READY && !heldCopyBorrowed) {
                // The patron borrowed a different copy, so the one held for them is free again.
                copies.findById(reservation.getHeldCopyId()).ifPresent(held -> {
                    held.releaseHold();
                    released.add(held);
                });
            }
            reservation.fulfil(today);
            events.publish(LibraryEventType.RESERVATION_FULFILLED, "Fulfilled " + reservation.getId() + ": "
                    + patronName(reservation) + " borrowed " + Text.quote(reservation.getBookTitle()), patronId, copy.getIsbn());
        }
        released.forEach(this::offerCopy);
    }

    @Override
    public boolean hasWaitingReservations(String isbn) {
        return !reservations.findAll(r -> r.getStatus() == ReservationStatus.WAITING && r.getIsbn().equals(isbn)).isEmpty();
    }

    @Override
    public int cancelForRemovedBook(Book book) {
        LocalDate today = clock.today();
        List<Reservation> active = reservations.findAll(r -> r.isActive() && r.getIsbn().equals(book.getIsbn()));
        for (Reservation reservation : active) {
            if (reservation.getStatus() == ReservationStatus.READY) {
                copies.findById(reservation.getHeldCopyId()).ifPresent(BookCopy::releaseHold);
            }
            reservation.cancel(today);
            events.publish(LibraryEventType.RESERVATION_CANCELLED, "Cancelled " + reservation.getId() + " for "
                            + patronName(reservation) + ": " + Text.quote(book.getTitle()) + " was removed from the catalogue",
                    reservation.getPatronId(), book.getIsbn(),
                    Text.quote(book.getTitle()) + " has been withdrawn from the library, so reservation "
                            + reservation.getId() + " was cancelled.");
        }
        return active.size();
    }

    /** 1 for the first waiting patron at that pickup branch; 0 for a reservation that is ready or closed. */
    public int queuePosition(Reservation reservation) {
        if (reservation.getStatus() != ReservationStatus.WAITING) {
            return 0;
        }
        List<Reservation> queue = reservations.findAll(r -> r.getStatus() == ReservationStatus.WAITING
                && r.getIsbn().equals(reservation.getIsbn()) && r.getPickupBranchId().equals(reservation.getPickupBranchId()));
        return queue.indexOf(reservation) + 1;
    }

    /** Active reservations for a book, in queue order (ready ones first in each branch's line). */
    public List<Reservation> queueFor(String isbn) {
        Book book = findBook(isbn);
        return reservations.findAll(r -> r.isActive() && r.getIsbn().equals(book.getIsbn()));
    }

    public List<Reservation> activeReservations() {
        return reservations.findAll(Reservation::isActive);
    }

    public List<Reservation> reservationsOf(String patronId) {
        Patron patron = patrons.getRequired(patronId, "Patron");
        return reservations.findAll(r -> r.getPatronId().equals(patron.getId()));
    }

    public List<Reservation> readyForPickup() {
        return reservations.findAll(r -> r.getStatus() == ReservationStatus.READY);
    }

    public Reservation get(String reservationId) {
        return reservations.getRequired(reservationId, "Reservation");
    }

    public int holdDays() {
        return holdDays;
    }

    private Book findBook(String isbn) {
        String key = Isbn.normalize(isbn).orElseThrow(() ->
                new ValidationException("isbn", "must be a valid ISBN-10 or ISBN-13 (the check digit is verified)"));
        return books.getRequired(key, "Book with ISBN");
    }

    private String patronName(Reservation reservation) {
        return patrons.findById(reservation.getPatronId()).map(Patron::getName).orElse(reservation.getPatronId());
    }
}
