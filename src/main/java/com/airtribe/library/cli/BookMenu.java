package com.airtribe.library.cli;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Genre;
import com.airtribe.library.search.SearchField;
import com.airtribe.library.service.BookUpdate;
import com.airtribe.library.service.CatalogService;
import com.airtribe.library.service.InventoryService;
import com.airtribe.library.service.InventoryService.BookAvailability;
import com.airtribe.library.service.InventoryService.Counts;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.util.Text;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Book management: add, update, remove, search, list, and manage copies. */
final class BookMenu extends BaseSection {

    private final CatalogService catalog;
    private final InventoryService inventory;
    private final LendingService lending;

    BookMenu(ConsoleIO io, Pickers pick, LibrarySession session, CatalogService catalog,
             InventoryService inventory, LendingService lending) {
        super(io, pick, session);
        this.catalog = catalog;
        this.inventory = inventory;
        this.lending = lending;
        add("Add a book", this::addBook);
        add("Update a book", this::updateBook);
        add("Remove a book", this::removeBook);
        add("Search books (title, author or ISBN)", this::search);
        add("List all books", this::listAll);
        add("View a book and its copies", this::viewBook);
        add("Add copies of a book", this::addCopies);
        add("Remove a copy (lost or damaged)", this::removeCopy);
    }

    @Override
    public String title() {
        return "Books";
    }

    private void addBook() {
        String isbn = io.readLine("ISBN (ISBN-10 or ISBN-13, hyphens allowed): ");
        String title = io.readLine("Title: ");
        String author = io.readLine("Author: ");
        int year = io.readInt("Publication year: ", 0, 9999);
        Genre genre = io.choose("Genre:", List.of(Genre.values()), Genre::label, null);
        int copies = io.readInt("Number of copies (press Enter for 1): ", 0, CatalogService.MAX_COPIES_PER_REQUEST, 1);
        Branch branch = copies > 0 ? pick.branch("Branch for the copies", session.workingBranch()) : null;
        Book book = Book.builder().isbn(isbn).title(title).author(author).publicationYear(year).genre(genre).build();
        catalog.addBook(book, branch == null ? null : branch.getId(), copies);
        io.println("Added " + Formats.book(book));
        printCopies(book);
    }

    private void updateBook() {
        Book book = pick.book("Book to update");
        io.println("Press Enter to keep the value in [brackets]. The ISBN cannot change.");
        String title = io.readOptional("Title [" + book.getTitle() + "]: ");
        String author = io.readOptional("Author [" + book.getAuthor() + "]: ");
        Integer year = io.readOptionalInt("Publication year [" + book.getPublicationYear() + "]: ", 0, 9999);
        Genre genre = io.choose("Genre:", List.of(Genre.values()), Genre::label, book.getGenre());
        Book updated = catalog.updateBook(book.getIsbn(), new BookUpdate(title, author, year, genre));
        io.println("Saved: " + Formats.book(updated));
    }

    private void removeBook() {
        Book book = pick.book("Book to remove");
        int copies = catalog.copiesOf(book.getIsbn()).size();
        if (!io.confirm("Remove " + Text.quote(book.getTitle()) + " and its " + Text.plural(copies, "copy", "copies") + "?")) {
            io.println("Nothing was removed.");
            return;
        }
        catalog.removeBook(book.getIsbn());
        io.println("Removed " + Text.quote(book.getTitle()) + ".");
    }

    private void search() {
        SearchField field = io.chooseInline("Search in", List.of(SearchField.values()), SearchField::label, SearchField.ANY);
        String query = io.readRequired("Search for: ");
        List<Book> hits = catalog.search(field, query);
        printBooks(hits);
        io.println("  " + Text.plural(hits.size(), "book", "books") + " found, best match first");
    }

    private void listAll() {
        List<Book> books = catalog.listBooks();
        printBooks(books);
        io.println("  " + Text.plural(books.size(), "book", "books") + " in the catalogue");
    }

    private void viewBook() {
        Book book = pick.book("Book");
        io.println("  Title:   " + book.getTitle());
        io.println("  Author:  " + book.getAuthor());
        io.println("  Year:    " + book.getPublicationYear());
        io.println("  Genre:   " + book.getGenre().label());
        io.println("  ISBN-13: " + book.getIsbn());
        printCopies(book);
    }

    private void addCopies() {
        Book book = pick.book("Book");
        int count = io.readInt("How many copies (press Enter for 1): ", 1, CatalogService.MAX_COPIES_PER_REQUEST, 1);
        Branch branch = pick.branch("Branch for the copies", session.workingBranch());
        List<BookCopy> created = catalog.addCopies(book.getIsbn(), branch.getId(), count);
        io.println("Added " + Text.plural(created.size(), "copy", "copies") + " of " + Text.quote(book.getTitle())
                + " at " + branch.getName() + ".");
        printCopies(book);
    }

    private void removeCopy() {
        String copyId = io.readRequired("Copy ID to remove (see 'View a book and its copies'): ");
        if (!io.confirm("Remove copy " + copyId.toUpperCase() + "?")) {
            io.println("Nothing was removed.");
            return;
        }
        BookCopy removed = catalog.removeCopy(copyId);
        io.println("Removed copy " + removed.getId() + ".");
    }

    private void printBooks(List<Book> books) {
        Map<String, Counts> everywhere = countsByIsbn(inventory.availability(null));
        String branchId = session.workingBranch().getId();
        Map<String, Counts> here = countsByIsbn(inventory.availability(branchId));
        Counts none = new Counts(0, 0, 0, 0, 0);
        table(List.of("ISBN", "Title", "Author", "Year", "Genre", "On shelf here", "On shelf / copies (all)"),
                books.stream().map(book -> {
                    Counts all = everywhere.getOrDefault(book.getIsbn(), none);
                    Counts local = here.getOrDefault(book.getIsbn(), none);
                    return List.of(book.getIsbn(), book.getTitle(), book.getAuthor(),
                            String.valueOf(book.getPublicationYear()), book.getGenre().label(),
                            String.valueOf(local.available()), all.available() + " / " + all.total());
                }).toList());
        io.println("  'Here' is the working branch, " + session.workingBranch().getName() + ".");
    }

    private void printCopies(Book book) {
        List<BookCopy> copies = catalog.copiesOf(book.getIsbn());
        io.println("  Copies:");
        table(List.of("Copy", "Branch", "Status", "Details"), copies.stream().map(copy -> List.of(
                copy.getId(), pick.branchName(copy.getBranchId()), copy.getStatus().label(), details(copy))).toList());
    }

    private String details(BookCopy copy) {
        if (copy.getStatus() == CopyStatus.ON_HOLD) {
            return "held for " + copy.getHeldForPatronId() + " " + pick.patronName(copy.getHeldForPatronId());
        }
        if (copy.getStatus() == CopyStatus.BORROWED) {
            return lending.findActiveLoanForCopy(copy.getId())
                    .map(loan -> "borrowed by " + pick.patronName(loan.getPatronId()) + ", due " + loan.getDueDate()
                            + (loan.isOverdue(session.today()) ? " (OVERDUE)" : ""))
                    .orElse("");
        }
        return "";
    }

    private static Map<String, Counts> countsByIsbn(List<BookAvailability> availability) {
        Map<String, Counts> map = new HashMap<>();
        availability.forEach(a -> map.put(a.book().getIsbn(), a.copies()));
        return map;
    }
}
