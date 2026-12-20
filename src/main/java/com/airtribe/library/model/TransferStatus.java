package com.airtribe.library.model;

public enum TransferStatus {
    IN_TRANSIT("In transit"),
    RECEIVED("Received");

    private final String label;

    TransferStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
