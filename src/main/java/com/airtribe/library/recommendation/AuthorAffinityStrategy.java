package com.airtribe.library.recommendation;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Patron;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** More books by authors the patron has borrowed. A book scores how many of its author's books they read. */
public class AuthorAffinityStrategy extends ScoringRecommendationStrategy {

    @Override
    public String name() {
        return "Favourite authors";
    }

    @Override
    public Map<String, CandidateScore> score(Patron patron, RecommendationContext context) {
        Map<String, Integer> borrowedPerAuthor = new HashMap<>();
        for (String isbn : context.historyOf(patron.getId())) {
            Book book = context.book(isbn);
            if (book != null) {
                borrowedPerAuthor.merge(key(book.getAuthor()), 1, Integer::sum);
            }
        }
        Map<String, CandidateScore> scores = new HashMap<>();
        if (borrowedPerAuthor.isEmpty()) {
            return scores;
        }
        for (Book book : context.books()) {
            int borrowed = borrowedPerAuthor.getOrDefault(key(book.getAuthor()), 0);
            if (borrowed > 0) {
                String reason = "You borrowed " + (borrowed == 1 ? "1 book" : borrowed + " books") + " by " + book.getAuthor();
                scores.put(book.getIsbn(), new CandidateScore(borrowed, reason));
            }
        }
        return scores;
    }

    private static String key(String author) {
        return author.trim().toLowerCase(Locale.ROOT);
    }
}
