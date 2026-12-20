package com.airtribe.library.event;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.airtribe.library.util.LibraryClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventPublisherTest {

    private final EventPublisher publisher = new EventPublisher(LibraryClock.fixed(LocalDate.of(2026, 12, 1)));
    private final Logger publisherLog = (Logger) LoggerFactory.getLogger(EventPublisher.class);
    private final Logger auditLog = (Logger) LoggerFactory.getLogger("com.airtribe.library.audit");
    private final ListAppender<ILoggingEvent> logged = new ListAppender<>();

    @BeforeEach
    void captureLogs() {
        logged.start();
        publisherLog.addAppender(logged);
        auditLog.addAppender(logged);
    }

    @AfterEach
    void stopCapturing() {
        publisherLog.detachAppender(logged);
        auditLog.detachAppender(logged);
    }

    @Test
    void everyListenerHearsEveryEventInOrder() {
        List<String> heard = new ArrayList<>();
        publisher.subscribe(e -> heard.add("first " + e.type()));
        publisher.subscribe(e -> heard.add("second " + e.type()));
        publisher.subscribeFirst(e -> heard.add("zero " + e.type()));
        publisher.publish(LibraryEventType.BOOK_ADDED, "added");
        assertEquals(List.of("zero BOOK_ADDED", "first BOOK_ADDED", "second BOOK_ADDED"), heard);
    }

    @Test
    void aFailingListenerIsLoggedAndDoesNotStopTheOthers() {
        List<LibraryEvent> heard = new ArrayList<>();
        publisher.subscribe(e -> {
            throw new IllegalStateException("broken listener");
        });
        publisher.subscribe(heard::add);

        publisher.publish(LibraryEventType.BOOK_RETURNED, "returned");

        assertEquals(1, heard.size());
        ILoggingEvent error = logged.list.stream().filter(e -> e.getLevel() == Level.ERROR).findFirst().orElseThrow();
        assertTrue(error.getFormattedMessage().contains("failed while handling BOOK_RETURNED"));
        assertEquals("broken listener", error.getThrowableProxy().getMessage());
    }

    @Test
    void unsubscribedListenersHearNothing() {
        List<LibraryEvent> heard = new ArrayList<>();
        LibraryEventListener listener = heard::add;
        publisher.subscribe(listener);
        assertTrue(publisher.unsubscribe(listener));
        publisher.publish(LibraryEventType.BOOK_ADDED, "added");
        assertTrue(heard.isEmpty());
        assertEquals(0, publisher.listenerCount());
    }

    @Test
    void eventsCarryTheLibraryDateAndThePatronNotice() {
        List<LibraryEvent> heard = new ArrayList<>();
        publisher.subscribe(heard::add);
        publisher.publish(LibraryEventType.RESERVATION_READY, "ready", "P-001", "9780441172719", "come and get it");
        LibraryEvent event = heard.get(0);
        assertEquals(LocalDate.of(2026, 12, 1), event.timestamp().toLocalDate());
        assertTrue(event.hasPatronNotice());
        assertEquals("come and get it", event.patronNotice());
    }

    @Test
    void activityLogWritesTheAuditTrailAndKeepsRecentEvents() {
        ActivityLog activity = new ActivityLog(2);
        publisher.subscribe(activity);
        publisher.publish(LibraryEventType.BOOK_ADDED, "one");
        publisher.publish(LibraryEventType.BOOK_ADDED, "two");
        publisher.publish(LibraryEventType.PATRON_REGISTERED, "three");

        assertEquals(List.of("three", "two"), activity.recent(10).stream().map(LibraryEvent::message).toList());
        assertEquals(2, activity.counts().get(LibraryEventType.BOOK_ADDED));
        assertEquals(3, activity.total());
        assertTrue(logged.list.stream().anyMatch(e -> e.getLevel() == Level.INFO
                && e.getFormattedMessage().equals("[PATRON_REGISTERED] three")));
    }
}
