package com.airtribe.library.model;

/** Where a physical copy is in its life cycle. */
public enum CopyStatus {
    /** On the shelf; anyone can borrow it. */
    AVAILABLE("available"),
    /** Out with a patron. */
    BORROWED("borrowed"),
    /** Kept aside for the patron at the front of the reservation queue. */
    ON_HOLD("on hold"),
    /** Travelling to another branch. */
    IN_TRANSIT("in transit");

    private final String label;

    CopyStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
