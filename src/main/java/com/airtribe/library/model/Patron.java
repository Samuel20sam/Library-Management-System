package com.airtribe.library.model;

import com.airtribe.library.util.Validator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * A library member. The lending rules depend on the kind of membership, so they are abstract
 * methods here and each subclass ({@link StudentPatron}, {@link FacultyPatron},
 * {@link StandardPatron}) answers them its own way. The lending service only ever talks to
 * {@code Patron}, so a new kind of member needs a new subclass and no change to the service.
 *
 * <p>The borrowing history is not copied into the patron: every {@link Loan} names its patron,
 * and {@code PatronService.history} reads them, so there is one source of truth.
 */
public abstract class Patron implements Identifiable {

    public static final int MAX_NAME_LENGTH = 100;

    private final String id;
    private final LocalDate memberSince;
    private final EnumSet<Genre> preferredGenres = EnumSet.noneOf(Genre.class);
    private String name;
    private String email;
    private String phone;

    protected Patron(String id, String name, String email, String phone, LocalDate memberSince,
                     Set<Genre> preferredGenres) {
        this.id = Objects.requireNonNull(id, "id");
        this.memberSince = Objects.requireNonNull(memberSince, "memberSince");
        Validator validator = new Validator();
        validateContact(validator, name, email, phone);
        validator.throwIfInvalid();
        this.name = name.trim();
        this.email = email.trim();
        this.phone = blankToNull(phone);
        setPreferredGenres(preferredGenres);
    }

    /** The rules for name, email and phone, shared by the constructor, updates and the service. */
    public static void validateContact(Validator validator, String name, String email, String phone) {
        validator.notBlank("name", name, MAX_NAME_LENGTH)
                .email("email", email)
                .optionalPhone("phone", phone);
    }

    public abstract MembershipType getMembershipType();

    /** How many books the patron may have out at the same time. */
    public abstract int getMaxActiveLoans();

    /** How many days a loan lasts, and how many days each renewal adds. */
    public abstract int getLoanPeriodDays();

    /** The fee for each day a book is returned late. */
    public abstract BigDecimal getDailyLateFee();

    /** How many times one loan can be renewed. */
    public int getMaxRenewals() {
        return 2;
    }

    /** The late fee for a return {@code daysLate} days after the due date. Subclasses can cap or waive it. */
    public BigDecimal calculateLateFee(long daysLate) {
        if (daysLate <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return getDailyLateFee().multiply(BigDecimal.valueOf(daysLate)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Changes the contact details. All three are checked first, so a bad value changes nothing. */
    public void updateContact(String newName, String newEmail, String newPhone) {
        Validator validator = new Validator();
        validateContact(validator, newName, newEmail, newPhone);
        validator.throwIfInvalid();
        this.name = newName.trim();
        this.email = newEmail.trim();
        this.phone = blankToNull(newPhone);
    }

    public final void setPreferredGenres(Set<Genre> genres) {
        preferredGenres.clear();
        if (genres != null) {
            preferredGenres.addAll(genres);
        }
    }

    @Override
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    /** The phone number, or null when none was given. */
    public String getPhone() {
        return phone;
    }

    public LocalDate getMemberSince() {
        return memberSince;
    }

    public Set<Genre> getPreferredGenres() {
        return Collections.unmodifiableSet(EnumSet.copyOf(preferredGenres));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Patron patron && id.equals(patron.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " " + name + " (" + getMembershipType().label() + ")";
    }
}
