package com.airtribe.library.recommendation;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Loan;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A read-only snapshot of what the strategies need, built once per request in one pass over
 * the loans (O(loans)), so each strategy works on hash maps and sets instead of scanning the
 * loan list again:
 * <ul>
 *   <li>{@code isbn -> Book}: the catalogue</li>
 *   <li>{@code patronId -> Set<isbn>}: what each patron has ever borrowed</li>
 *   <li>{@code isbn -> times borrowed}: popularity</li>
 *   <li>{@code Set<isbn>}: books with a copy on a shelf right now</li>
 * </ul>
 */
public final class RecommendationContext {

    private final Map<String, Book> books = new LinkedHashMap<>();
    private final Map<String, Set<String>> historyByPatron = new HashMap<>();
    private final Map<String, Integer> borrowCounts = new HashMap<>();
    private final Set<String> availableIsbns;

    public RecommendationContext(Collection<Book> catalogue, Collection<Loan> loans, Collection<BookCopy> copies) {
        for (Book book : catalogue) {
            books.put(book.getIsbn(), book);
        }
        for (Loan loan : loans) {
            historyByPatron.computeIfAbsent(loan.getPatronId(), id -> new HashSet<>()).add(loan.getIsbn());
            borrowCounts.merge(loan.getIsbn(), 1, Integer::sum);
        }
        availableIsbns = copies.stream()
                .filter(BookCopy::isAvailable)
                .map(BookCopy::getIsbn)
                .collect(Collectors.toUnmodifiableSet());
    }

    public Collection<Book> books() {
        return Collections.unmodifiableCollection(books.values());
    }

    /** The book, or null if it is no longer in the catalogue. */
    public Book book(String isbn) {
        return books.get(isbn);
    }

    /** Every ISBN the patron has borrowed, returned or not. */
    public Set<String> historyOf(String patronId) {
        return Collections.unmodifiableSet(historyByPatron.getOrDefault(patronId, Set.of()));
    }

    public Map<String, Set<String>> histories() {
        return Collections.unmodifiableMap(historyByPatron);
    }

    public int borrowCount(String isbn) {
        return borrowCounts.getOrDefault(isbn, 0);
    }

    public boolean isAvailable(String isbn) {
        return availableIsbns.contains(isbn);
    }
}
