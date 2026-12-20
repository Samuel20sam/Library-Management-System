package com.airtribe.library.cli;

import com.airtribe.library.app.LibrarySystem;

import java.util.List;

/** Builds the interactive menu for a {@link LibrarySystem}: the sections, the pickers and the live feed. */
public final class ConsoleApp {

    private ConsoleApp() {
    }

    public static ConsoleMenu create(LibrarySystem system, ConsoleIO io) {
        ConsoleFeed feed = new ConsoleFeed(io.out());
        system.events().subscribeFirst(feed);
        system.notifications().addChannel(feed);

        LibrarySession session = new LibrarySession(system.branches(), system.clock());
        Pickers pick = new Pickers(io, system.catalog(), system.patrons(), system.branches(), system.lending(), session);
        List<MenuSection> sections = List.of(
                new BookMenu(io, pick, session, system.catalog(), system.inventory(), system.lending()),
                new PatronMenu(io, pick, session, system.patrons(), system.lending(), system.reservations(),
                        system.notifications()),
                new LendingMenu(io, pick, session, system.lending(), system.patrons()),
                new InventoryMenu(io, pick, session, system.inventory(), system.branches(), system.catalog(),
                        system.lending()),
                new ReservationMenu(io, pick, session, system.reservations(), system.notifications()),
                new RecommendationMenu(io, pick, session, system.recommendations()),
                new LibraryMenu(io, pick, session, system.calendar(), system.activityLog()));

        return new ConsoleMenu(io, sections, () -> "Date " + session.today()
                + " | Working branch: " + session.workingBranchLabel()
                + " | Overdue loans: " + system.lending().overdueLoans().size()
                + " | Holds ready: " + system.reservations().readyForPickup().size());
    }
}
