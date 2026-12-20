package com.airtribe.library.service;

import com.airtribe.library.model.Genre;

/** New values for a book. A null field means "keep the current value". The ISBN cannot change. */
public record BookUpdate(String title, String author, Integer publicationYear, Genre genre) {

    public static BookUpdate title(String title) {
        return new BookUpdate(title, null, null, null);
    }

    public boolean isEmpty() {
        return title == null && author == null && publicationYear == null && genre == null;
    }
}
