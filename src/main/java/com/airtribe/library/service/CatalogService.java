package com.airtribe.library.service;

import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.NotFoundException;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Genre;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.search.SearchField;
import com.airtribe.library.search.SearchStrategy;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.Isbn;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Text;
import com.airtribe.library.util.Validator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Book management: add, update, remove and search books, and add or remove their copies. */
public class CatalogService {

    public static final int MAX_COPIES_PER_REQUEST = 50;

    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Branch> branches;
    private final HoldManager holds;
    private final IdGenerator copyIds;
    private final EventPublisher events;
    private final LibraryClock clock;

    public CatalogService(Repository<Book> books, Repository<BookCopy> copies, Repository<Branch> branches,
                          HoldManager holds, IdGenerator copyIds, EventPublisher events, LibraryClock clock) {
        this.books = Objects.requireNonNull(books);
        this.copies = Objects.requireNonNull(copies);
        this.branches = Objects.requireNonNull(branches);
        this.holds = Objects.requireNonNull(holds);
        this.copyIds = Objects.requireNonNull(copyIds);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Adds a new title with {@code copyCount} copies (0 to 50) at the branch. The ISBN must be new. */
    public Book addBook(Book book, String branchId, int copyCount) {
        Objects.requireNonNull(book, "book");
        books.findById(book.getIsbn()).ifPresent(existing -> {
            throw new DuplicateException("ISBN " + book.getIsbn() + " is already in the catalogue: " + existing);
        });
        new Validator().range("copies", copyCount, 0, MAX_COPIES_PER_REQUEST).throwIfInvalid();
        Branch branch = copyCount > 0 ? branches.getRequired(branchId, "Branch") : null;
        books.save(book);
        List<BookCopy> created = copyCount > 0 ? createCopies(book, branch, copyCount) : List.of();
        events.publish(LibraryEventType.BOOK_ADDED, "Added " + book + " [" + book.getIsbn() + "] with "
                + Text.plural(created.size(), "copy", "copies")
                + (branch == null ? "" : " at " + branch.getName() + " " + ids(created)), null, book.getIsbn());
        return book;
    }

    /** More copies of a book that is already in the catalogue. Waiting reservations get them first. */
    public List<BookCopy> addCopies(String isbn, String branchId, int count) {
        Book book = getBook(isbn);
        Branch branch = branches.getRequired(branchId, "Branch");
        new Validator().range("copies", count, 1, MAX_COPIES_PER_REQUEST).throwIfInvalid();
        List<BookCopy> created = createCopies(book, branch, count);
        events.publish(LibraryEventType.COPIES_ADDED, "Added " + Text.plural(count, "copy", "copies") + " of "
                + Text.quote(book.getTitle()) + " at " + branch.getName() + " " + ids(created), null, book.getIsbn());
        created.forEach(holds::offerCopy);
        return created;
    }

    /**
     * Changes the details given in {@code update} and keeps the rest. All new values are checked
     * before anything changes, so an invalid update leaves the book exactly as it was.
     */
    public Book updateBook(String isbn, BookUpdate update) {
        Book book = getBook(isbn);
        Objects.requireNonNull(update, "update");
        String title = update.title() != null ? update.title() : book.getTitle();
        String author = update.author() != null ? update.author() : book.getAuthor();
        int year = update.publicationYear() != null ? update.publicationYear() : book.getPublicationYear();
        Genre genre = update.genre() != null ? update.genre() : book.getGenre();
        Validator validator = new Validator();
        Book.validateDetails(validator, title, author, year, genre);
        validator.throwIfInvalid();

        List<String> changes = new ArrayList<>();
        if (!title.trim().equals(book.getTitle())) {
            changes.add("title '" + book.getTitle() + "' -> '" + title.trim() + "'");
        }
        if (!author.trim().equals(book.getAuthor())) {
            changes.add("author " + book.getAuthor() + " -> " + author.trim());
        }
        if (year != book.getPublicationYear()) {
            changes.add("year " + book.getPublicationYear() + " -> " + year);
        }
        if (genre != book.getGenre()) {
            changes.add("genre " + book.getGenre().label() + " -> " + genre.label());
        }
        if (changes.isEmpty()) {
            return book;
        }
        book.setTitle(title);
        book.setAuthor(author);
        book.setPublicationYear(year);
        book.setGenre(genre);
        events.publish(LibraryEventType.BOOK_UPDATED, "Updated [" + book.getIsbn() + "]: " + String.join(", ", changes),
                null, book.getIsbn());
        return book;
    }

    /**
     * Removes a book and all its copies. Refused while a copy is borrowed or in transit; active
     * reservations are cancelled and their patrons are told.
     */
    public Book removeBook(String isbn) {
        Book book = getBook(isbn);
        List<BookCopy> bookCopies = copiesOf(book.getIsbn());
        long outOfLibrary = bookCopies.stream()
                .filter(c -> c.getStatus() == CopyStatus.BORROWED || c.getStatus() == CopyStatus.IN_TRANSIT)
                .count();
        if (outOfLibrary > 0) {
            throw new InvalidOperationException("Cannot remove " + Text.quote(book.getTitle()) + ": "
                    + Text.plural(outOfLibrary, "copy is", "copies are") + " borrowed or in transit."
                    + " Remove it once every copy is back on a shelf.");
        }
        int cancelled = holds.cancelForRemovedBook(book);
        bookCopies.forEach(copy -> copies.deleteById(copy.getId()));
        books.deleteById(book.getIsbn());
        events.publish(LibraryEventType.BOOK_REMOVED, "Removed " + book + " [" + book.getIsbn() + "] and its "
                + Text.plural(bookCopies.size(), "copy", "copies")
                + (cancelled > 0 ? "; cancelled " + Text.plural(cancelled, "reservation", "reservations") : ""),
                null, book.getIsbn());
        return book;
    }

    /** Removes one copy (lost or damaged). Only a copy that is on a shelf and not on hold can be removed. */
    public BookCopy removeCopy(String copyId) {
        BookCopy copy = copies.getRequired(copyId, "Copy");
        if (!copy.isAvailable()) {
            throw new InvalidOperationException("Copy " + copy.getId() + " is " + copy.getStatus().label()
                    + "; only an available copy can be removed");
        }
        copies.deleteById(copy.getId());
        String title = books.findById(copy.getIsbn()).map(Book::getTitle).orElse(copy.getIsbn());
        events.publish(LibraryEventType.COPY_REMOVED, "Removed copy " + copy.getId() + " of " + Text.quote(title),
                null, copy.getIsbn());
        return copy;
    }

    /** Finds a book by ISBN-10 or ISBN-13, hyphens allowed. */
    public Book getBook(String isbn) {
        String key = Isbn.normalize(isbn).orElseThrow(() ->
                new ValidationException("isbn", "must be a valid ISBN-10 or ISBN-13 (the check digit is verified)"));
        return books.findById(key).orElseThrow(() -> new NotFoundException("Book with ISBN", key));
    }

    public Optional<Book> findBook(String isbn) {
        return Isbn.normalize(isbn).flatMap(books::findById);
    }

    /** Every book, sorted by title. */
    public List<Book> listBooks() {
        return books.findAll().stream()
                .sorted(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Books that match the query in the chosen field, best match first, then by title. */
    public List<Book> search(SearchField field, String query) {
        Objects.requireNonNull(field, "field");
        if (query == null || query.isBlank()) {
            throw new ValidationException("query", "must not be empty");
        }
        SearchStrategy strategy = field.strategy();
        record Hit(Book book, int relevance) {
        }
        return books.findAll().stream()
                .map(book -> new Hit(book, strategy.relevance(book, query)))
                .filter(hit -> hit.relevance() > 0)
                .sorted(Comparator.comparingInt(Hit::relevance).reversed()
                        .thenComparing(hit -> hit.book().getTitle(), String.CASE_INSENSITIVE_ORDER))
                .map(Hit::book)
                .toList();
    }

    public List<BookCopy> copiesOf(String isbn) {
        String key = getBook(isbn).getIsbn();
        return copies.findAll(copy -> copy.getIsbn().equals(key));
    }

    public int bookCount() {
        return books.count();
    }

    private List<BookCopy> createCopies(Book book, Branch branch, int count) {
        List<BookCopy> created = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            created.add(copies.save(new BookCopy(copyIds.next(), book.getIsbn(), branch.getId(), clock.today())));
        }
        return created;
    }

    private static String ids(List<BookCopy> created) {
        return created.stream().map(BookCopy::getId).toList().toString();
    }
}
