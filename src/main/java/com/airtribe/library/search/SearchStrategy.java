package com.airtribe.library.search;

import com.airtribe.library.model.Book;

/**
 * Strategy pattern: how to match a book against a search query. The catalogue service sorts
 * books by this score and drops those that score 0; it does not care which strategy it got.
 */
public interface SearchStrategy {

    /** 0 when the book does not match; higher means a better match (100 = exact). */
    int relevance(Book book, String query);
}
