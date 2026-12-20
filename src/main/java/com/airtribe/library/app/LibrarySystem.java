package com.airtribe.library.app;

import com.airtribe.library.event.ActivityLog;
import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.model.Transfer;
import com.airtribe.library.notification.EmailNotificationChannel;
import com.airtribe.library.notification.NotificationService;
import com.airtribe.library.notification.SmsNotificationChannel;
import com.airtribe.library.repository.InMemoryRepository;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.service.BranchService;
import com.airtribe.library.service.CalendarService;
import com.airtribe.library.service.CatalogService;
import com.airtribe.library.service.InventoryService;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.service.PatronService;
import com.airtribe.library.service.RecommendationService;
import com.airtribe.library.service.ReservationService;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.LibraryClock;

import java.util.Objects;

/**
 * The composition root: the one place that creates the repositories and services and wires
 * them together. Every service receives its dependencies through its constructor, so nothing
 * else in the program uses {@code new} on a service or reaches for a global instance.
 *
 * <p>Each {@code LibrarySystem} is a separate library with its own data, which is how the
 * guided demo and the tests run without touching the data the menu is using.
 */
public final class LibrarySystem {

    private final LibraryClock clock;
    private final EventPublisher events;
    private final ActivityLog activityLog;

    private final Repository<Book> books = new InMemoryRepository<>();
    private final Repository<BookCopy> copies = new InMemoryRepository<>();
    private final Repository<Branch> branchStore = new InMemoryRepository<>();
    private final Repository<Patron> patronStore = new InMemoryRepository<>();
    private final Repository<Loan> loans = new InMemoryRepository<>();
    private final Repository<Reservation> reservationStore = new InMemoryRepository<>();
    private final Repository<Transfer> transfers = new InMemoryRepository<>();
    private final Repository<Notification> notificationStore = new InMemoryRepository<>();

    private final NotificationService notifications;
    private final ReservationService reservations;
    private final CatalogService catalog;
    private final PatronService patrons;
    private final LendingService lending;
    private final BranchService branches;
    private final InventoryService inventory;
    private final RecommendationService recommendations;
    private final CalendarService calendar;

    public LibrarySystem(LibraryClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = new EventPublisher(clock);
        this.activityLog = new ActivityLog(200);
        events.subscribe(activityLog);

        notifications = new NotificationService(patronStore, notificationStore, new IdGenerator("N", 4), clock);
        notifications.addChannel(new EmailNotificationChannel());
        notifications.addChannel(new SmsNotificationChannel());
        events.subscribe(notifications);

        reservations = new ReservationService(reservationStore, books, copies, patronStore, branchStore, loans,
                new IdGenerator("R", 3), events, clock, ReservationService.DEFAULT_HOLD_DAYS);
        catalog = new CatalogService(books, copies, branchStore, reservations, new IdGenerator("C", 4), events, clock);
        patrons = new PatronService(patronStore, loans, new IdGenerator("P", 3), events, clock);
        lending = new LendingService(patronStore, books, copies, loans, branchStore, reservations,
                new IdGenerator("L", 4), events, clock);
        branches = new BranchService(branchStore, copies, books, transfers, reservations,
                new IdGenerator("BR", 2), new IdGenerator("T", 3), events, clock);
        inventory = new InventoryService(books, copies, branchStore);
        recommendations = new RecommendationService(books, loans, copies, patronStore);
        calendar = new CalendarService(clock, reservations, lending, events);
    }

    public LibraryClock clock() {
        return clock;
    }

    public EventPublisher events() {
        return events;
    }

    public ActivityLog activityLog() {
        return activityLog;
    }

    public CatalogService catalog() {
        return catalog;
    }

    public PatronService patrons() {
        return patrons;
    }

    public LendingService lending() {
        return lending;
    }

    public BranchService branches() {
        return branches;
    }

    public InventoryService inventory() {
        return inventory;
    }

    public ReservationService reservations() {
        return reservations;
    }

    public NotificationService notifications() {
        return notifications;
    }

    public RecommendationService recommendations() {
        return recommendations;
    }

    public CalendarService calendar() {
        return calendar;
    }
}
