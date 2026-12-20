package com.airtribe.library.search;

import com.airtribe.library.model.Book;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;

/**
 * Template Method pattern: the matching rules for a text field are fixed here, and subclasses
 * only say which field to read. Matching ignores case, accents and punctuation, so
 * "tolkien", "J.R.R. Tolkien" and "TOLKIEN" all find the same author.
 *
 * <p>Scores: exact 100, starts with the query 80, a word starts with it 60, contains it 40,
 * contains every word of it (in any order) 20.
 */
public abstract class TextFieldSearchStrategy implements SearchStrategy {

    /** The field to search in. */
    protected abstract String fieldValue(Book book);

    @Override
    public final int relevance(Book book, String query) {
        String value = normalize(fieldValue(book));
        String wanted = normalize(query);
        if (wanted.isEmpty()) {
            return 0;
        }
        if (value.equals(wanted)) {
            return 100;
        }
        if (value.startsWith(wanted)) {
            return 80;
        }
        if ((" " + value).contains(" " + wanted)) {
            return 60;
        }
        if (value.contains(wanted)) {
            return 40;
        }
        boolean everyWord = Arrays.stream(wanted.split(" ")).allMatch(value::contains);
        return everyWord ? 20 : 0;
    }

    /** Lower case, no accents, punctuation as spaces, single spaces. */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String noAccents = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
