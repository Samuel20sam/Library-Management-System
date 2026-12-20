package com.airtribe.library.cli;

import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.notification.NotificationService;
import com.airtribe.library.service.BorrowingHistory;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.service.PatronService;
import com.airtribe.library.service.PatronUpdate;
import com.airtribe.library.service.ReservationService;
import com.airtribe.library.util.Text;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Patron management: register, update, membership, borrowing history and notifications. */
final class PatronMenu extends BaseSection {

    private final PatronService patrons;
    private final LendingService lending;
    private final ReservationService reservations;
    private final NotificationService notifications;

    PatronMenu(ConsoleIO io, Pickers pick, LibrarySession session, PatronService patrons, LendingService lending,
               ReservationService reservations, NotificationService notifications) {
        super(io, pick, session);
        this.patrons = patrons;
        this.lending = lending;
        this.reservations = reservations;
        this.notifications = notifications;
        add("Register a patron", this::register);
        add("Update a patron's details", this::update);
        add("Change a patron's membership type", this::changeMembership);
        add("View a patron and their borrowing history", this::view);
        add("List patrons", this::list);
        add("Read a patron's notifications", this::readNotifications);
    }

    @Override
    public String title() {
        return "Patrons";
    }

    private void register() {
        MembershipType type = io.chooseInline("Membership type", List.of(MembershipType.values()),
                MembershipType::label, MembershipType.STANDARD);
        String name = io.readLine("Full name: ");
        String email = io.readLine("Email: ");
        String phone = io.readOptional("Phone (press Enter to skip): ");
        Set<Genre> genres = io.readGenres("Preferred genres", Set.of());
        Patron patron = patrons.register(type, name, email, phone, genres);
        io.println("Registered " + Formats.patron(patron));
        io.println("  Rules for " + type.label() + " members: " + Formats.limits(patron));
    }

    private void update() {
        Patron patron = pick.patron("Patron to update");
        io.println("Press Enter to keep the value in [brackets].");
        String name = io.readOptional("Full name [" + patron.getName() + "]: ");
        String email = io.readOptional("Email [" + patron.getEmail() + "]: ");
        String currentPhone = patron.getPhone() == null ? "none" : patron.getPhone();
        String phone = io.readOptional("Phone [" + currentPhone + "] (type none to remove): ");
        if (phone != null && phone.equalsIgnoreCase("none")) {
            phone = "";
        }
        Set<Genre> genres = io.readGenres("Preferred genres", patron.getPreferredGenres());
        Patron updated = patrons.update(patron.getId(), new PatronUpdate(name, email, phone, genres));
        io.println("Saved: " + Formats.patron(updated) + ", phone " + (updated.getPhone() == null ? "none" : updated.getPhone())
                + ", prefers " + genreList(updated.getPreferredGenres()));
    }

    private void changeMembership() {
        Patron patron = pick.patron("Patron");
        MembershipType type = io.chooseInline("New membership type", List.of(MembershipType.values()),
                MembershipType::label, patron.getMembershipType());
        Patron changed = patrons.changeMembership(patron.getId(), type);
        io.println(changed == patron ? "No change: " + Formats.patron(patron)
                : "Now " + Formats.patron(changed) + ". New rules: " + Formats.limits(changed));
    }

    private void view() {
        Patron patron = pick.patron("Patron");
        BorrowingHistory history = patrons.history(patron.getId());
        LocalDate today = session.today();
        io.println("  " + Formats.patron(patron));
        io.println("  Phone: " + (patron.getPhone() == null ? "none" : patron.getPhone())
                + " | Member since " + patron.getMemberSince()
                + " | Prefers " + genreList(patron.getPreferredGenres()));
        io.println("  Rules: " + Formats.limits(patron));
        io.println("  Books out: " + history.activeLoans().size() + " of " + patron.getMaxActiveLoans()
                + " | Overdue: " + history.overdueLoans().size()
                + " | Borrowed in total: " + history.totalBorrowed()
                + " | Returned late: " + history.returnedLate()
                + " | Late fees: " + Text.money(history.totalLateFees()));
        io.println("  Borrowing history (newest first):");
        table(List.of("Loan", "Title", "Copy", "Borrowed", "Due", "Returned", "Status", "Late fee"),
                history.loans().stream().map(loan -> List.of(loan.getId(), loan.getBookTitle(), loan.getCopyId(),
                        loan.getCheckoutDate().toString(), loan.getDueDate().toString(),
                        loan.getReturnDate() == null ? "-" : loan.getReturnDate().toString(),
                        loan.statusOn(today).label(), Text.money(loan.getLateFee()))).toList());
        List<Reservation> active = reservations.reservationsOf(patron.getId()).stream().filter(Reservation::isActive).toList();
        io.println("  Active reservations:");
        table(List.of("Reservation", "Title", "Pickup branch", "Status"), active.stream().map(r -> List.of(
                r.getId(), r.getBookTitle(), pick.branchName(r.getPickupBranchId()), r.getStatus().label())).toList());
        io.println("  Unread notifications: " + notifications.unreadCount(patron.getId()));
    }

    private void list() {
        LocalDate today = session.today();
        List<Patron> all = patrons.list();
        table(List.of("ID", "Name", "Type", "Email", "Books out", "Overdue", "Unread notices"),
                all.stream().map(p -> {
                    List<Loan> active = lending.activeLoansOf(p.getId());
                    long overdue = active.stream().filter(l -> l.isOverdue(today)).count();
                    return List.of(p.getId(), p.getName(), p.getMembershipType().label(), p.getEmail(),
                            active.size() + " / " + p.getMaxActiveLoans(), String.valueOf(overdue),
                            String.valueOf(notifications.unreadCount(p.getId())));
                }).toList());
        io.println("  " + Text.plural(all.size(), "patron", "patrons"));
    }

    private void readNotifications() {
        Patron patron = pick.patron("Patron");
        List<Notification> inbox = notifications.inbox(patron.getId());
        if (inbox.isEmpty()) {
            io.println("  " + patron.getName() + " has no notifications.");
            return;
        }
        for (Notification notification : inbox) {
            io.println("  " + (notification.isRead() ? "      " : "[new] ") + notification.getDate() + "  "
                    + notification.getSubject());
            io.println("        " + notification.getMessage());
        }
        int marked = notifications.markAllRead(patron.getId());
        io.println("  " + Text.plural(marked, "notification", "notifications") + " marked as read.");
    }

    private static String genreList(Set<Genre> genres) {
        return genres.isEmpty() ? "no genres" : genres.stream().map(Genre::label).collect(Collectors.joining(", "));
    }
}
