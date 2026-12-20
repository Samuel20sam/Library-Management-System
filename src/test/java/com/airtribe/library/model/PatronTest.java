package com.airtribe.library.model;

import com.airtribe.library.exception.FieldError;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.factory.PatronFactory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatronTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private static Patron create(MembershipType type) {
        return PatronFactory.create(type, "P-001", "Asha Rao", "asha@example.com", null, DAY, Set.of());
    }

    @Test
    void factoryReturnsTheSubclassForEachType() {
        assertInstanceOf(StudentPatron.class, create(MembershipType.STUDENT));
        assertInstanceOf(FacultyPatron.class, create(MembershipType.FACULTY));
        assertInstanceOf(StandardPatron.class, create(MembershipType.STANDARD));
    }

    @Test
    void eachSubclassHasItsOwnLendingRules() {
        Patron student = create(MembershipType.STUDENT);
        Patron faculty = create(MembershipType.FACULTY);
        Patron standard = create(MembershipType.STANDARD);
        assertEquals(List.of(3, 10, 5), List.of(student.getMaxActiveLoans(), faculty.getMaxActiveLoans(), standard.getMaxActiveLoans()));
        assertEquals(List.of(14, 30, 21), List.of(student.getLoanPeriodDays(), faculty.getLoanPeriodDays(), standard.getLoanPeriodDays()));
        assertEquals(List.of(2, 3, 2), List.of(student.getMaxRenewals(), faculty.getMaxRenewals(), standard.getMaxRenewals()));
    }

    @Test
    void lateFeesArePolymorphic() {
        assertEquals(new BigDecimal("6.00"), create(MembershipType.STUDENT).calculateLateFee(3));
        assertEquals(new BigDecimal("50.00"), create(MembershipType.STUDENT).calculateLateFee(40), "students are capped at 50.00");
        assertEquals(new BigDecimal("0.00"), create(MembershipType.FACULTY).calculateLateFee(40), "faculty pay no fees");
        assertEquals(new BigDecimal("15.00"), create(MembershipType.STANDARD).calculateLateFee(3));
        assertEquals(new BigDecimal("0.00"), create(MembershipType.STANDARD).calculateLateFee(0));
    }

    @Test
    void contactDetailsAreValidatedTogether() {
        ValidationException e = assertThrows(ValidationException.class, () ->
                PatronFactory.create(MembershipType.STANDARD, "P-001", " ", "not-an-email", "12", DAY, null));
        assertEquals(List.of("name", "email", "phone"), e.getErrors().stream().map(FieldError::field).toList());
    }

    @Test
    void updateContactChangesNothingWhenOneValueIsInvalid() {
        Patron patron = create(MembershipType.STANDARD);
        assertThrows(ValidationException.class, () -> patron.updateContact("New Name", "bad", null));
        assertEquals("Asha Rao", patron.getName());
        patron.updateContact("Asha R", "asha.r@example.com", "+91 98450 11111");
        assertEquals("asha.r@example.com", patron.getEmail());
        assertEquals("+91 98450 11111", patron.getPhone());
        patron.updateContact("Asha R", "asha.r@example.com", " ");
        assertNull(patron.getPhone());
    }

    @Test
    void preferredGenresAreACopy() {
        Patron patron = PatronFactory.create(MembershipType.STUDENT, "P-001", "Asha", "a@example.com", null, DAY,
                EnumSet.of(Genre.FANTASY));
        Set<Genre> genres = patron.getPreferredGenres();
        assertThrows(UnsupportedOperationException.class, () -> genres.add(Genre.HISTORY));
        assertTrue(patron.getPreferredGenres().contains(Genre.FANTASY));
    }
}
