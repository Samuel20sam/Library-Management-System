package com.airtribe.library.notification;

import com.airtribe.library.event.LibraryEvent;
import com.airtribe.library.event.LibraryEventListener;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.LibraryClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Observer pattern in action: this service listens to library events and, when an event carries
 * a notice for a patron (a reserved book is ready, a hold expired, a book is overdue...), it
 * stores the notification in the patron's inbox and sends it through every channel.
 *
 * <p>No other service calls this class. The reservation service only publishes
 * {@code RESERVATION_READY}; it does not know that notifications exist.
 */
public class NotificationService implements LibraryEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final Map<LibraryEventType, String> SUBJECTS = new EnumMap<>(LibraryEventType.class);

    static {
        SUBJECTS.put(LibraryEventType.RESERVATION_READY, "Your reserved book is ready");
        SUBJECTS.put(LibraryEventType.RESERVATION_EXPIRED, "Your hold has expired");
        SUBJECTS.put(LibraryEventType.RESERVATION_CANCELLED, "Reservation cancelled");
        SUBJECTS.put(LibraryEventType.LOAN_OVERDUE, "Overdue book");
    }

    private final Repository<Patron> patrons;
    private final Repository<Notification> notifications;
    private final IdGenerator ids;
    private final LibraryClock clock;
    private final List<NotificationChannel> channels = new CopyOnWriteArrayList<>();

    public NotificationService(Repository<Patron> patrons, Repository<Notification> notifications,
                               IdGenerator ids, LibraryClock clock) {
        this.patrons = Objects.requireNonNull(patrons);
        this.notifications = Objects.requireNonNull(notifications);
        this.ids = Objects.requireNonNull(ids);
        this.clock = Objects.requireNonNull(clock);
    }

    public void addChannel(NotificationChannel channel) {
        channels.add(Objects.requireNonNull(channel, "channel"));
    }

    public boolean removeChannel(NotificationChannel channel) {
        return channels.remove(channel);
    }

    public List<String> channelNames() {
        return channels.stream().map(NotificationChannel::name).toList();
    }

    @Override
    public void onEvent(LibraryEvent event) {
        if (!event.hasPatronNotice()) {
            return;
        }
        patrons.findById(event.patronId()).ifPresentOrElse(
                patron -> send(patron, SUBJECTS.getOrDefault(event.type(), "Library notice"), event.patronNotice()),
                () -> log.warn("Event {} names unknown patron {}; no notification sent", event.type(), event.patronId()));
    }

    /** Stores the notification in the patron's inbox and delivers it through every channel. */
    public Notification send(Patron patron, String subject, String text) {
        Notification notification = new Notification(ids.next(), patron.getId(), subject,
                "Hi " + firstName(patron) + ", " + text, clock.today());
        notifications.save(notification);
        for (NotificationChannel channel : channels) {
            if (!channel.supports(patron)) {
                continue;
            }
            try {
                channel.deliver(patron, notification);
            } catch (RuntimeException e) {
                log.error("Channel {} could not deliver {} to {}", channel.name(), notification.getId(), patron.getId(), e);
            }
        }
        return notification;
    }

    /** The patron's notifications, newest first. */
    public List<Notification> inbox(String patronId) {
        Patron patron = patrons.getRequired(patronId, "Patron");
        List<Notification> inbox = new ArrayList<>(notifications.findAll(n -> n.getPatronId().equals(patron.getId())));
        Collections.reverse(inbox);
        return inbox;
    }

    public long unreadCount(String patronId) {
        return inbox(patronId).stream().filter(n -> !n.isRead()).count();
    }

    /** Marks the inbox as read and says how many were unread. */
    public int markAllRead(String patronId) {
        int changed = 0;
        for (Notification notification : inbox(patronId)) {
            if (!notification.isRead()) {
                notification.markRead();
                changed++;
            }
        }
        return changed;
    }

    /** Every notification sent, newest first. */
    public List<Notification> all() {
        List<Notification> all = new ArrayList<>(notifications.findAll());
        Collections.reverse(all);
        return all;
    }

    private static String firstName(Patron patron) {
        String name = patron.getName();
        int space = name.indexOf(' ');
        return space > 0 ? name.substring(0, space) : name;
    }
}
