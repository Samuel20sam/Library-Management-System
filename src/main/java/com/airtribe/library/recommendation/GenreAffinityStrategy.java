package com.airtribe.library.recommendation;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Patron;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Books in the genres the patron reads most. Each borrowed book adds 1 to its genre; each
 * preferred genre adds {@value #PREFERENCE_WEIGHT}. A book scores its genre's weight.
 */
public class GenreAffinityStrategy extends ScoringRecommendationStrategy {

    static final double PREFERENCE_WEIGHT = 2.0;

    @Override
    public String name() {
        return "Favourite genres";
    }

    @Override
    public Map<String, CandidateScore> score(Patron patron, RecommendationContext context) {
        Map<Genre, Integer> borrowedPerGenre = new EnumMap<>(Genre.class);
        for (String isbn : context.historyOf(patron.getId())) {
            Book book = context.book(isbn);
            if (book != null) {
                borrowedPerGenre.merge(book.getGenre(), 1, Integer::sum);
            }
        }
        Set<Genre> preferred = patron.getPreferredGenres();
        Map<String, CandidateScore> scores = new HashMap<>();
        for (Book book : context.books()) {
            int borrowed = borrowedPerGenre.getOrDefault(book.getGenre(), 0);
            boolean isPreferred = preferred.contains(book.getGenre());
            double value = borrowed + (isPreferred ? PREFERENCE_WEIGHT : 0);
            if (value > 0) {
                scores.put(book.getIsbn(), new CandidateScore(value, reason(book.getGenre(), borrowed, isPreferred)));
            }
        }
        return scores;
    }

    private static String reason(Genre genre, int borrowed, boolean preferred) {
        String books = borrowed == 1 ? "1 " + genre.label() + " book" : borrowed + " " + genre.label() + " books";
        if (borrowed > 0 && preferred) {
            return "You borrowed " + books + " and " + genre.label() + " is a preferred genre";
        }
        if (borrowed > 0) {
            return "You borrowed " + books;
        }
        return genre.label() + " is one of your preferred genres";
    }
}
