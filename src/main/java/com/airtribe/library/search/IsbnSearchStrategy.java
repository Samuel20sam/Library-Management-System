package com.airtribe.library.search;

import com.airtribe.library.model.Book;
import com.airtribe.library.util.Isbn;

import java.util.Optional;

/**
 * A full ISBN-10 or ISBN-13 (with or without hyphens) must match exactly. Otherwise at least
 * three digits are looked for anywhere in the ISBN-13, so part of a barcode is enough.
 */
public class IsbnSearchStrategy implements SearchStrategy {

    static final int MIN_PARTIAL_DIGITS = 3;

    @Override
    public int relevance(Book book, String query) {
        Optional<String> fullIsbn = Isbn.normalize(query);
        if (fullIsbn.isPresent()) {
            return fullIsbn.get().equals(book.getIsbn()) ? 100 : 0;
        }
        String digits = Isbn.digitsOf(query);
        if (digits.length() < MIN_PARTIAL_DIGITS) {
            return 0;
        }
        return book.getIsbn().contains(digits) ? 50 : 0;
    }
}
