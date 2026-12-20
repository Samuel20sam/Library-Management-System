package com.airtribe.library.factory;

import com.airtribe.library.model.FacultyPatron;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.StandardPatron;
import com.airtribe.library.model.StudentPatron;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/**
 * Factory pattern: the only place that knows which {@link Patron} subclass goes with which
 * {@link MembershipType}. Callers ask for a type and get back a {@code Patron}; they never call
 * a subclass constructor, so adding a membership type changes this class and nothing else.
 */
public final class PatronFactory {

    private PatronFactory() {
    }

    public static Patron create(MembershipType type, String id, String name, String email, String phone,
                                LocalDate memberSince, Set<Genre> preferredGenres) {
        Objects.requireNonNull(type, "type");
        return switch (type) {
            case STUDENT -> new StudentPatron(id, name, email, phone, memberSince, preferredGenres);
            case FACULTY -> new FacultyPatron(id, name, email, phone, memberSince, preferredGenres);
            case STANDARD -> new StandardPatron(id, name, email, phone, memberSince, preferredGenres);
        };
    }
}
