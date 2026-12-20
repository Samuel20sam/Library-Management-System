package com.airtribe.library.model;

import com.airtribe.library.util.Isbn;
import com.airtribe.library.util.Validator;

import java.time.Year;
import java.util.Objects;
import java.util.Optional;

/**
 * A title in the catalogue. The ISBN identifies the book and never changes. The other details
 * can be corrected later, but only to valid values: every setter checks its value first.
 * The physical copies on the shelves are {@link BookCopy} objects.
 */
public final class Book implements Identifiable {

    public static final int MIN_YEAR = 1450;
    public static final int MAX_TITLE_LENGTH = 200;
    public static final int MAX_AUTHOR_LENGTH = 120;

    private final String isbn;
    private String title;
    private String author;
    private int publicationYear;
    private Genre genre;

    private Book(String isbn, String title, String author, int publicationYear, Genre genre) {
        this.isbn = isbn;
        this.title = title;
        this.author = author;
        this.publicationYear = publicationYear;
        this.genre = genre;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Books can be catalogued up to one year ahead, for announced titles. */
    public static int maxPublicationYear() {
        return Year.now().getValue() + 1;
    }

    /** The rules for the editable details, shared by the builder, the setters and the update service. */
    public static void validateDetails(Validator validator, String title, String author,
                                       Integer publicationYear, Genre genre) {
        validator.notBlank("title", title, MAX_TITLE_LENGTH)
                .notBlank("author", author, MAX_AUTHOR_LENGTH)
                .range("publicationYear", publicationYear, MIN_YEAR, maxPublicationYear())
                .notNull("genre", genre);
    }

    @Override
    public String getId() {
        return isbn;
    }

    /** The ISBN-13, digits only. */
    public String getIsbn() {
        return isbn;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public int getPublicationYear() {
        return publicationYear;
    }

    public Genre getGenre() {
        return genre;
    }

    public void setTitle(String title) {
        new Validator().notBlank("title", title, MAX_TITLE_LENGTH).throwIfInvalid();
        this.title = title.trim();
    }

    public void setAuthor(String author) {
        new Validator().notBlank("author", author, MAX_AUTHOR_LENGTH).throwIfInvalid();
        this.author = author.trim();
    }

    public void setPublicationYear(int publicationYear) {
        new Validator().range("publicationYear", publicationYear, MIN_YEAR, maxPublicationYear()).throwIfInvalid();
        this.publicationYear = publicationYear;
    }

    public void setGenre(Genre genre) {
        new Validator().notNull("genre", genre).throwIfInvalid();
        this.genre = genre;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Book book && isbn.equals(book.isbn));
    }

    @Override
    public int hashCode() {
        return isbn.hashCode();
    }

    @Override
    public String toString() {
        return "'" + title + "' by " + author + " (" + publicationYear + ")";
    }

    /**
     * Builds a valid {@link Book}. {@link #build()} checks every field and reports all problems
     * together in one {@link com.airtribe.library.exception.ValidationException}.
     */
    public static final class Builder {
        private String isbn;
        private String title;
        private String author;
        private Integer publicationYear;
        private Genre genre;

        private Builder() {
        }

        /** ISBN-10 or ISBN-13, with or without hyphens. It is stored as ISBN-13 digits. */
        public Builder isbn(String isbn) {
            this.isbn = isbn;
            return this;
        }

        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder author(String author) {
            this.author = author;
            return this;
        }

        public Builder publicationYear(Integer publicationYear) {
            this.publicationYear = publicationYear;
            return this;
        }

        public Builder genre(Genre genre) {
            this.genre = genre;
            return this;
        }

        public Book build() {
            Validator validator = new Validator();
            Optional<String> normalizedIsbn = Isbn.normalize(isbn);
            if (isbn == null || isbn.isBlank()) {
                validator.add("isbn", "must not be empty");
            } else if (normalizedIsbn.isEmpty()) {
                validator.add("isbn", "must be a valid ISBN-10 or ISBN-13 (the check digit is verified)");
            }
            validateDetails(validator, title, author, publicationYear, genre);
            validator.throwIfInvalid();
            return new Book(normalizedIsbn.orElseThrow(), title.trim(), author.trim(),
                    Objects.requireNonNull(publicationYear), genre);
        }
    }
}
