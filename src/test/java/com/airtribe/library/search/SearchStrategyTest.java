package com.airtribe.library.search;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Genre;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchStrategyTest {

    private final Book hobbit = Book.builder().isbn("9780547928227").title("The Hobbit").author("J.R.R. Tolkien")
            .publicationYear(1937).genre(Genre.FANTASY).build();
    private final Book garcia = Book.builder().isbn("9780441172719").title("Cien años de soledad")
            .author("Gabriel García Márquez").publicationYear(1967).genre(Genre.FICTION).build();

    @Test
    void titleScoresExactThenPrefixThenWordThenContainsThenAllWords() {
        SearchStrategy title = SearchField.TITLE.strategy();
        assertEquals(100, title.relevance(hobbit, "the hobbit"));
        assertEquals(80, title.relevance(hobbit, "the hob"));
        assertEquals(60, title.relevance(hobbit, "hobbit"));
        assertEquals(40, title.relevance(hobbit, "obbi"));
        assertEquals(20, title.relevance(hobbit, "hobbit the"));
        assertEquals(0, title.relevance(hobbit, "dune"));
        assertEquals(0, title.relevance(hobbit, "   "));
    }

    @Test
    void textSearchIgnoresCaseAccentsAndPunctuation() {
        assertEquals(60, SearchField.AUTHOR.strategy().relevance(hobbit, "TOLKIEN"));
        assertTrue(SearchField.AUTHOR.strategy().relevance(hobbit, "j.r.r. tolkien") == 100);
        assertTrue(SearchField.AUTHOR.strategy().relevance(garcia, "garcia marquez") > 0);
        assertTrue(SearchField.TITLE.strategy().relevance(garcia, "anos") > 0);
    }

    @Test
    void isbnMatchesFullIsbn10Or13OrAtLeastThreeDigits() {
        SearchStrategy isbn = SearchField.ISBN.strategy();
        assertEquals(100, isbn.relevance(hobbit, "978-0-547-92822-7"));
        assertEquals(0, isbn.relevance(hobbit, "978-0-441-17271-9"), "a different full ISBN does not match");
        assertEquals(50, isbn.relevance(hobbit, "92822"));
        assertEquals(0, isbn.relevance(hobbit, "97"), "two digits are too few");
    }

    @Test
    void anyFieldKeepsTheBestScore() {
        SearchStrategy any = SearchField.ANY.strategy();
        assertEquals(60, any.relevance(hobbit, "tolkien"));
        assertEquals(100, any.relevance(hobbit, "9780547928227"));
        assertEquals(0, any.relevance(hobbit, "christie"));
    }
}
