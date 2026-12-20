package com.airtribe.library.search;

import com.airtribe.library.model.Book;

import java.util.List;

/** Searches several fields at once and keeps the best score (Composite of strategies). */
public class AnyFieldSearchStrategy implements SearchStrategy {

    private final List<SearchStrategy> strategies;

    public AnyFieldSearchStrategy(List<SearchStrategy> strategies) {
        this.strategies = List.copyOf(strategies);
    }

    @Override
    public int relevance(Book book, String query) {
        int best = 0;
        for (SearchStrategy strategy : strategies) {
            best = Math.max(best, strategy.relevance(book, query));
        }
        return best;
    }
}
