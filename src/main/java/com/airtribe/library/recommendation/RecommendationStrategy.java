package com.airtribe.library.recommendation;

import com.airtribe.library.model.Patron;

import java.util.List;

/** Strategy pattern: one way of choosing books for a patron. */
public interface RecommendationStrategy {

    String name();

    /** At most {@code limit} books, best first, never one the patron has already borrowed. */
    List<Recommendation> recommend(Patron patron, RecommendationContext context, int limit);
}
