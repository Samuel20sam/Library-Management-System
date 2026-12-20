package com.airtribe.library.app;

import com.airtribe.library.cli.ConsoleApp;
import com.airtribe.library.cli.ConsoleIO;
import com.airtribe.library.cli.GuidedDemo;
import com.airtribe.library.util.LibraryClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;

/**
 * Starts the Library Management System.
 * <ul>
 *   <li>no options: the interactive menu, with the sample library loaded</li>
 *   <li>{@code --empty}: the menu with an empty library</li>
 *   <li>{@code --demo}: the guided demo, which calls every feature in order and exits</li>
 *   <li>{@code --help}: these options</li>
 * </ul>
 */
public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private Main() {
    }

    public static void main(String[] args) {
        PrintStream out = System.out;
        List<String> options = List.of(args).stream().map(a -> a.toLowerCase(Locale.ROOT)).toList();
        List<String> unknown = options.stream().filter(o -> !List.of("--demo", "--empty", "--help").contains(o)).toList();
        if (options.contains("--help") || !unknown.isEmpty()) {
            if (!unknown.isEmpty()) {
                out.println("Unknown option: " + String.join(" ", unknown));
            }
            printUsage(out);
            return;
        }
        try {
            if (options.contains("--demo")) {
                new GuidedDemo(out).run();
                return;
            }
            startMenu(out, options.contains("--empty"));
        } catch (RuntimeException e) {
            log.error("The application stopped because of an unexpected error", e);
            out.println("Unexpected error: " + e + ". The details are in logs/library.log.");
        }
    }

    private static void startMenu(PrintStream out, boolean empty) {
        LibrarySystem system = new LibrarySystem(LibraryClock.system());
        if (!empty) {
            SampleData.load(system);
        }
        system.calendar().runDailyChecks();
        log.info("Library Management System started with {} books and {} patrons",
                system.catalog().bookCount(), system.patrons().patronCount());

        out.println("Library Management System started");
        if (empty) {
            out.println("The library is empty. Start with 4 (Inventory and branches) > Add a branch.");
        } else {
            out.println("Sample library loaded: " + system.branches().list().size() + " branches, "
                    + system.catalog().bookCount() + " books, " + system.inventory().summary().copies().total()
                    + " copies, " + system.patrons().patronCount() + " patrons and two months of borrowing history.");
        }
        out.println("Type the number of an option and press Enter. Logs go to logs/library.log.");

        ConsoleIO io = new ConsoleIO(System.in, out);
        ConsoleApp.create(system, io).run();
        log.info("Library Management System stopped");
    }

    private static void printUsage(PrintStream out) {
        out.println("Usage: java -jar target/library-management-system.jar [--demo | --empty | --help]");
        out.println("  (no option)  open the interactive menu with a sample library");
        out.println("  --empty      open the menu with an empty library");
        out.println("  --demo       run the guided demo of every feature and exit");
        out.println("  --help       show this help");
    }
}
