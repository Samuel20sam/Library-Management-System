package com.airtribe.library.recommendation;

import com.airtribe.library.model.Book;

/**
 * One suggested book.
 *
 * @param book          the book
 * @param score         higher is better; only comparable within one strategy's list
 * @param reason        why it was suggested, in plain words
 * @param availableNow  true when at least one copy is on a shelf somewhere
 */
public record Recommendation(Book book, double score, String reason, boolean availableNow) {
}
