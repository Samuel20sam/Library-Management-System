package com.airtribe.library.recommendation;

import java.util.Objects;

/** Factory pattern: turns a {@link RecommendationType} into the strategy that implements it. */
public final class RecommendationStrategyFactory {

    private RecommendationStrategyFactory() {
    }

    public static RecommendationStrategy create(RecommendationType type) {
        Objects.requireNonNull(type, "type");
        return switch (type) {
            case HYBRID -> HybridRecommendationStrategy.withDefaultWeights();
            case GENRE -> new GenreAffinityStrategy();
            case AUTHOR -> new AuthorAffinityStrategy();
            case SIMILAR_PATRONS -> new SimilarPatronsStrategy();
            case POPULAR -> new PopularityStrategy();
        };
    }
}
