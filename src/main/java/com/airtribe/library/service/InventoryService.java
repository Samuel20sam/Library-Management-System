package com.airtribe.library.service;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.repository.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Inventory: how many copies are available, borrowed, on hold or in transit, for the whole
 * library, for one branch, or for one book. Read-only; it changes nothing.
 * A copy in transit is counted at the branch that sent it until it is received.
 */
public class InventoryService {

    /** Copy counts for a set of copies. */
    public record Counts(int total, int available, int borrowed, int onHold, int inTransit) {

        static Counts of(Collection<BookCopy> copies) {
            Map<CopyStatus, Integer> byStatus = new EnumMap<>(CopyStatus.class);
            copies.forEach(copy -> byStatus.merge(copy.getStatus(), 1, Integer::sum));
            return new Counts(copies.size(),
                    byStatus.getOrDefault(CopyStatus.AVAILABLE, 0),
                    byStatus.getOrDefault(CopyStatus.BORROWED, 0),
                    byStatus.getOrDefault(CopyStatus.ON_HOLD, 0),
                    byStatus.getOrDefault(CopyStatus.IN_TRANSIT, 0));
        }
    }

    /** Totals for the whole library or one branch. */
    public record Summary(String scope, int titles, Counts copies) {
    }

    /** Copy counts for one book. */
    public record BookAvailability(Book book, Counts copies) {
    }

    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Branch> branches;

    public InventoryService(Repository<Book> books, Repository<BookCopy> copies, Repository<Branch> branches) {
        this.books = Objects.requireNonNull(books);
        this.copies = Objects.requireNonNull(copies);
        this.branches = Objects.requireNonNull(branches);
    }

    public Summary summary() {
        return new Summary("All branches", books.count(), Counts.of(copies.findAll()));
    }

    public Summary summary(String branchId) {
        Branch branch = branches.getRequired(branchId, "Branch");
        List<BookCopy> here = copies.findAll(copy -> copy.getBranchId().equals(branch.getId()));
        int titles = (int) here.stream().map(BookCopy::getIsbn).distinct().count();
        return new Summary(branch.getName(), titles, Counts.of(here));
    }

    /** One summary per branch, then the total. */
    public List<Summary> summaryByBranch() {
        List<Summary> result = new ArrayList<>();
        branches.findAll().forEach(branch -> result.add(summary(branch.getId())));
        result.add(summary());
        return result;
    }

    /** Counts per book, sorted by title. With a branch ID, only that branch's copies are counted. */
    public List<BookAvailability> availability(String branchIdOrNull) {
        String branchId = branchIdOrNull == null ? null : branches.getRequired(branchIdOrNull, "Branch").getId();
        Map<String, List<BookCopy>> byIsbn = new LinkedHashMap<>();
        for (BookCopy copy : copies.findAll()) {
            if (branchId == null || copy.getBranchId().equals(branchId)) {
                byIsbn.computeIfAbsent(copy.getIsbn(), isbn -> new ArrayList<>()).add(copy);
            }
        }
        List<BookAvailability> result = new ArrayList<>();
        for (Book book : books.findAll()) {
            List<BookCopy> bookCopies = byIsbn.getOrDefault(book.getIsbn(), List.of());
            if (branchId == null || !bookCopies.isEmpty()) {
                result.add(new BookAvailability(book, Counts.of(bookCopies)));
            }
        }
        result.sort(Comparator.comparing(a -> a.book().getTitle(), String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    /** Books with at least one copy on a shelf (at the branch, or anywhere when null). */
    public List<BookAvailability> availableBooks(String branchIdOrNull) {
        return availability(branchIdOrNull).stream().filter(a -> a.copies().available() > 0).toList();
    }

    /** Books with at least one copy out on loan. */
    public List<BookAvailability> borrowedBooks() {
        return availability(null).stream().filter(a -> a.copies().borrowed() > 0).toList();
    }

    /** Available copies of one book per branch, in branch order. */
    public Map<Branch, Long> availableCopiesByBranch(String isbn) {
        Map<Branch, Long> result = new LinkedHashMap<>();
        for (Branch branch : branches.findAll()) {
            long count = copies.findAll(c -> c.getIsbn().equals(isbn) && c.getBranchId().equals(branch.getId())
                    && c.isAvailable()).size();
            result.put(branch, count);
        }
        return result;
    }
}
