package com.airtribe.library.model;

import java.util.Locale;
import java.util.Optional;

/** The kinds of membership. {@link com.airtribe.library.factory.PatronFactory} builds the matching subclass. */
public enum MembershipType {
    STUDENT("Student"),
    FACULTY("Faculty"),
    STANDARD("Standard");

    private final String label;

    MembershipType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Optional<MembershipType> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String key = text.trim().toUpperCase(Locale.ROOT);
        for (MembershipType type : values()) {
            if (type.name().equals(key)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
