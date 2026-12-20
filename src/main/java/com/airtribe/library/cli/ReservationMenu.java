package com.airtribe.library.cli;

import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.notification.NotificationService;
import com.airtribe.library.service.ReservationService;
import com.airtribe.library.util.Text;

import java.util.List;

/** The reservation system and the notifications it triggers. */
final class ReservationMenu extends BaseSection {

    private final ReservationService reservations;
    private final NotificationService notifications;

    ReservationMenu(ConsoleIO io, Pickers pick, LibrarySession session, ReservationService reservations,
                    NotificationService notifications) {
        super(io, pick, session);
        this.reservations = reservations;
        this.notifications = notifications;
        add("Reserve a book that is checked out", this::reserve);
        add("Cancel a reservation", this::cancel);
        add("View the queue for a book", this::queue);
        add("List active reservations", this::listActive);
        add("List all notifications sent", this::listNotifications);
    }

    @Override
    public String title() {
        return "Reservations and notifications";
    }

    private void reserve() {
        Patron patron = pick.patron("Patron");
        Book book = pick.book("Book to reserve");
        Branch branch = pick.branch("Pickup branch", session.workingBranch());
        Reservation reservation = reservations.reserve(patron.getId(), book.getIsbn(), branch.getId());
        io.println("Reserved " + Text.quote(book.getTitle()) + " for " + patron.getName() + " at " + branch.getName()
                + " (reservation " + reservation.getId() + ", position " + reservations.queuePosition(reservation)
                + " in the queue). " + patron.getName() + " will be notified when a copy is ready.");
    }

    private void cancel() {
        List<Reservation> active = reservations.activeReservations();
        if (active.isEmpty()) {
            throw new InvalidOperationException("There are no active reservations.");
        }
        Reservation chosen = io.choose("Active reservations:", active, this::describe, null);
        reservations.cancel(chosen.getId());
        io.println("Cancelled " + chosen.getId() + ".");
    }

    private void queue() {
        Book book = pick.book("Book");
        List<Reservation> queue = reservations.queueFor(book.getIsbn());
        table(List.of("Reservation", "Patron", "Pickup branch", "Status", "Position", "Reserved on", "Hold until"),
                queue.stream().map(r -> List.of(r.getId(), pick.patronName(r.getPatronId()), pick.branchName(r.getPickupBranchId()),
                        r.getStatus().label(), positionOf(r), r.getReservedOn().toString(),
                        r.getHoldExpiresOn() == null ? "-" : r.getHoldExpiresOn().toString())).toList());
    }

    private void listActive() {
        List<Reservation> active = reservations.activeReservations();
        table(List.of("Reservation", "Title", "Patron", "Pickup branch", "Status", "Position", "Hold until"),
                active.stream().map(r -> List.of(r.getId(), r.getBookTitle(), pick.patronName(r.getPatronId()),
                        pick.branchName(r.getPickupBranchId()), r.getStatus().label(), positionOf(r),
                        r.getHoldExpiresOn() == null ? "-" : r.getHoldExpiresOn().toString())).toList());
        io.println("  Holds are kept for " + Text.plural(reservations.holdDays(), "day", "days")
                + "; move the library date forward to see them expire.");
    }

    private void listNotifications() {
        List<Notification> all = notifications.all();
        if (all.isEmpty()) {
            io.println("  No notifications have been sent yet.");
            return;
        }
        for (Notification notification : all) {
            io.println("  " + notification.getDate() + "  to " + pick.patronName(notification.getPatronId())
                    + ": " + notification.getSubject() + (notification.isRead() ? "" : " (unread)"));
            io.println("        " + notification.getMessage());
        }
        io.println("  Delivered through: " + String.join(", ", notifications.channelNames())
                + " (email and SMS are simulated and written to logs/library.log)");
    }

    private String describe(Reservation r) {
        return r.getId() + "  " + Text.quote(r.getBookTitle()) + " for " + pick.patronName(r.getPatronId()) + " at "
                + pick.branchName(r.getPickupBranchId()) + " (" + r.getStatus().label() + ")";
    }

    private String positionOf(Reservation r) {
        int position = reservations.queuePosition(r);
        return position == 0 ? "-" : String.valueOf(position);
    }
}
