package com.airtribe.library.event;

import com.airtribe.library.util.LibraryClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Observer pattern: the subject. Services publish events here and never know who listens:
 * the activity log, the notification service and the console all subscribe on their own.
 *
 * <p>Listeners are called one after another on the calling thread. If one throws, the error is
 * logged and the others still get the event, so a broken listener cannot break a checkout.
 */
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final List<LibraryEventListener> listeners = new CopyOnWriteArrayList<>();
    private final LibraryClock clock;

    public EventPublisher(LibraryClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void subscribe(LibraryEventListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /** Subscribes ahead of the existing listeners, so this one hears each event first. */
    public void subscribeFirst(LibraryEventListener listener) {
        listeners.add(0, Objects.requireNonNull(listener, "listener"));
    }

    public boolean unsubscribe(LibraryEventListener listener) {
        return listeners.remove(listener);
    }

    public int listenerCount() {
        return listeners.size();
    }

    public LibraryEvent publish(LibraryEventType type, String message) {
        return publish(type, message, null, null, null);
    }

    public LibraryEvent publish(LibraryEventType type, String message, String patronId, String isbn) {
        return publish(type, message, patronId, isbn, null);
    }

    /** Publishes an event that also carries a notice for the patron. */
    public LibraryEvent publish(LibraryEventType type, String message, String patronId, String isbn,
                                String patronNotice) {
        LibraryEvent event = new LibraryEvent(type, clock.now(), message, patronId, isbn, patronNotice);
        for (LibraryEventListener listener : listeners) {
            try {
                listener.onEvent(event);
            } catch (RuntimeException e) {
                log.error("Listener {} failed while handling {}", listener.getClass().getName(), event.type(), e);
            }
        }
        return event;
    }
}
