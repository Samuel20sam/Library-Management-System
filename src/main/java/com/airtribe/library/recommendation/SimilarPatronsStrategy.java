package com.airtribe.library.recommendation;

import com.airtribe.library.model.Patron;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Collaborative filtering: "readers like you also borrowed...".
 *
 * <p>For every other patron, similarity is the Jaccard index of the two borrowing histories,
 * |A and B| / |A or B|, between 0 and 1. Each book that a similar patron borrowed and this
 * patron did not gets that similarity added to its score. Patrons with nothing in common are
 * skipped. Cost: O(patrons x books per patron), with O(1) set lookups.
 */
public class SimilarPatronsStrategy extends ScoringRecommendationStrategy {

    @Override
    public String name() {
        return "Readers with similar taste";
    }

    @Override
    public Map<String, CandidateScore> score(Patron patron, RecommendationContext context) {
        Set<String> mine = context.historyOf(patron.getId());
        Map<String, Double> totals = new HashMap<>();
        Map<String, Integer> readers = new HashMap<>();
        if (mine.isEmpty()) {
            return Map.of();
        }
        for (Map.Entry<String, Set<String>> other : context.histories().entrySet()) {
            if (other.getKey().equals(patron.getId())) {
                continue;
            }
            Set<String> theirs = other.getValue();
            int common = 0;
            for (String isbn : mine) {
                if (theirs.contains(isbn)) {
                    common++;
                }
            }
            if (common == 0) {
                continue;
            }
            double similarity = (double) common / (mine.size() + theirs.size() - common);
            for (String isbn : theirs) {
                if (!mine.contains(isbn)) {
                    totals.merge(isbn, similarity, Double::sum);
                    readers.merge(isbn, 1, Integer::sum);
                }
            }
        }
        Map<String, CandidateScore> scores = new HashMap<>();
        totals.forEach((isbn, total) -> {
            int count = readers.get(isbn);
            String reason = "Borrowed by " + count + (count == 1 ? " reader" : " readers") + " with similar taste";
            scores.put(isbn, new CandidateScore(total, reason));
        });
        return scores;
    }
}
