package com.airtribe.library.cli;

import com.airtribe.library.exception.FieldError;
import com.airtribe.library.exception.LibraryException;
import com.airtribe.library.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The interactive menu: a main menu of sections, each with a numbered list of actions.
 * Every action runs inside one try/catch, so a refused request prints a clear error and the
 * menu carries on. Business-rule refusals are logged as WARN; anything unexpected is logged as
 * ERROR with its stack trace, and the user is pointed to the log file.
 */
public final class ConsoleMenu {

    private static final Logger log = LoggerFactory.getLogger(ConsoleMenu.class);
    private static final String RULE = "====================";

    private final ConsoleIO io;
    private final List<MenuSection> sections;
    private final Supplier<String> statusLine;

    public ConsoleMenu(ConsoleIO io, List<MenuSection> sections, Supplier<String> statusLine) {
        this.io = Objects.requireNonNull(io);
        this.sections = List.copyOf(sections);
        this.statusLine = Objects.requireNonNull(statusLine);
    }

    public void run() {
        try {
            while (true) {
                printMainMenu();
                int choice = io.readInt("Choose an option: ", 0, sections.size());
                if (choice == 0) {
                    break;
                }
                runSection(sections.get(choice - 1));
            }
            io.println("Goodbye.");
        } catch (InputClosedException e) {
            io.println();
            io.println("Input closed. Goodbye.");
        }
    }

    private void printMainMenu() {
        io.println();
        io.println(RULE + " Library Management System " + RULE);
        io.println(" " + status());
        for (int i = 0; i < sections.size(); i++) {
            io.println(String.format("  %2d. %s", i + 1, sections.get(i).title()));
        }
        io.println("   0. Exit");
    }

    private void runSection(MenuSection section) {
        while (true) {
            io.println();
            io.println(RULE + " " + section.title() + " " + RULE);
            List<MenuAction> actions = section.actions();
            for (int i = 0; i < actions.size(); i++) {
                io.println(String.format("  %2d. %s", i + 1, actions.get(i).label()));
            }
            io.println("   0. Back to the main menu");
            int choice = io.readInt("Choose an option: ", 0, actions.size());
            if (choice == 0) {
                return;
            }
            execute(actions.get(choice - 1));
        }
    }

    void execute(MenuAction action) {
        io.println("--- " + action.label() + " ---");
        try {
            action.command().run();
        } catch (InputClosedException e) {
            throw e;
        } catch (ValidationException e) {
            log.warn("'{}' refused: {}", action.label(), e.getMessage());
            io.println("Error [" + e.getCode() + "]: please fix these and try again:");
            for (FieldError error : e.getErrors()) {
                io.println("  - " + error.field() + ": " + error.issue());
            }
        } catch (LibraryException e) {
            log.warn("'{}' refused [{}]: {}", action.label(), e.getCode(), e.getMessage());
            io.println("Error [" + e.getCode() + "]: " + e.getMessage());
        } catch (RuntimeException e) {
            log.error("Unexpected error in '{}'", action.label(), e);
            io.println("Unexpected error: " + e + ". The details are in logs/library.log.");
        }
    }

    private String status() {
        try {
            return statusLine.get();
        } catch (RuntimeException e) {
            log.error("Could not build the status line", e);
            return "";
        }
    }
}
