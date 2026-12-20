package com.airtribe.library.model;

/** WAITING and READY are active; the other three are final. */
public enum ReservationStatus {
    WAITING("Waiting"),
    READY("Ready for pickup"),
    FULFILLED("Fulfilled"),
    CANCELLED("Cancelled"),
    EXPIRED("Expired");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isActive() {
        return this == WAITING || this == READY;
    }
}
