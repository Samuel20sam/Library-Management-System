package com.airtribe.library.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/** Students: 3 books for 14 days, 2.00 a day when late, but never more than 50.00 for one loan. */
public class StudentPatron extends Patron {

    static final BigDecimal DAILY_FEE = new BigDecimal("2.00");
    static final BigDecimal FEE_CAP = new BigDecimal("50.00");

    public StudentPatron(String id, String name, String email, String phone, LocalDate memberSince,
                         Set<Genre> preferredGenres) {
        super(id, name, email, phone, memberSince, preferredGenres);
    }

    @Override
    public MembershipType getMembershipType() {
        return MembershipType.STUDENT;
    }

    @Override
    public int getMaxActiveLoans() {
        return 3;
    }

    @Override
    public int getLoanPeriodDays() {
        return 14;
    }

    @Override
    public BigDecimal getDailyLateFee() {
        return DAILY_FEE;
    }

    /** Same daily fee as the base rule, but capped. */
    @Override
    public BigDecimal calculateLateFee(long daysLate) {
        return super.calculateLateFee(daysLate).min(FEE_CAP);
    }
}
