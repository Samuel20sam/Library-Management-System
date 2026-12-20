package com.airtribe.library.notification;

import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;

/**
 * Strategy for delivering a notification: email, SMS, the console... The notification service
 * sends each notification through every channel that {@link #supports} the patron.
 */
public interface NotificationChannel {

    String name();

    /** False when this channel cannot reach the patron, for example SMS without a phone number. */
    default boolean supports(Patron patron) {
        return true;
    }

    void deliver(Patron patron, Notification notification);
}
