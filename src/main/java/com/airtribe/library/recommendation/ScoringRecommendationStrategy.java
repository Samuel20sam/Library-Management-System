package com.airtribe.library.recommendation;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Patron;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Template Method pattern. Every strategy follows the same steps, written once here:
 * <ol>
 *   <li>the subclass scores the candidate books ({@link #score});</li>
 *   <li>books the patron already borrowed, and scores of 0, are dropped;</li>
 *   <li>the best {@code limit} are kept with a min-heap ({@link PriorityQueue}) of size
 *       {@code limit}: O(n log k) instead of sorting all n candidates;</li>
 *   <li>the result is sorted best first. Equal scores are ordered by title, so the output is stable.</li>
 * </ol>
 */
public abstract class ScoringRecommendationStrategy implements RecommendationStrategy {

    private static final Comparator<Recommendation> BEST_FIRST =
            Comparator.comparingDouble(Recommendation::score).reversed()
                    .thenComparing(r -> r.book().getTitle(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(r -> r.book().getIsbn());

    /** Scores for candidate books, by ISBN. Books the patron already borrowed may be included; they are dropped later. */
    public abstract Map<String, CandidateScore> score(Patron patron, RecommendationContext context);

    @Override
    public final List<Recommendation> recommend(Patron patron, RecommendationContext context, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        Set<String> alreadyBorrowed = context.historyOf(patron.getId());
        // The head of this queue is the worst of the kept recommendations.
        PriorityQueue<Recommendation> best = new PriorityQueue<>(BEST_FIRST.reversed());
        for (Map.Entry<String, CandidateScore> entry : score(patron, context).entrySet()) {
            String isbn = entry.getKey();
            CandidateScore candidate = entry.getValue();
            Book book = context.book(isbn);
            if (book == null || alreadyBorrowed.contains(isbn) || candidate.value() <= 0) {
                continue;
            }
            best.offer(new Recommendation(book, candidate.value(), candidate.reason(), context.isAvailable(isbn)));
            if (best.size() > limit) {
                best.poll();
            }
        }
        List<Recommendation> result = new ArrayList<>(best);
        result.sort(BEST_FIRST);
        return List.copyOf(result);
    }
}
