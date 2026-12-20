package com.airtribe.library.model;

/**
 * Anything stored in a repository has a text ID: an ISBN for a book, {@code P-001} for a patron,
 * {@code C-0001} for a copy, and so on.
 */
public interface Identifiable {

    String getId();
}
