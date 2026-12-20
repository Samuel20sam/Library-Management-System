package com.airtribe.library.model;

import java.util.Locale;
import java.util.Optional;

/** The genres a book can have. Patrons can also mark genres they prefer. */
public enum Genre {
    FICTION("Fiction"),
    FANTASY("Fantasy"),
    SCIENCE_FICTION("Science fiction"),
    MYSTERY("Mystery"),
    ROMANCE("Romance"),
    HISTORY("History"),
    SCIENCE("Science"),
    TECHNOLOGY("Technology"),
    BIOGRAPHY("Biography"),
    SELF_HELP("Self-help");

    private final String label;

    Genre(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Accepts the enum name or the label in any case: "science fiction", "SCIENCE_FICTION", "Self-help". */
    public static Optional<Genre> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String key = text.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
        for (Genre genre : values()) {
            if (genre.name().equals(key)) {
                return Optional.of(genre);
            }
        }
        return Optional.empty();
    }
}
