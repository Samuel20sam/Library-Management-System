package com.airtribe.library.model;

/** The state of a loan on a given day. OVERDUE is worked out from the due date, it is never stored. */
public enum LoanStatus {
    ACTIVE("Active"),
    OVERDUE("Overdue"),
    RETURNED("Returned");

    private final String label;

    LoanStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
