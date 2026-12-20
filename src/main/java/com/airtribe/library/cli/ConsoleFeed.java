package com.airtribe.library.cli;

import com.airtribe.library.event.LibraryEvent;
import com.airtribe.library.event.LibraryEventListener;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import com.airtribe.library.notification.NotificationChannel;

import java.io.PrintStream;
import java.util.Objects;

/**
 * Shows what happens as it happens: an {@code [event]} line for every library event (it is an
 * Observer of the {@link com.airtribe.library.event.EventPublisher}) and a {@code [notify]} line
 * for every notification (it is also a {@link NotificationChannel}, the "in-app" one).
 */
public final class ConsoleFeed implements LibraryEventListener, NotificationChannel {

    private final PrintStream out;

    public ConsoleFeed(PrintStream out) {
        this.out = Objects.requireNonNull(out);
    }

    @Override
    public void onEvent(LibraryEvent event) {
        out.println("  [event] " + event.message());
    }

    @Override
    public String name() {
        return "in-app";
    }

    @Override
    public void deliver(Patron patron, Notification notification) {
        out.println("  [notify] To " + patron.getName() + " <" + patron.getEmail() + ">: " + notification.getSubject());
    }
}
