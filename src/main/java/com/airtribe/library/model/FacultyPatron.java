package com.airtribe.library.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Set;

/** Faculty: 10 books for 30 days, up to 3 renewals, and no late fees. */
public class FacultyPatron extends Patron {

    public FacultyPatron(String id, String name, String email, String phone, LocalDate memberSince,
                         Set<Genre> preferredGenres) {
        super(id, name, email, phone, memberSince, preferredGenres);
    }

    @Override
    public MembershipType getMembershipType() {
        return MembershipType.FACULTY;
    }

    @Override
    public int getMaxActiveLoans() {
        return 10;
    }

    @Override
    public int getLoanPeriodDays() {
        return 30;
    }

    @Override
    public BigDecimal getDailyLateFee() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public int getMaxRenewals() {
        return 3;
    }
}
