package com.airtribe.library.recommendation;

/** The recommendation strategies a user can pick from. */
public enum RecommendationType {
    HYBRID("Hybrid: all signals combined"),
    GENRE("Favourite genres"),
    AUTHOR("Favourite authors"),
    SIMILAR_PATRONS("Readers with similar taste"),
    POPULAR("Most popular");

    private final String label;

    RecommendationType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
