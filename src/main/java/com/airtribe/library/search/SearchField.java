package com.airtribe.library.search;

import java.util.List;

/** What to search in. {@link #strategy()} is a factory method that builds the matching strategy. */
public enum SearchField {
    TITLE("Title"),
    AUTHOR("Author"),
    ISBN("ISBN"),
    ANY("Title, author or ISBN");

    private final String label;

    SearchField(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public SearchStrategy strategy() {
        return switch (this) {
            case TITLE -> new TitleSearchStrategy();
            case AUTHOR -> new AuthorSearchStrategy();
            case ISBN -> new IsbnSearchStrategy();
            case ANY -> new AnyFieldSearchStrategy(List.of(
                    new TitleSearchStrategy(), new AuthorSearchStrategy(), new IsbnSearchStrategy()));
        };
    }
}
