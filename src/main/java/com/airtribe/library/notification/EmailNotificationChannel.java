package com.airtribe.library.notification;

import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Simulated email: nothing is sent; the email is written to the log so it can be checked. */
public class EmailNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationChannel.class);

    @Override
    public String name() {
        return "email";
    }

    @Override
    public void deliver(Patron patron, Notification notification) {
        log.info("Email to {} <{}>: [{}] {}", patron.getName(), patron.getEmail(),
                notification.getSubject(), notification.getMessage());
    }
}
