package com.airtribe.library.model;

import com.airtribe.library.exception.FieldError;
import com.airtribe.library.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookTest {

    @Test
    void builderStoresIsbn13AndTrimmedText() {
        Book book = Book.builder().isbn("0-441-17271-7").title("  Dune ").author(" Frank Herbert ")
                .publicationYear(1965).genre(Genre.SCIENCE_FICTION).build();
        assertEquals("9780441172719", book.getIsbn());
        assertEquals("9780441172719", book.getId());
        assertEquals("Dune", book.getTitle());
        assertEquals("Frank Herbert", book.getAuthor());
    }

    @Test
    void builderReportsEveryProblemAtOnce() {
        ValidationException e = assertThrows(ValidationException.class, () -> Book.builder()
                .isbn("978-0-00-000000-1").title(" ").author("").publicationYear(1200).build());
        assertEquals(List.of("isbn", "title", "author", "publicationYear", "genre"),
                e.getErrors().stream().map(FieldError::field).toList());
        assertEquals("VALIDATION_ERROR", e.getCode());
    }

    @Test
    void builderRejectsMissingIsbnAndLongTitle() {
        ValidationException e = assertThrows(ValidationException.class, () -> Book.builder()
                .title("x".repeat(Book.MAX_TITLE_LENGTH + 1)).author("A").publicationYear(2000).genre(Genre.FICTION).build());
        assertEquals(List.of(new FieldError("isbn", "must not be empty"),
                new FieldError("title", "must be at most 200 characters")), e.getErrors());
    }

    @Test
    void settersValidateAndLeaveTheValueUnchangedWhenInvalid() {
        Book book = Book.builder().isbn("9780441172719").title("Dune").author("Frank Herbert")
                .publicationYear(1965).genre(Genre.SCIENCE_FICTION).build();
        assertThrows(ValidationException.class, () -> book.setTitle("  "));
        assertThrows(ValidationException.class, () -> book.setPublicationYear(Book.maxPublicationYear() + 1));
        assertThrows(ValidationException.class, () -> book.setGenre(null));
        assertEquals("Dune", book.getTitle());
        assertEquals(1965, book.getPublicationYear());
        book.setTitle("Dune Messiah");
        assertEquals("Dune Messiah", book.getTitle());
    }

    @Test
    void equalityIsByIsbn() {
        Book a = Book.builder().isbn("9780441172719").title("Dune").author("A").publicationYear(1965).genre(Genre.FICTION).build();
        Book b = Book.builder().isbn("0441172717").title("Other").author("B").publicationYear(1999).genre(Genre.MYSTERY).build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }
}
