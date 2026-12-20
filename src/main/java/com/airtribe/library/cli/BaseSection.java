package com.airtribe.library.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Shared plumbing for the menu sections: the console, the pickers and the session. */
abstract class BaseSection implements MenuSection {

    protected final ConsoleIO io;
    protected final Pickers pick;
    protected final LibrarySession session;
    private final List<MenuAction> actions = new ArrayList<>();

    protected BaseSection(ConsoleIO io, Pickers pick, LibrarySession session) {
        this.io = Objects.requireNonNull(io);
        this.pick = Objects.requireNonNull(pick);
        this.session = Objects.requireNonNull(session);
    }

    protected final void add(String label, Runnable command) {
        actions.add(new MenuAction(label, command));
    }

    @Override
    public final List<MenuAction> actions() {
        return List.copyOf(actions);
    }

    protected final void table(List<String> headers, List<List<String>> rows) {
        TablePrinter.print(io::println, headers, rows);
    }
}
