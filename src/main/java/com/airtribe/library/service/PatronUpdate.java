package com.airtribe.library.service;

import com.airtribe.library.model.Genre;

import java.util.Set;

/**
 * New values for a patron. A null field means "keep the current value". An empty phone
 * ({@code ""}) removes the phone number; an empty genre set clears the preferences.
 */
public record PatronUpdate(String name, String email, String phone, Set<Genre> preferredGenres) {

    public static PatronUpdate phone(String phone) {
        return new PatronUpdate(null, null, phone, null);
    }

    public static PatronUpdate email(String email) {
        return new PatronUpdate(null, email, null, null);
    }
}
