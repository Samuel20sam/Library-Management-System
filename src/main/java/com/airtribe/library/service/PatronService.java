package com.airtribe.library.service;

import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.LimitExceededException;
import com.airtribe.library.factory.PatronFactory;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Validator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Patron management: register members, update their details, and read their borrowing history. */
public class PatronService {

    private final Repository<Patron> patrons;
    private final Repository<Loan> loans;
    private final IdGenerator patronIds;
    private final EventPublisher events;
    private final LibraryClock clock;

    public PatronService(Repository<Patron> patrons, Repository<Loan> loans, IdGenerator patronIds,
                         EventPublisher events, LibraryClock clock) {
        this.patrons = Objects.requireNonNull(patrons);
        this.loans = Objects.requireNonNull(loans);
        this.patronIds = Objects.requireNonNull(patronIds);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Registers a member. The email must be unique (case does not matter). */
    public Patron register(MembershipType type, String name, String email, String phone, Set<Genre> preferredGenres) {
        Validator validator = new Validator().notNull("membershipType", type);
        Patron.validateContact(validator, name, email, phone);
        validator.throwIfInvalid();
        ensureEmailIsFree(email, null);
        Patron patron = PatronFactory.create(type, patronIds.next(), name, email, phone, clock.today(), preferredGenres);
        patrons.save(patron);
        events.publish(LibraryEventType.PATRON_REGISTERED, "Registered " + patron + ": up to "
                + patron.getMaxActiveLoans() + " books for " + patron.getLoanPeriodDays() + " days", patron.getId(), null);
        return patron;
    }

    /** Changes the given details and keeps the rest; everything is checked before anything changes. */
    public Patron update(String patronId, PatronUpdate update) {
        Patron patron = get(patronId);
        Objects.requireNonNull(update, "update");
        String name = update.name() != null ? update.name() : patron.getName();
        String email = update.email() != null ? update.email() : patron.getEmail();
        String phone = update.phone() != null ? update.phone() : patron.getPhone();
        Validator validator = new Validator();
        Patron.validateContact(validator, name, email, phone);
        validator.throwIfInvalid();
        ensureEmailIsFree(email, patron.getId());

        List<String> changes = new ArrayList<>();
        if (!name.trim().equals(patron.getName())) {
            changes.add("name");
        }
        if (!email.trim().equalsIgnoreCase(patron.getEmail())) {
            changes.add("email");
        }
        if (!Objects.equals(blankToNull(phone), patron.getPhone())) {
            changes.add("phone");
        }
        if (update.preferredGenres() != null && !update.preferredGenres().equals(patron.getPreferredGenres())) {
            changes.add("preferred genres");
        }
        if (changes.isEmpty()) {
            return patron;
        }
        patron.updateContact(name, email, phone);
        if (update.preferredGenres() != null) {
            patron.setPreferredGenres(update.preferredGenres());
        }
        events.publish(LibraryEventType.PATRON_UPDATED, "Updated " + patron + ": " + String.join(", ", changes),
                patron.getId(), null);
        return patron;
    }

    /**
     * Moves a patron to another membership type. A new object of the right subclass replaces the
     * old one under the same ID, so the loans (the history) still belong to the patron.
     */
    public Patron changeMembership(String patronId, MembershipType newType) {
        Patron current = get(patronId);
        new Validator().notNull("membershipType", newType).throwIfInvalid();
        if (current.getMembershipType() == newType) {
            return current;
        }
        Patron changed = PatronFactory.create(newType, current.getId(), current.getName(), current.getEmail(),
                current.getPhone(), current.getMemberSince(), current.getPreferredGenres());
        long active = loans.findAll(loan -> loan.isActive() && loan.getPatronId().equals(current.getId())).size();
        if (active > changed.getMaxActiveLoans()) {
            throw new LimitExceededException(current.getName() + " has " + active + " books out, more than the "
                    + changed.getMaxActiveLoans() + " allowed for " + newType.label() + " members."
                    + " Return some books first.");
        }
        patrons.save(changed);
        events.publish(LibraryEventType.PATRON_UPDATED, "Changed " + current.getId() + " " + current.getName()
                + " from " + current.getMembershipType().label() + " to " + newType.label() + " membership",
                current.getId(), null);
        return changed;
    }

    public Patron get(String patronId) {
        return patrons.getRequired(patronId, "Patron");
    }

    /** Every patron, in registration order. */
    public List<Patron> list() {
        return patrons.findAll();
    }

    /** Every loan the patron ever had, newest first. */
    public BorrowingHistory history(String patronId) {
        Patron patron = get(patronId);
        List<Loan> patronLoans = loans.findAll(loan -> loan.getPatronId().equals(patron.getId())).stream()
                .sorted(Comparator.comparing(Loan::getCheckoutDate).thenComparing(Loan::getId).reversed())
                .toList();
        return new BorrowingHistory(patron, patronLoans, clock.today());
    }

    public int patronCount() {
        return patrons.count();
    }

    private void ensureEmailIsFree(String email, String exceptPatronId) {
        String wanted = email.trim();
        patrons.findAll(p -> p.getEmail().equalsIgnoreCase(wanted) && !p.getId().equals(exceptPatronId))
                .stream()
                .findFirst()
                .ifPresent(owner -> {
                    throw new DuplicateException("Email " + wanted + " is already used by " + owner);
                });
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
