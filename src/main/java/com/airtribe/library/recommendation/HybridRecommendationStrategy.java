package com.airtribe.library.recommendation;

import com.airtribe.library.model.Patron;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Composite pattern: a strategy made of other strategies. Each part's scores are scaled to
 * 0..1 (divided by that part's best score), multiplied by the part's weight and added up.
 * The reason shown is the one from the part that contributed most to the book's score.
 *
 * <p>The default weights give a new patron (no history, no preferences) the popular books,
 * because popularity is the only part with scores for them.
 */
public class HybridRecommendationStrategy extends ScoringRecommendationStrategy {

    /** One part of the mix. */
    public record Component(ScoringRecommendationStrategy strategy, double weight) {
        public Component {
            Objects.requireNonNull(strategy, "strategy");
            if (weight <= 0) {
                throw new IllegalArgumentException("weight must be positive");
            }
        }
    }

    private final List<Component> components;

    public HybridRecommendationStrategy(List<Component> components) {
        if (components.isEmpty()) {
            throw new IllegalArgumentException("a hybrid strategy needs at least one component");
        }
        this.components = List.copyOf(components);
    }

    public static HybridRecommendationStrategy withDefaultWeights() {
        return new HybridRecommendationStrategy(List.of(
                new Component(new GenreAffinityStrategy(), 0.35),
                new Component(new SimilarPatronsStrategy(), 0.30),
                new Component(new AuthorAffinityStrategy(), 0.20),
                new Component(new PopularityStrategy(), 0.15)));
    }

    public List<Component> components() {
        return components;
    }

    @Override
    public String name() {
        return "Hybrid (all signals combined)";
    }

    @Override
    public Map<String, CandidateScore> score(Patron patron, RecommendationContext context) {
        Map<String, Double> totals = new HashMap<>();
        Map<String, Double> bestContribution = new HashMap<>();
        Map<String, String> bestReason = new HashMap<>();
        for (Component component : components) {
            Map<String, CandidateScore> part = component.strategy().score(patron, context);
            double max = part.values().stream().mapToDouble(CandidateScore::value).max().orElse(0);
            if (max <= 0) {
                continue;
            }
            for (Map.Entry<String, CandidateScore> entry : part.entrySet()) {
                double contribution = component.weight() * entry.getValue().value() / max;
                String isbn = entry.getKey();
                totals.merge(isbn, contribution, Double::sum);
                if (contribution > bestContribution.getOrDefault(isbn, 0.0)) {
                    bestContribution.put(isbn, contribution);
                    bestReason.put(isbn, entry.getValue().reason());
                }
            }
        }
        Map<String, CandidateScore> scores = new HashMap<>();
        totals.forEach((isbn, total) -> scores.put(isbn, new CandidateScore(total, bestReason.get(isbn))));
        return scores;
    }
}
