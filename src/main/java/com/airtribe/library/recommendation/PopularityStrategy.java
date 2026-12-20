package com.airtribe.library.recommendation;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Patron;

import java.util.HashMap;
import java.util.Map;

/** The most borrowed books. Works for a brand-new patron with no history (the "cold start" case). */
public class PopularityStrategy extends ScoringRecommendationStrategy {

    @Override
    public String name() {
        return "Most popular";
    }

    @Override
    public Map<String, CandidateScore> score(Patron patron, RecommendationContext context) {
        Map<String, CandidateScore> scores = new HashMap<>();
        for (Book book : context.books()) {
            int count = context.borrowCount(book.getIsbn());
            if (count > 0) {
                String reason = "Borrowed " + (count == 1 ? "once" : count + " times") + " by members";
                scores.put(book.getIsbn(), new CandidateScore(count, reason));
            }
        }
        return scores;
    }
}
