# Library Management System

Library Management System is a console application in Java 17 that helps librarians run a library with several branches. It manages the catalogue (books and their physical copies), patrons and their borrowing history, checkouts, returns and renewals, and the inventory of available and borrowed books. It also covers all three optional extensions: **multiple branches** with transfers between them, **reservations** with notifications when a reserved book becomes available, and **recommendations** based on each patron's borrowing history and preferred genres.

Everything is kept in memory (no database or files, as the brief asks). The code is built to show Object-Oriented Programming (encapsulation, inheritance, polymorphism, abstraction), the SOLID principles, design patterns (Factory, Builder, Strategy, Observer, Template Method, Composite, Command, Repository), the Java collections, and logging with SLF4J and Logback.

`Main` opens an **interactive menu**: pick a section, pick an action, answer the questions, and the result is printed with a live feed of what happened (`[event]` and `[notify]` lines). It starts with a sample library of 3 branches, 28 books, 39 copies and 6 patrons with two months of borrowing history, so every feature can be tried at once. `Main --demo` runs a **guided demo** that calls every feature in order and prints each result and each refused request.

## Contents

- [Features](#features)
- [Requirements](#requirements)
- [How to build and run](#how-to-build-and-run)
- [Using the menu](#using-the-menu)
- [Guided demo output](#guided-demo-output)
- [Project structure](#project-structure)
- [Class diagram](#class-diagram)
- [What happens when a reserved book is returned](#what-happens-when-a-reserved-book-is-returned)
- [Design patterns](#design-patterns)
- [OOP and SOLID in this project](#oop-and-solid-in-this-project)
- [Java collections and why each one](#java-collections-and-why-each-one)
- [The recommendation system](#the-recommendation-system)
- [Logging](#logging)
- [Errors and validation](#errors-and-validation)
- [Testing](#testing)
- [Where each requirement is demonstrated](#where-each-requirement-is-demonstrated)
- [Notes and limits](#notes-and-limits)

## Features

| Area | What you can do |
|---|---|
| **Book management** | Add a book (ISBN, title, author, publication year, genre) with any number of copies at a branch; update its details; remove it; add or remove single copies; view a book with every copy and where it is. |
| **Search** | Search by title, by author, by ISBN, or all three at once. Matching ignores case, accents and punctuation ("tolkien" finds "J.R.R. Tolkien"); an ISBN-10 finds the book stored under its ISBN-13; three or more digits find a partial ISBN. Results are ranked: exact match, then "starts with", then a word match, then "contains". |
| **Patron management** | Register Student, Faculty or Standard members, update their name, email, phone and preferred genres, change their membership type, and list them with books out, overdue books and unread notifications. |
| **Borrowing history** | For each patron: every loan they ever had (newest first) with dates, status and late fee, plus totals: books out, overdue, returned late, fees paid. |
| **Lending** | Check out, return and renew. Limits come from the membership type: Students 3 books for 14 days, Faculty 10 books for 30 days, Standard 5 books for 21 days. Late fees: Students 2.00 a day (at most 50.00 per loan), Faculty none, Standard 5.00 a day. |
| **Inventory** | Copies available, borrowed, on hold and in transit, per branch and in total; lists of available books and borrowed books. |
| **Multiple branches** | Add branches, choose the branch you work at, and transfer a copy to another branch in two steps (send, then receive). A book returned at another branch stays there. |
| **Reservations** | Reserve a book that is checked out, for pickup at a branch. The queue is first come, first served. When a copy comes back, it is put on hold for the first patron, who is notified. A hold not collected in 3 days expires and the copy goes to the next patron. |
| **Notifications** | Each patron has an inbox. Notices are sent when a reserved book is ready, a hold expires, a reservation is cancelled, or a book becomes overdue, through in-app, email and SMS channels (email and SMS are simulated and written to the log). |
| **Recommendations** | Five strategies: favourite genres, favourite authors, readers with similar taste (collaborative filtering), most popular, and a hybrid of all four. Each suggestion says why it was made and whether a copy is on the shelf. |
| **Library date** | Move the library date forward to see due dates pass, overdue notices go out, holds expire and late fees grow, without waiting. |
| **Activity and logs** | Recent activity and event counts in the menu; a full audit trail, warnings and errors in `logs/library.log`. |

Rules the system enforces (a broken rule gives a clear error, never a crash):

- An ISBN must be a real ISBN-10 or ISBN-13: the check digit is verified. It is stored as ISBN-13, so the same book cannot be added twice under its two ISBNs.
- Title and author must not be empty (at most 200 and 120 characters); the publication year must be between 1450 and next year; a genre is required. **All problems in one request are reported together.**
- Patron emails must be valid and unique (case does not matter); a phone number is optional but must have 8 to 15 digits.
- A patron with an overdue book cannot borrow more. Nobody can borrow two copies of the same book, or more books than their membership allows.
- A loan can be renewed up to 2 times (3 for Faculty), not when it is overdue, and not when someone is waiting for the book.
- A copy changes state only along allowed paths: a borrowed copy cannot be transferred, a copy in transit cannot be lent, a copy on hold can only be borrowed by the patron it is held for.
- A book cannot be removed while a copy is borrowed or in transit. Removing it cancels its reservations and tells the patrons.
- A reservation is only allowed when no copy is on the shelf at the pickup branch, and a patron cannot reserve a book twice or reserve a book they already have.

## Requirements

- **JDK 17 or newer** and **Maven 3.8 or newer**. Built and tested with Eclipse Temurin 17.0.21 and Maven 3.9.5; the jar also ran on Microsoft OpenJDK 17.0.9. Check with `java -version` and `mvn -v`.
- Libraries (downloaded by Maven): SLF4J 2.0.20 (logging API), Logback 1.5.38 (logging implementation), JUnit 5.14.5 (tests only).

## How to build and run

Run these from the project root, the folder that contains `pom.xml`.

```bash
mvn clean package                                  # compiles, runs the 125 tests, builds the jar
java -jar target/library-management-system.jar   # the interactive menu with the sample library
java -jar target/library-management-system.jar --demo    # the guided demo
java -jar target/library-management-system.jar --empty   # the menu with an empty library
java -jar target/library-management-system.jar --help
```

Without building a jar:

```bash
mvn test                                           # only the tests
mvn compile exec:java                              # the menu
mvn compile exec:java -Dexec.args="--demo"         # the demo (in PowerShell: "-Dexec.args=--demo")
```

**IDE (IntelliJ IDEA, Eclipse, VS Code):** open the folder as a Maven project and run `com.airtribe.library.app.Main`. To start the demo instead, add `--demo` under *Run > Edit Configurations > Program arguments*. Tests run from `src/test/java` with JUnit 5.

- The menu prints `Library Management System started` and a summary of the sample library, then the main menu. Type the number of an option and press Enter; `0` goes back, and `0` in the main menu exits.
- Where a question says "press Enter", pressing Enter without typing takes the value shown (or keeps the current value when updating).
- Books, patrons and loans can be picked without knowing their IDs: type an ID, an ISBN or a few words from the name or title, or just press Enter to choose from a numbered list.
- Log lines go to `logs/library.log`. The console shows only `ERROR` lines, so they do not mix with the menu; add `-DCONSOLE_LOG_LEVEL=INFO` before `-jar` to see everything on the console too.

## Using the menu

The main menu, with the status line at the top (the date, the branch you work at, overdue loans, holds waiting to be collected):

```text
==================== Library Management System ====================
 Date 2026-12-20 | Working branch: BR-01 Central Library | Overdue loans: 1 | Holds ready: 0
   1. Books
   2. Patrons
   3. Lending (check out, return, renew)
   4. Inventory and branches
   5. Reservations and notifications
   6. Recommendations
   7. Library date, activity and demo
   0. Exit
```

Every section and its actions:

| Section | Actions |
|---|---|
| 1. Books | Add a book; Update a book; Remove a book; Search books (title, author or ISBN); List all books; View a book and its copies; Add copies of a book; Remove a copy (lost or damaged) |
| 2. Patrons | Register a patron; Update a patron's details; Change a patron's membership type; View a patron and their borrowing history; List patrons; Read a patron's notifications |
| 3. Lending | Check out a book; Return a book; Renew a loan; List active loans; List overdue loans |
| 4. Inventory and branches | Inventory summary by branch; Available books; Borrowed books; List branches; Add a branch; Switch the working branch; Transfer a copy to another branch; Receive a transfer; List transfers |
| 5. Reservations and notifications | Reserve a book that is checked out; Cancel a reservation; View the queue for a book; List active reservations; List all notifications sent |
| 6. Recommendations | Recommend books for a patron; Compare every strategy for a patron; How the recommendations work |
| 7. Library date, activity and demo | Move the library date forward; Show recent activity; Count events by type; Run the guided demo (on its own library, your data is not touched) |

### Example session

This is a real session with the sample library. What was typed is shown after each prompt; `<-` notes are not part of the output, and the menus printed between actions are left out. Dates and IDs depend on the day you run it.

```text
Library Management System started
Sample library loaded: 3 branches, 28 books, 39 copies, 6 patrons and two months of borrowing history.
Type the number of an option and press Enter. Logs go to logs/library.log.
...
Choose an option: 3                                            <- Lending
Choose an option: 1                                            <- Check out a book
--- Check out a book ---
Branch: Central Library (the working branch)
Patron (patron ID or name; press Enter to choose from the list): arjun
  Selected: P-006 Arjun Das (Standard, arjun.das@example.com)
Book (ISBN or words from the title or author; press Enter to list all): martian
  Selected: 'The Martian' by Andy Weir (2014, Science fiction) [9780553418026]
  [event] Arjun Das (P-006) borrowed 'The Martian' (copy C-0015) at Central Library, due 2027-01-10 [L-0023]
Checked out 'The Martian' (copy C-0015) to Arjun Das. Due back 2027-01-10. Loan L-0023.

Choose an option: 1                                            <- a patron with an overdue book
--- Check out a book ---
Branch: Central Library (the working branch)
Patron (patron ID or name; press Enter to choose from the list): meera
  Selected: P-003 Meera Iyer (Standard, meera.iyer@example.com)
Book (ISBN or words from the title or author; press Enter to list all): dune
  Selected: 'Dune' by Frank Herbert (1965, Science fiction) [9780441172719]
Error [INVALID_OPERATION]: Meera Iyer has 1 overdue book ('Nineteen Eighty-Four'). Return them before borrowing more.

Choose an option: 2                                            <- Return a book
--- Return a book ---
Branch: Central Library (the working branch)
Copy being returned (copy ID; press Enter to choose from the active loans):
Active loans:
   1. C-0017  'Nineteen Eighty-Four' - Meera Iyer, due 2026-12-17 (OVERDUE) [L-0016]
   2. C-0008  'The Pragmatic Programmer' - Karan Singh, due 2026-12-22 [L-0017]
   3. C-0023  'Harry Potter and the Philosopher's Stone' - Asha Rao, due 2026-12-29 [L-0019]
   ...
   8. C-0015  'The Martian' - Arjun Das, due 2027-01-10 [L-0023]
Choose 1-8: 3                                                  <- Arjun Das has reserved this book
  [event] Asha Rao returned 'Harry Potter and the Philosopher's Stone' (copy C-0023) at Central Library, on time
  [event] R-001: 'Harry Potter and the Philosopher's Stone' (copy C-0023) is on hold for Arjun Das at Central Library until 2026-12-23
  [notify] To Arjun Das <arjun.das@example.com>: Your reserved book is ready
Returned 'Harry Potter and the Philosopher's Stone' (copy C-0023) from Asha Rao: on time, no fee.
This copy is now on hold for Arjun Das (reservation R-001) until 2026-12-23. Put it on the holds shelf.

Choose an option: 0
 Date 2026-12-20 | Working branch: BR-01 Central Library | Overdue loans: 1 | Holds ready: 1
Choose an option: 5                                            <- Reservations and notifications
Choose an option: 4                                            <- List active reservations
--- List active reservations ---
  Reservation  Title                                     Patron     Pickup branch    Status            Position  Hold until
  -----------  ----------------------------------------  ---------  ---------------  ----------------  --------  ----------
  R-001        Harry Potter and the Philosopher's Stone  Arjun Das  Central Library  Ready for pickup  -         2026-12-23
  Holds are kept for 3 days; move the library date forward to see them expire.

Choose an option: 0
Choose an option: 6                                            <- Recommendations
Choose an option: 1
--- Recommend books for a patron ---
Patron (patron ID or name; press Enter to choose from the list): asha
  Selected: P-001 Asha Rao (Student, asha.rao@example.com)
Strategy (1 Hybrid: all signals combined, 2 Favourite genres, 3 Favourite authors, 4 Readers with similar taste, 5 Most popular), press Enter for Hybrid: all signals combined:
How many books (press Enter for 5):
Recommended for Asha Rao (Hybrid: all signals combined):
  #  Title                       Author                          Genre       Score  On shelf  Why
  -  --------------------------  ------------------------------  ----------  -----  --------  -------------------------------------------------------------
  1  The Two Towers              J.R.R. Tolkien                  Fantasy     0.55   yes       You borrowed 3 Fantasy books and Fantasy is a preferred genre
  2  Clean Code                  Robert C. Martin                Technology  0.45   yes       Borrowed by 1 reader with similar taste
  3  Effective Java              Joshua Bloch                    Technology  0.38   yes       Borrowed by 1 reader with similar taste
  4  Head First Design Patterns  Eric Freeman, Elisabeth Robson  Technology  0.38   no        Borrowed by 1 reader with similar taste
  5  The Pragmatic Programmer    Andrew Hunt, David Thomas       Technology  0.38   yes       Borrowed by 1 reader with similar taste

Choose an option: 0
Choose an option: 1                                            <- Books
Choose an option: 4                                            <- Search books
--- Search books (title, author or ISBN) ---
Search in (1 Title, 2 Author, 3 ISBN, 4 Title, author or ISBN), press Enter for Title, author or ISBN:
Search for: tolkien
  ISBN           Title                       Author          Year  Genre    On shelf here  On shelf / copies (all)
  -------------  --------------------------  --------------  ----  -------  -------------  -----------------------
  9780547928210  The Fellowship of the Ring  J.R.R. Tolkien  1954  Fantasy  1              1 / 1
  9780547928227  The Hobbit                  J.R.R. Tolkien  1937  Fantasy  1              2 / 2
  9780547928203  The Two Towers              J.R.R. Tolkien  1954  Fantasy  0              1 / 1
  'Here' is the working branch, Central Library.
  3 books found, best match first

Choose an option: 0
Choose an option: 0
Goodbye.
```

A request with several mistakes lists all of them (*Books > Add a book* with ISBN `123`, an empty title and author, and year `1200`):

```text
Error [VALIDATION_ERROR]: please fix these and try again:
  - isbn: must be a valid ISBN-10 or ISBN-13 (the check digit is verified)
  - title: must not be empty
  - author: must not be empty
  - publicationYear: must be between 1450 and 2027
```

### The sample library

`SampleData` builds the starting library through the normal services, so it follows every rule. It moves the clock back 60 days, replays two months of borrowing, and ends on today's date.

| Patron | Type | Prefers | State today |
|---|---|---|---|
| P-001 Asha Rao | Student | Fantasy, Science fiction | Has *Harry Potter* and *Foundation*; read Tolkien and *Dune* before |
| P-002 Rahul Mehta | Faculty | Technology, Science | Has *A Brief History of Time* |
| P-003 Meera Iyer | Standard | Mystery | *Nineteen Eighty-Four* is 3 days overdue (fee so far 15.00), so she cannot borrow |
| P-004 Karan Singh | Student | Technology | Has *The Pragmatic Programmer* and *Head First Design Patterns* |
| P-005 Priya Nair | Standard | History, Biography | Has *Cosmos* |
| P-006 Arjun Das | Standard | none | New member with no history; waiting for *Harry Potter* (reservation R-001) |

One copy of *Dune* is in transit from Hillview Branch to Central Library (transfer T-001). Meera's overdue notice is sent when the menu starts.

## Guided demo output

`--demo` (or menu 7 > 4) builds a new, empty library whose date starts at 2026-12-01, so the output is the same on every run. Here it is, shortened: `...` marks lines left out.

```text
==================== Step 1: Branches and books (add, update, remove) ====================
> addBook("Dune", 2 copies at Central Library)
  [event] Added 'Dune' by Frank Herbert (1965) [9780441172719] with 2 copies at Central Library [C-0001, C-0002]
  -> 'Dune' by Frank Herbert (1965) [9780441172719]
...
Every problem in a request is reported at once:
> Book.builder().isbn("978-0-00-000000-1").title(" ").author("").publicationYear(1200).build()
  ERROR [VALIDATION_ERROR] Validation failed: isbn must be a valid ISBN-10 or ISBN-13 (the check digit is verified); title must not be empty; author must not be empty; publicationYear must be between 1450 and 2027
The ISBN-10 of Dune is converted to its ISBN-13, so it is caught as a duplicate:
> addBook(ISBN "0-441-17271-7", "Dune")
  ERROR [DUPLICATE] ISBN 9780441172719 is already in the catalogue: 'Dune' by Frank Herbert (1965)

==================== Step 2: Search by title, author or ISBN ====================
> search(AUTHOR, "tolkien")
  -> 2 books: 'The Fellowship of the Ring', 'The Hobbit, or There and Back Again'
> search(ISBN, "0-441-17271-7")
  -> 1 book: 'Dune'
...
==================== Step 3: Patrons (Factory pattern, polymorphism) ====================
> register(STUDENT, "Asha Rao")
  [event] Registered P-001 Asha Rao (Student): up to 3 books for 14 days
  -> P-001 Asha Rao (Student) is a StudentPatron: 3 books at a time, 14 days per loan, 2 renewals, late fee 2.00 a day
> register(FACULTY, "Rahul Mehta")
  -> P-002 Rahul Mehta (Faculty) is a FacultyPatron: 10 books at a time, 30 days per loan, 3 renewals, late fee 0.00 a day
...
==================== Step 4: Checkout (limits come from the patron's subclass) ====================
A student may have 3 books:
> checkout(Asha Rao, 'Murder on the Orient Express', Central Library)
  ERROR [LIMIT_EXCEEDED] Asha Rao already has 3 of the 3 books allowed for Student members
> checkout(Meera Iyer, 'Foundation', Central Library)
  ERROR [NOT_AVAILABLE] No copy of 'Foundation' is available at Central Library. Available at: Riverside Branch (1). Borrow it there, or transfer a copy to Central Library.

==================== Step 5: Multi-branch: transfer a copy ====================
> transferCopy(C-0003 Foundation, Central Library)
  [event] T-001: 'Foundation' (copy C-0003) sent from Riverside Branch to Central Library
  -> T-001 In transit
    Branch            Titles  Copies  Available  Borrowed  On hold  In transit
    ----------------  ------  ------  ---------  --------  -------  ----------
    Central Library   4       6       2          4         0        0
    Riverside Branch  2       2       1          0         0        1
    All branches      6       8       3          4         0        1
...
==================== Step 6: Reservations and notifications (Observer pattern) ====================
Asha returns Dune. The copy is held for Meera, first in the queue, and she is notified:
> returnBook(C-0001 'Dune', Central Library)
  [event] Asha Rao returned 'Dune' (copy C-0001) at Central Library, on time
  [event] R-001: 'Dune' (copy C-0001) is on hold for Meera Iyer at Central Library until 2026-12-04
  [notify] To Meera Iyer <meera.iyer@example.com>: Your reserved book is ready
  -> on time; now on hold for P-003 until 2026-12-04
Karan is second, so the held copy is not his:
> checkout(Karan Singh, 'Dune', Central Library)
  ERROR [NOT_AVAILABLE] No copy of 'Dune' is available at Central Library (1 copy is held for other patrons' reservations). ...
> checkout(Meera Iyer, 'Dune', Central Library)
  [event] Meera Iyer (P-003) borrowed 'Dune' (copy C-0001) at Central Library, due 2026-12-22 [L-0006]
  [event] Fulfilled R-001: Meera Iyer borrowed 'Dune'
...
Karan does not collect it. Four days later the hold expires and he is told:
> advanceDays(4)
  [event] Hold expired: R-002 'Dune' for Karan Singh was not collected by 2026-12-04
  [notify] To Karan Singh <karan.singh@example.com>: Your hold has expired
  [event] Library date moved forward 4 days to 2026-12-05: 1 hold expired, 0 overdue notices sent

==================== Step 7: Overdue loans, late fees and renewals ====================
> advanceDays(12)
  [event] 'Clean Code' (copy C-0006) borrowed by Asha Rao was due 2026-12-15 and is 1 day overdue
  [notify] To Asha Rao <asha.rao@example.com>: Overdue book
...
> returnBook(C-0006 'Clean Code', Riverside Branch)
  [event] Asha Rao returned 'Clean Code' (copy C-0006) at Riverside Branch, 2 days late, late fee 4.00; the copy now belongs to Riverside Branch (it came from Central Library)
...
Karan is now waiting for Foundation, so Meera cannot renew it again:
> renew(L-0005 'Foundation')
  ERROR [INVALID_OPERATION] 'Foundation' cannot be renewed because other patrons are waiting for it
...
==================== Step 10: Recommendations (Strategy, Template Method and Composite patterns) ====================
> recommend(Asha Rao, HYBRID, 3)
  -> 1. 'Foundation' (score 0.70): You borrowed 1 Science fiction book and Science fiction is a preferred genre
  -> 2. 'The Fellowship of the Ring' (score 0.55): You borrowed 1 Fantasy book and Fantasy is a preferred genre
...
A new patron with no history or preferences gets the popular books:
> recommend(Arjun Das, HYBRID, 3)
  -> 1. 'Dune' (score 0.15): Borrowed 3 times by members
...
==================== Step 11: Observer: listeners come and go ====================
Unsubscribing the console listener: the next call prints no [event] line,
but the activity log (another listener) still records it.
> register(STANDARD, "Quiet Reader")
  -> P-006 Quiet Reader (Standard) is a StandardPatron: 5 books at a time, 21 days per loan, 2 renewals, late fee 5.00 a day
Activity log total: 42 -> 43
```

## Project structure

```text
Library-Management-System/
├── pom.xml                       Java 17, SLF4J + Logback, JUnit 5; builds one runnable jar
├── README.md
├── src/main/java/com/airtribe/library/
│   ├── app/             Main (start-up and options), LibrarySystem (wires everything), SampleData
│   ├── cli/             The interactive console: ConsoleMenu, one class per section (BookMenu, PatronMenu,
│   │                    LendingMenu, InventoryMenu, ReservationMenu, RecommendationMenu, LibraryMenu),
│   │                    ConsoleIO (questions and answers), Pickers, TablePrinter, ConsoleFeed, GuidedDemo
│   ├── model/           Book (Builder), BookCopy (state machine), Branch, Patron (abstract) and
│   │                    StudentPatron / FacultyPatron / StandardPatron, Loan, Reservation, Transfer,
│   │                    Notification, and the enums Genre, CopyStatus, MembershipType, LoanStatus, ...
│   ├── factory/         PatronFactory
│   ├── repository/      Repository (interface), InMemoryRepository (generic, LinkedHashMap)
│   ├── service/         CatalogService, PatronService, LendingService, InventoryService, BranchService,
│   │                    ReservationService, RecommendationService, CalendarService, HoldManager (interface)
│   ├── search/          SearchStrategy and its implementations, SearchField
│   ├── recommendation/  RecommendationStrategy, ScoringRecommendationStrategy and its 5 strategies,
│   │                    RecommendationContext, RecommendationStrategyFactory
│   ├── event/           EventPublisher (subject), LibraryEventListener, LibraryEvent, ActivityLog
│   ├── notification/    NotificationService, NotificationChannel, email and SMS channels
│   ├── exception/       LibraryException (abstract) and its 6 subclasses, FieldError
│   └── util/            Isbn, Validator, IdGenerator, LibraryClock, Text
├── src/main/resources/logback.xml          logging: file logs/library.log, console ERROR only
└── src/test/java/com/airtribe/library/     125 JUnit 5 tests, and TestLibrary (a fresh library per test)
```

## Class diagram

The diagrams are written in [Mermaid](https://mermaid.js.org/), which GitHub draws automatically. They are split into four views so each stays readable. `BookBuilder` is the nested class `Book.Builder`. Every entity (`Book`, `BookCopy`, `Branch`, `Patron`, `Loan`, `Reservation`, `Transfer`, `Notification`) implements `Identifiable`.

### 1. Domain model

```mermaid
classDiagram
    direction TB

    class Identifiable {
        <<interface>>
        +getId() String
    }
    class Book {
        -String isbn
        -String title
        -String author
        -int publicationYear
        -Genre genre
        +builder()$ BookBuilder
        +setTitle(String) void
        +setAuthor(String) void
        +setPublicationYear(int) void
        +setGenre(Genre) void
    }
    class BookBuilder {
        +isbn(String) BookBuilder
        +title(String) BookBuilder
        +author(String) BookBuilder
        +publicationYear(Integer) BookBuilder
        +genre(Genre) BookBuilder
        +build() Book
    }
    class BookCopy {
        -String id
        -String isbn
        -String branchId
        -CopyStatus status
        -String heldForPatronId
        +markBorrowed() void
        +markReturned(String) void
        +placeOnHold(String) void
        +releaseHold() void
        +sendInTransit() void
        +receiveAt(String) void
    }
    class Branch {
        -String id
        -String name
        -String address
    }
    class Patron {
        <<abstract>>
        -String id
        -String name
        -String email
        -String phone
        -Set~Genre~ preferredGenres
        +getMembershipType()* MembershipType
        +getMaxActiveLoans()* int
        +getLoanPeriodDays()* int
        +getDailyLateFee()* BigDecimal
        +getMaxRenewals() int
        +calculateLateFee(long) BigDecimal
        +updateContact(String, String, String) void
    }
    class StudentPatron {
        +calculateLateFee(long) BigDecimal
    }
    class FacultyPatron {
        +getMaxRenewals() int
    }
    class StandardPatron
    class Loan {
        -String id
        -String copyId
        -String isbn
        -String patronId
        -LocalDate checkoutDate
        -LocalDate dueDate
        -LocalDate returnDate
        -int renewals
        -BigDecimal lateFee
        +isOverdue(LocalDate) boolean
        +daysOverdue(LocalDate) long
        +renew(LocalDate) void
        +close(LocalDate, String, BigDecimal) void
    }
    class Reservation {
        -String id
        -String isbn
        -String patronId
        -String pickupBranchId
        -ReservationStatus status
        -String heldCopyId
        -LocalDate holdExpiresOn
        +markReady(String, LocalDate, LocalDate) void
        +fulfil(LocalDate) void
        +cancel(LocalDate) void
        +expire(LocalDate) void
    }
    class Transfer {
        -String id
        -String copyId
        -String fromBranchId
        -String toBranchId
        -TransferStatus status
        +receive(LocalDate) void
    }
    class Notification {
        -String id
        -String patronId
        -String subject
        -String message
        -boolean read
    }
    class CopyStatus {
        <<enumeration>>
        AVAILABLE
        BORROWED
        ON_HOLD
        IN_TRANSIT
    }
    class MembershipType {
        <<enumeration>>
        STUDENT
        FACULTY
        STANDARD
    }
    class ReservationStatus {
        <<enumeration>>
        WAITING
        READY
        FULFILLED
        CANCELLED
        EXPIRED
    }

    Identifiable <|.. Book
    Identifiable <|.. Patron
    Patron <|-- StudentPatron
    Patron <|-- FacultyPatron
    Patron <|-- StandardPatron
    Patron --> MembershipType
    BookBuilder ..> Book : builds
    Book "1" --> "0..*" BookCopy : physical copies
    BookCopy --> CopyStatus
    BookCopy "0..*" --> "1" Branch : kept at
    Loan "0..*" --> "1" BookCopy : lends
    Loan "0..*" --> "1" Patron : borrowed by
    Reservation "0..*" --> "1" Book : for
    Reservation "0..*" --> "1" Patron : queued
    Reservation "0..*" --> "1" Branch : pickup at
    Reservation --> ReservationStatus
    Transfer "0..*" --> "1" BookCopy : moves
    Transfer --> Branch : from and to
    Notification "0..*" --> "1" Patron : inbox of
```

### 2. Services, repositories, events and notifications

```mermaid
classDiagram
    direction LR

    class LibrarySystem {
        +catalog() CatalogService
        +patrons() PatronService
        +lending() LendingService
        +inventory() InventoryService
        +branches() BranchService
        +reservations() ReservationService
        +recommendations() RecommendationService
        +calendar() CalendarService
    }
    class CatalogService {
        +addBook(Book, String, int) Book
        +updateBook(String, BookUpdate) Book
        +removeBook(String) Book
        +addCopies(String, String, int) List~BookCopy~
        +search(SearchField, String) List~Book~
    }
    class PatronService {
        +register(MembershipType, String, String, String, Set) Patron
        +update(String, PatronUpdate) Patron
        +changeMembership(String, MembershipType) Patron
        +history(String) BorrowingHistory
    }
    class LendingService {
        +checkout(String, String, String) Loan
        +returnBook(String, String) ReturnReceipt
        +renew(String) Loan
        +sendOverdueNotices() int
    }
    class InventoryService {
        +summary() Summary
        +summaryByBranch() List~Summary~
        +availableBooks(String) List
        +borrowedBooks() List
    }
    class BranchService {
        +addBranch(String, String) Branch
        +transferCopy(String, String) Transfer
        +receiveTransfer(String) Transfer
    }
    class HoldManager {
        <<interface>>
        +offerCopy(BookCopy) Optional~Reservation~
        +onCheckout(String, BookCopy) void
        +hasWaitingReservations(String) boolean
        +cancelForRemovedBook(Book) int
    }
    class ReservationService {
        +reserve(String, String, String) Reservation
        +cancel(String) Reservation
        +expireHolds() int
        +queueFor(String) List~Reservation~
    }
    class CalendarService {
        +advanceDays(int) DayReport
        +runDailyChecks() DayReport
    }
    class RecommendationService {
        +recommend(String, RecommendationType, int) List~Recommendation~
        +register(RecommendationType, RecommendationStrategy) void
    }
    class Repository~T~ {
        <<interface>>
        +save(T) T
        +findById(String) Optional~T~
        +findAll(Predicate) List~T~
        +deleteById(String) boolean
    }
    class InMemoryRepository~T~ {
        -Map items
    }
    class EventPublisher {
        -List~LibraryEventListener~ listeners
        +subscribe(LibraryEventListener) void
        +unsubscribe(LibraryEventListener) boolean
        +publish(LibraryEventType, String) LibraryEvent
    }
    class LibraryEventListener {
        <<interface>>
        +onEvent(LibraryEvent) void
    }
    class ActivityLog {
        -Deque~LibraryEvent~ recent
        -EnumMap counts
    }
    class NotificationService {
        -List~NotificationChannel~ channels
        +inbox(String) List~Notification~
        +send(Patron, String, String) Notification
    }
    class NotificationChannel {
        <<interface>>
        +supports(Patron) boolean
        +deliver(Patron, Notification) void
    }
    class EmailNotificationChannel
    class SmsNotificationChannel
    class ConsoleFeed

    LibrarySystem *-- CatalogService
    LibrarySystem *-- PatronService
    LibrarySystem *-- LendingService
    LibrarySystem *-- ReservationService
    LibrarySystem *-- BranchService
    LibrarySystem *-- InventoryService
    LibrarySystem *-- RecommendationService
    LibrarySystem *-- CalendarService
    LibrarySystem *-- EventPublisher
    HoldManager <|.. ReservationService
    CatalogService --> HoldManager : new copies
    LendingService --> HoldManager : returns and checkouts
    BranchService --> HoldManager : received transfers
    CalendarService --> ReservationService : expire holds
    CalendarService --> LendingService : overdue notices
    CatalogService --> Repository : books, copies
    LendingService --> Repository : loans, copies, patrons
    Repository <|.. InMemoryRepository
    CatalogService ..> EventPublisher : publishes
    LendingService ..> EventPublisher : publishes
    ReservationService ..> EventPublisher : publishes
    EventPublisher o-- LibraryEventListener : notifies
    LibraryEventListener <|.. ActivityLog
    LibraryEventListener <|.. NotificationService
    LibraryEventListener <|.. ConsoleFeed
    NotificationService o-- NotificationChannel : delivers through
    NotificationChannel <|.. EmailNotificationChannel
    NotificationChannel <|.. SmsNotificationChannel
    NotificationChannel <|.. ConsoleFeed
```

### 3. Search and recommendation strategies

```mermaid
classDiagram
    direction TB

    class SearchStrategy {
        <<interface>>
        +relevance(Book, String) int
    }
    class TextFieldSearchStrategy {
        <<abstract>>
        #fieldValue(Book)* String
        +relevance(Book, String) int
        +normalize(String)$ String
    }
    class TitleSearchStrategy
    class AuthorSearchStrategy
    class IsbnSearchStrategy
    class AnyFieldSearchStrategy {
        -List~SearchStrategy~ strategies
    }
    class SearchField {
        <<enumeration>>
        TITLE
        AUTHOR
        ISBN
        ANY
        +strategy() SearchStrategy
    }
    class RecommendationStrategy {
        <<interface>>
        +name() String
        +recommend(Patron, RecommendationContext, int) List~Recommendation~
    }
    class ScoringRecommendationStrategy {
        <<abstract>>
        +score(Patron, RecommendationContext)* Map
        +recommend(Patron, RecommendationContext, int) List~Recommendation~
    }
    class GenreAffinityStrategy
    class AuthorAffinityStrategy
    class SimilarPatronsStrategy
    class PopularityStrategy
    class HybridRecommendationStrategy {
        -List~Component~ components
        +withDefaultWeights()$ HybridRecommendationStrategy
    }
    class RecommendationContext {
        -Map books
        -Map historyByPatron
        -Map borrowCounts
        -Set~String~ availableIsbns
    }
    class RecommendationStrategyFactory {
        +create(RecommendationType)$ RecommendationStrategy
    }
    class Recommendation {
        <<record>>
        Book book
        double score
        String reason
        boolean availableNow
    }

    SearchStrategy <|.. TextFieldSearchStrategy
    TextFieldSearchStrategy <|-- TitleSearchStrategy
    TextFieldSearchStrategy <|-- AuthorSearchStrategy
    SearchStrategy <|.. IsbnSearchStrategy
    SearchStrategy <|.. AnyFieldSearchStrategy
    AnyFieldSearchStrategy o-- SearchStrategy : best of
    SearchField ..> SearchStrategy : creates
    RecommendationStrategy <|.. ScoringRecommendationStrategy
    ScoringRecommendationStrategy <|-- GenreAffinityStrategy
    ScoringRecommendationStrategy <|-- AuthorAffinityStrategy
    ScoringRecommendationStrategy <|-- SimilarPatronsStrategy
    ScoringRecommendationStrategy <|-- PopularityStrategy
    ScoringRecommendationStrategy <|-- HybridRecommendationStrategy
    HybridRecommendationStrategy o-- ScoringRecommendationStrategy : weighted parts
    RecommendationStrategyFactory ..> RecommendationStrategy : creates
    ScoringRecommendationStrategy ..> RecommendationContext : reads
    ScoringRecommendationStrategy ..> Recommendation : returns
```

### 4. Console menu and exceptions

```mermaid
classDiagram
    direction TB

    class Main {
        +main(String[])$ void
    }
    class ConsoleApp {
        +create(LibrarySystem, ConsoleIO)$ ConsoleMenu
    }
    class ConsoleMenu {
        -List~MenuSection~ sections
        +run() void
    }
    class MenuSection {
        <<interface>>
        +title() String
        +actions() List~MenuAction~
    }
    class MenuAction {
        <<record>>
        String label
        Runnable command
    }
    class BaseSection {
        <<abstract>>
        #ConsoleIO io
        #Pickers pick
        #LibrarySession session
    }
    class GuidedDemo {
        +run() void
    }
    class LibraryException {
        <<abstract>>
        -String code
        +getCode() String
    }
    class ValidationException {
        -List~FieldError~ errors
    }
    class NotFoundException
    class DuplicateException
    class NotAvailableException
    class LimitExceededException
    class InvalidOperationException

    Main --> ConsoleApp : menu
    Main --> GuidedDemo : demo option
    ConsoleApp ..> ConsoleMenu : builds
    ConsoleMenu o-- MenuSection
    MenuSection o-- MenuAction
    MenuSection <|.. BaseSection
    BaseSection <|-- BookMenu
    BaseSection <|-- PatronMenu
    BaseSection <|-- LendingMenu
    BaseSection <|-- InventoryMenu
    BaseSection <|-- ReservationMenu
    BaseSection <|-- RecommendationMenu
    BaseSection <|-- LibraryMenu
    RuntimeException <|-- LibraryException
    LibraryException <|-- ValidationException : VALIDATION_ERROR
    LibraryException <|-- NotFoundException : NOT_FOUND
    LibraryException <|-- DuplicateException : DUPLICATE
    LibraryException <|-- NotAvailableException : NOT_AVAILABLE
    LibraryException <|-- LimitExceededException : LIMIT_EXCEEDED
    LibraryException <|-- InvalidOperationException : INVALID_OPERATION
```

In short:

- **Layers.** `cli` (the menu) only reads answers and prints results; it calls the services and holds no business rules. `service` holds all the rules and never prints anything. `model` objects protect their own state. `repository` stores them.
- **One composition root.** `LibrarySystem` is the only class that creates repositories and services. Every service receives what it needs through its constructor, so tests build a fresh library in one line (`TestLibrary`).
- **Copies, not just books.** A `Book` is a title; a `BookCopy` is a physical copy at a branch. This is what makes multiple branches, transfers and holds possible.
- **Events instead of calls.** Services publish `LibraryEvent`s to the `EventPublisher`; the activity log, the notification service and the console feed react on their own. No service calls the notification service.
- **One narrow interface for reservations.** The lending, catalogue and branch services only know the four-method `HoldManager` interface, not the whole `ReservationService`.

## What happens when a reserved book is returned

```mermaid
sequenceDiagram
    actor Librarian
    participant Menu as LendingMenu
    participant Lending as LendingService
    participant Copy as BookCopy
    participant Holds as ReservationService
    participant Events as EventPublisher
    participant Notify as NotificationService

    Librarian->>Menu: Return a book (copy C-0023)
    Menu->>Lending: returnBook("C-0023", "BR-01")
    Lending->>Lending: late fee = patron.calculateLateFee(daysLate)
    Lending->>Copy: markReturned("BR-01")
    Lending->>Events: publish(BOOK_RETURNED)
    Lending->>Holds: offerCopy(copy) through HoldManager
    Holds->>Copy: placeOnHold("P-006")
    Holds->>Events: publish(RESERVATION_READY, with a notice for P-006)
    Events->>Notify: onEvent(event)
    Notify->>Notify: save in the inbox, deliver by in-app, email and SMS
    Holds-->>Lending: reservation R-001
    Lending-->>Menu: ReturnReceipt (on time, held for R-001)
    Menu-->>Librarian: "This copy is now on hold for Arjun Das"
```

1. `LendingService` finds the active loan for the copy, asks the **patron object** for the late fee (each membership type has its own rule), closes the loan and returns the copy to the shelf at the branch where it was handed in.
2. It publishes `BOOK_RETURNED`, then offers the copy to `HoldManager`.
3. `ReservationService` looks for the first `WAITING` reservation for that book at that branch. It puts the copy `ON_HOLD` for that patron, marks the reservation `READY` until three days later, and publishes `RESERVATION_READY` with a notice for the patron.
4. `NotificationService` is subscribed to the publisher. It sees the notice, stores it in the patron's inbox, and sends it through every channel that can reach the patron (SMS only when there is a phone number).
5. If the patron borrows the book, the reservation becomes `FULFILLED`. If they do not come within three days, the daily check marks it `EXPIRED`, tells them, and offers the copy to the next patron in the queue.

## Design patterns

| Pattern | Where | Why |
|---|---|---|
| **Observer** | `EventPublisher` (subject) with `subscribe` / `unsubscribe`; `LibraryEventListener` (observer) implemented by `ActivityLog`, `NotificationService`, `ConsoleFeed` | Services announce what happened without knowing who cares. The notification system for reservations is an observer: adding SMS, or a new screen, needs no change to the lending or reservation code. A listener that throws is logged and does not stop the others. |
| **Strategy** | `SearchStrategy` (title, author, ISBN, any field), `RecommendationStrategy` (5 strategies), `NotificationChannel` (email, SMS, console) | The way to search, recommend or deliver is chosen at run time and the caller does not care which one it gets. |
| **Factory** | `PatronFactory`, `RecommendationStrategyFactory`, and the factory method `SearchField.strategy()` | `PatronFactory` is the only place that knows which `Patron` subclass goes with which membership type. Callers never call a subclass constructor. |
| **Builder** | `Book.Builder` | A book has five fields that are all validated together; the builder collects them and `build()` reports every problem at once instead of failing on the first. |
| **Template Method** | `TextFieldSearchStrategy`, `ScoringRecommendationStrategy` | The fixed steps (normalise and rank text; drop borrowed books, keep the top N with a heap, sort) are written once in the abstract class; subclasses only fill in the field to search or the scoring. |
| **Composite** | `HybridRecommendationStrategy`, `AnyFieldSearchStrategy` | A strategy made of other strategies, used exactly like a single one. |
| **Command** | `MenuAction` (label + `Runnable`), `MenuSection` | Each menu entry is an object; `ConsoleMenu` runs any of them the same way, inside one error handler. |
| **Repository** | `Repository<T>` and `InMemoryRepository<T>` | Storage behind an interface, so a database version could replace the in-memory one without changing any service. |

## OOP and SOLID in this project

### The four OOP concepts

| Concept | Where to look |
|---|---|
| **Encapsulation** | All fields are `private`. `Book` setters validate before changing anything; `BookCopy` changes status only through methods that check the transition (`sendInTransit()` on a borrowed copy is refused); `Loan` and `Reservation` guard their life cycle the same way. Collections are returned as copies or unmodifiable views (`getPreferredGenres()`, `findAll()`). |
| **Inheritance** | `Patron` → `StudentPatron`, `FacultyPatron`, `StandardPatron`; `LibraryException` → 6 exceptions; `TextFieldSearchStrategy` → title and author search; `ScoringRecommendationStrategy` → 5 strategies; `BaseSection` → 7 menu sections. |
| **Polymorphism** | `LendingService` calls `patron.getMaxActiveLoans()`, `getLoanPeriodDays()` and `calculateLateFee()` on a `Patron` and gets each subclass's answer (Students' fees are capped, Faculty pay nothing). The menu catches `LibraryException` and prints any subclass's code. Every strategy is used through its interface. |
| **Abstraction** | Abstract classes `Patron`, `LibraryException`, `TextFieldSearchStrategy`, `ScoringRecommendationStrategy`, `BaseSection`; interfaces `Repository`, `HoldManager`, `SearchStrategy`, `RecommendationStrategy`, `NotificationChannel`, `LibraryEventListener`, `MenuSection`, `Identifiable`. |

### SOLID

- **Single Responsibility.** Each class has one job: `CatalogService` books and copies, `LendingService` loans, `ReservationService` queues and holds, `NotificationService` delivery, `InventoryService` counting (read-only), `Validator` rule checks, `TablePrinter` layout, `ConsoleIO` questions and answers, `LibrarySystem` wiring.
- **Open/Closed.** New behaviour is added with new classes: a new membership type is a `Patron` subclass plus one line in `PatronFactory`; a new recommendation strategy can be registered with `RecommendationService.register(...)` (a test plugs one in); a new notification channel is passed to `NotificationService.addChannel(...)`; a new menu section is a new `MenuSection`. `LendingService`, `ConsoleMenu` and `EventPublisher` do not change.
- **Liskov Substitution.** Any `Patron` subclass works wherever a `Patron` is expected; `StudentPatron` narrows the fee (caps it) but keeps the contract (never negative, 0 when on time). Any `Repository` or `HoldManager` implementation can be used by the services.
- **Interface Segregation.** `HoldManager` exposes only the four reservation operations the lending, catalogue and branch services need. `NotificationChannel` has two methods; `LibraryEventListener` has one.
- **Dependency Inversion.** Services depend on interfaces (`Repository<T>`, `HoldManager`, strategies, channels, listeners) given to their constructors, never on concrete classes or globals. Only `LibrarySystem` knows the concrete classes. Even "today" is injected (`LibraryClock`), so tests fix the date.

## Java collections and why each one

| Collection | Where | Why |
|---|---|---|
| `LinkedHashMap<String, T>` | `InMemoryRepository` | O(1) lookup by ID, and listing in insertion order, which is also ID order and queue order (reservations are first come, first served). |
| `List<T>` / `ArrayList` | query results, loans of a patron, table rows | Ordered results that are sorted for display. |
| `Set<String>` / `HashSet` | `RecommendationContext` borrowing histories, available ISBNs | O(1) "has this patron read this book?" checks, used in every recommendation. |
| `EnumSet<Genre>` | `Patron.preferredGenres` | The compact, fast set for enum values. |
| `EnumMap` | inventory counts per `CopyStatus`, event counts in `ActivityLog`, genre weights, notification subjects | Array-backed maps keyed by an enum. |
| `ArrayDeque<LibraryEvent>` | `ActivityLog` | A bounded "most recent first" buffer: add at the front, drop from the back. |
| `PriorityQueue<Recommendation>` | `ScoringRecommendationStrategy` | A min-heap of size N keeps the top N of n candidates in O(n log N). |
| `TreeMap<String, Long>` | `LendingService` "available at" message | Branches listed in a stable, sorted order. |
| `CopyOnWriteArrayList` | `EventPublisher` listeners, notification channels | Safe to iterate while a listener subscribes or unsubscribes. |

## The recommendation system

Every strategy follows the same steps (`ScoringRecommendationStrategy`): score the candidate books, drop the ones the patron already borrowed and those that scored 0, keep the best N with a min-heap, and sort them best first (equal scores by title, so the output is stable).

| Strategy | Score for a candidate book | Reason shown |
|---|---|---|
| **Favourite genres** | +1 for each book the patron borrowed in that genre, +2 if it is a preferred genre | "You borrowed 3 Fantasy books and Fantasy is a preferred genre" |
| **Favourite authors** | How many books by the same author the patron borrowed | "You borrowed 1 book by J.R.R. Tolkien" |
| **Readers with similar taste** | For every other patron with at least one book in common: the Jaccard similarity of the two histories, \|A ∩ B\| / \|A ∪ B\|, added to each book they read that this patron has not | "Borrowed by 2 readers with similar taste" |
| **Most popular** | How many times the book was borrowed | "Borrowed 3 times by members" |
| **Hybrid** (default) | Each of the four scaled to 0..1 (divided by its best score), then weighted 35% genres, 30% similar readers, 20% authors, 15% popularity, and added | the reason of the part that contributed most |

Data structures: `RecommendationContext` is built once per request in one pass over the loans, O(loans), into hash maps and hash sets: `isbn → Book`, `patron → Set<isbn>`, `isbn → times borrowed`, and the set of ISBNs on a shelf. The similar-readers strategy then costs O(patrons × books per patron) with O(1) set lookups, and picking the top N of n candidates costs O(n log N).

A brand-new patron with no history and no preferences only has popularity scores, so the hybrid strategy gives them the most borrowed books (the "cold start" case). The demo shows this for Arjun Das.

## Logging

The code logs through the **SLF4J** API; **Logback** writes the log, configured in `src/main/resources/logback.xml`:

- Everything at `INFO` and above goes to `logs/library.log`, rolled every day and at 5 MB, kept for 7 days.
- The console shows only `ERROR`, so log lines do not interrupt the menu. Run with `-DCONSOLE_LOG_LEVEL=INFO` (or `WARN`) to see more, and `-DLOG_DIR=...` to write the log somewhere else.
- Tests use `src/test/resources/logback-test.xml`, which writes to `target/test-logs/` and keeps the test output clean.

What is logged, and at which level:

| Level | What | Where |
|---|---|---|
| `INFO` | Every library event: books added, checkouts, returns, renewals, reservations, holds, transfers, date changes (the audit trail) | `ActivityLog` (logger `com.airtribe.library.audit`) |
| `INFO` | Every email and SMS sent (they are simulated) | `EmailNotificationChannel`, `SmsNotificationChannel` |
| `INFO` | Start and stop of the application and the demo; a returned copy waiting at the wrong branch for a reservation | `Main`, `GuidedDemo`, `ReservationService` |
| `WARN` | Every refused request, with its error code and message | `ConsoleMenu`, `GuidedDemo` |
| `WARN` | An event that names an unknown patron | `NotificationService` |
| `ERROR` | Any unexpected exception, with its stack trace (the user sees a short message and is pointed to the log); a listener or a notification channel that throws | `ConsoleMenu`, `Main`, `EventPublisher`, `NotificationService` |

Lines from `logs/library.log` after the example session:

```text
2026-12-20 15:54:42.086 INFO  [main] com.airtribe.library.app.Main - Library Management System started with 28 books and 6 patrons
2026-12-20 15:54:42.158 INFO  [main] com.airtribe.library.audit - [BOOK_CHECKED_OUT] Arjun Das (P-006) borrowed 'The Martian' (copy C-0015) at Central Library, due 2027-01-10 [L-0023]
2026-12-20 15:54:42.158 WARN  [main] c.airtribe.library.cli.ConsoleMenu - 'Check out a book' refused [INVALID_OPERATION]: Meera Iyer has 1 overdue book ('Nineteen Eighty-Four'). Return them before borrowing more.
2026-12-20 15:54:42.174 INFO  [main] com.airtribe.library.audit - [RESERVATION_READY] R-001: 'Harry Potter and the Philosopher's Stone' (copy C-0023) is on hold for Arjun Das at Central Library until 2026-12-23
2026-12-20 15:54:42.174 INFO  [main] c.a.l.n.EmailNotificationChannel - Email to Arjun Das <arjun.das@example.com>: [Your reserved book is ready] Hi Arjun, 'Harry Potter and the Philosopher's Stone' is ready for you at Central Library. We will keep it until 2026-12-23 (reservation R-001).
2026-12-20 15:54:42.206 INFO  [main] com.airtribe.library.app.Main - Library Management System stopped
```

## Errors and validation

Every refused request is a subclass of the abstract `LibraryException` with a short code. The menu prints `Error [CODE]: message`, logs it as a warning, and carries on.

| Code | Exception | When |
|---|---|---|
| `VALIDATION_ERROR` | `ValidationException` | Input breaks a rule. Holds a list of `FieldError(field, issue)`, one for **each** problem. |
| `NOT_FOUND` | `NotFoundException` | No book, patron, copy, loan, branch, reservation or transfer has that ID. |
| `DUPLICATE` | `DuplicateException` | The ISBN, email, branch name or reservation already exists. |
| `NOT_AVAILABLE` | `NotAvailableException` | No copy can be lent at this branch. The message says where copies are on the shelf, or suggests a reservation. |
| `LIMIT_EXCEEDED` | `LimitExceededException` | Too many books out for the membership, or too many renewals. |
| `INVALID_OPERATION` | `InvalidOperationException` | Not allowed in the current state: returning a copy that is not on loan, borrowing with an overdue book, transferring a borrowed copy, removing a book that is out. |

Validation is collected by `Validator` (`notBlank`, `email`, `optionalPhone`, `range`, `notNull`), which records every problem and throws once. The same rules are shared by the builder, the setters and the update services, so they cannot drift apart. Updates check every new value before changing anything, so an invalid update leaves the object exactly as it was.

Anything else (a bug) is caught by the menu, logged as `ERROR` with its stack trace, and shown as a one-line message; the menu keeps running. Closing the input (Ctrl+Z or Ctrl+D) ends the menu cleanly.

## Testing

`mvn test` runs **125 JUnit 5 tests** in a few seconds. They need no network and no setup: each test builds its own library with `TestLibrary`, whose date is fixed at 2026-12-01 through `LibraryClock`, so due dates, fees and expiry are exact.

| Test class | Tests | What it checks |
|---|---|---|
| `IsbnTest` | 14 | ISBN-13 and ISBN-10 check digits, the X check digit, ISBN-10 to ISBN-13 conversion, wrong lengths and characters |
| `BookTest` | 5 | Builder reports every problem at once; setters validate and leave the value unchanged when invalid; equality by ISBN |
| `BookCopyTest` | 6 | Every allowed and refused copy state change |
| `PatronTest` | 6 | Factory returns the right subclass; limits, renewals and late fees per subclass (student cap, faculty no fee); contact validation |
| `SearchStrategyTest` | 4 | Ranking scores; case, accent and punctuation insensitive; full and partial ISBN; best of all fields |
| `CatalogServiceTest` | 14 | Add, duplicate ISBN (also as ISBN-10), update (partial, invalid, unchanged), remove (refused while out; cancels reservations and notifies), new copies go to waiting patrons, search ranking |
| `PatronServiceTest` | 9 | Sequential IDs and subclasses, unique email ignoring case, all errors at once, partial update and clearing the phone, membership change keeps ID and history, history newest first with totals |
| `LendingServiceTest` | 15 | Loan periods per type, student limit, one copy per book, "available at" and "reserve it" messages, overdue blocks borrowing, late fees by type, return at another branch, renewal limits and refusals, one overdue notice per loan |
| `ReservationServiceTest` | 12 | FIFO queue, hold and notification on return, held copy only for its patron, expiry passes to the next patron, cancel passes the copy on, refusals, borrowing another copy frees the held one |
| `BranchAndInventoryTest` | 5 | Unique branch names, two-step transfer, copies in transit cannot be lent, a received copy serves the queue there, counts by status per branch and in total |
| `CalendarServiceTest` | 3 | Daily checks for every day moved; day range; checks do not move the date |
| `RecommendationTest` | 10 | Never recommends a book already read; exact scores and reasons for every strategy; Jaccard similarity; cold start; hybrid weights; limit and availability; a custom strategy plugged in |
| `EventPublisherTest` | 5 | Listener order, a failing listener is logged as ERROR and the others still run (checked with a Logback `ListAppender`), unsubscribe, the audit log line |
| `NotificationServiceTest` | 3 | Only events with a notice become notifications, channels that cannot reach a patron are skipped, a failing channel does not stop the rest, inbox order and read flags |
| `SampleDataTest` | 3 | The sample library is consistent and ends today; the overdue notice; Arjun's reservation and recommendations |
| `ConsoleMenuTest` | 9 | The real menu driven by typed input: main menu, invalid choices, checkout by name and search words, validation errors listed, return that triggers a hold and a notification, refused requests, moving the date, empty library, end of input |
| `GuidedDemoTest` | 2 | The demo runs every step and shows every rule, and its output is the same on every run |

Running the real jar with a scripted session showed two things worth fixing, and both were fixed: long recommendation reasons were cut off in the last column of a table (the last column is no longer shortened), and a return at another branch named the old branch by its ID (the message now gives its name).

## Where each requirement is demonstrated

| Requirement | Where to look |
|---|---|
| Book class with title, author, ISBN, publication year | `model/Book` (plus genre for recommendations), built with `Book.Builder` |
| Add, remove and update books | `CatalogService.addBook`, `removeBook`, `updateBook`, `addCopies`, `removeCopy`; menu 1 |
| Search by title, author or ISBN | `CatalogService.search` with `search/*` strategies; menu 1 > 4 |
| Patron class | `model/Patron` (abstract) and its three subclasses, created by `factory/PatronFactory` |
| Add patrons and update their information | `PatronService.register`, `update`, `changeMembership`; menu 2 |
| Track borrowing history | `PatronService.history` returns `BorrowingHistory`; every `Loan` is kept after return; menu 2 > 4 |
| Checkout and return | `LendingService.checkout`, `returnBook` (and `renew`); menu 3 |
| Track available and borrowed books | `InventoryService`, `CopyStatus`; menu 4 > 1, 2, 3 |
| **Extension:** multiple branches and transfers | `model/Branch`, `model/Transfer`, `BranchService.transferCopy` / `receiveTransfer`, the working branch in the menu; menu 4 |
| **Extension:** reservations and notifications | `ReservationService`, `NotificationService`, the `RESERVATION_READY` event; menu 5 and menu 2 > 6 |
| **Extension:** recommendations | `recommendation/*`, `RecommendationService`; menu 6 |
| OOP: inheritance, encapsulation, polymorphism, abstraction | [The four OOP concepts](#the-four-oop-concepts) |
| SOLID | [SOLID](#solid) |
| At least two design patterns | Eight: [Design patterns](#design-patterns) |
| Java collections | [Java collections and why each one](#java-collections-and-why-each-one) |
| A logging framework for events and errors | SLF4J + Logback: [Logging](#logging) |
| Interactive UI | The console menu (`cli/*`) and the guided demo (`--demo`) |
| README with class diagram | This file: [Class diagram](#class-diagram) |

## Notes and limits

- Data lives in memory and is lost when the program ends, as the brief allows. Storage is behind `Repository<T>`, so a database version could replace `InMemoryRepository` without changing the services.
- Email and SMS are simulated: they are written to the log, not sent.
- The library date can only move forward in the menu. The real date is used at start-up; the sample history is replayed relative to it.
- A copy returned at a branch stays there (a "floating" collection). If patrons wait for that book only at other branches, the log suggests a transfer, but the transfer is not made automatically.
- The program is single-user and single-threaded, like a librarian's desk terminal. The services are not synchronised for concurrent use.
- Recommendations use the whole borrowing history each time they are requested. That is fast for a library of this size; a large library would keep the counts up to date as loans happen instead.
