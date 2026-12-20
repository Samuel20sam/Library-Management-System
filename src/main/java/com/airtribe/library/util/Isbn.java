package com.airtribe.library.util;

import java.util.Locale;
import java.util.Optional;

/**
 * ISBN checks. A book is stored under its ISBN-13 (digits only); an ISBN-10 is converted, so
 * {@code 0-441-17271-7} and {@code 978-0-441-17271-9} find the same book.
 */
public final class Isbn {

    private Isbn() {
    }

    /** The ISBN-13 digits for a valid ISBN-10 or ISBN-13 (hyphens and spaces allowed), or empty. */
    public static Optional<String> normalize(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String compact = raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (compact.length() == 13 && allDigits(compact) && isValidIsbn13(compact)) {
            return Optional.of(compact);
        }
        if (compact.length() == 10 && allDigits(compact.substring(0, 9))
                && (Character.isDigit(compact.charAt(9)) || compact.charAt(9) == 'X')
                && isValidIsbn10(compact)) {
            return Optional.of(toIsbn13(compact));
        }
        return Optional.empty();
    }

    public static boolean isValid(String raw) {
        return normalize(raw).isPresent();
    }

    /** Only the digits (and a final X), for partial ISBN search. */
    public static String digitsOf(String raw) {
        return raw == null ? "" : raw.replaceAll("[^0-9Xx]", "").toUpperCase(Locale.ROOT);
    }

    /** ISBN-13 check: weights 1,3,1,3... over the first 12 digits. */
    static boolean isValidIsbn13(String digits) {
        return checkDigit13(digits.substring(0, 12)) == digits.charAt(12) - '0';
    }

    /** ISBN-10 check: weights 10 down to 1, X means 10, the sum must divide by 11. */
    static boolean isValidIsbn10(String isbn10) {
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            char c = isbn10.charAt(i);
            int value = c == 'X' ? 10 : c - '0';
            sum += value * (10 - i);
        }
        return sum % 11 == 0;
    }

    static String toIsbn13(String isbn10) {
        String first12 = "978" + isbn10.substring(0, 9);
        return first12 + checkDigit13(first12);
    }

    private static int checkDigit13(String first12) {
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int value = first12.charAt(i) - '0';
            sum += (i % 2 == 0) ? value : value * 3;
        }
        return (10 - sum % 10) % 10;
    }

    private static boolean allDigits(String text) {
        return !text.isEmpty() && text.chars().allMatch(Character::isDigit);
    }
}
