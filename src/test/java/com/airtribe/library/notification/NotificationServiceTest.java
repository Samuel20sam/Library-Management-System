package com.airtribe.library.notification;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationServiceTest {

    private final TestLibrary t = new TestLibrary();
    private final NotificationService notifications = t.lib.notifications();

    /** A channel that remembers what it delivered. */
    private static final class RecordingChannel implements NotificationChannel {
        private final List<String> delivered = new ArrayList<>();
        private final boolean onlyWithPhone;

        RecordingChannel(boolean onlyWithPhone) {
            this.onlyWithPhone = onlyWithPhone;
        }

        @Override
        public String name() {
            return "recording";
        }

        @Override
        public boolean supports(Patron patron) {
            return !onlyWithPhone || patron.getPhone() != null;
        }

        @Override
        public void deliver(Patron patron, Notification notification) {
            delivered.add(patron.getId() + ": " + notification.getSubject());
        }
    }

    @Test
    void onlyEventsWithAPatronNoticeBecomeNotifications() {
        Patron asha = t.student("Asha Rao");
        t.lib.events().publish(LibraryEventType.BOOK_CHECKED_OUT, "no notice", asha.getId(), null);
        t.lib.events().publish(LibraryEventType.RESERVATION_READY, "ready", asha.getId(), null, "your book is ready.");

        List<Notification> inbox = notifications.inbox(asha.getId());
        assertEquals(1, inbox.size());
        assertEquals("Your reserved book is ready", inbox.get(0).getSubject());
        assertEquals("Hi Asha, your book is ready.", inbox.get(0).getMessage());
    }

    @Test
    void everySupportingChannelDeliversAndAFailingOneDoesNotStopTheRest() {
        Patron withPhone = t.lib.patrons().register(MembershipType.STANDARD, "Meera Iyer", "meera@example.com",
                "+91 98450 33333", Set.of());
        Patron withoutPhone = t.student("Karan Singh");
        RecordingChannel any = new RecordingChannel(false);
        RecordingChannel smsLike = new RecordingChannel(true);
        notifications.addChannel(new NotificationChannel() {
            @Override
            public String name() {
                return "broken";
            }

            @Override
            public void deliver(Patron patron, Notification notification) {
                throw new IllegalStateException("mail server down");
            }
        });
        notifications.addChannel(any);
        notifications.addChannel(smsLike);

        notifications.send(withPhone, "Subject A", "text");
        notifications.send(withoutPhone, "Subject B", "text");

        assertEquals(List.of(withPhone.getId() + ": Subject A", withoutPhone.getId() + ": Subject B"), any.delivered);
        assertEquals(List.of(withPhone.getId() + ": Subject A"), smsLike.delivered);
        assertTrue(notifications.channelNames().containsAll(List.of("email", "sms", "broken", "recording")));
    }

    @Test
    void inboxIsNewestFirstAndCanBeMarkedRead() {
        Patron asha = t.student("Asha Rao");
        notifications.send(asha, "First", "one");
        notifications.send(asha, "Second", "two");
        assertEquals(List.of("Second", "First"), notifications.inbox(asha.getId()).stream().map(Notification::getSubject).toList());
        assertEquals(2, notifications.unreadCount(asha.getId()));
        assertEquals(2, notifications.markAllRead(asha.getId()));
        assertEquals(0, notifications.unreadCount(asha.getId()));
        assertEquals(2, notifications.all().size());
    }
}
