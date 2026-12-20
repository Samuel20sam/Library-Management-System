package com.airtribe.library.notification;

import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Simulated SMS, only for patrons with a phone number. Written to the log. */
public class SmsNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(SmsNotificationChannel.class);

    @Override
    public String name() {
        return "sms";
    }

    @Override
    public boolean supports(Patron patron) {
        return patron.getPhone() != null;
    }

    @Override
    public void deliver(Patron patron, Notification notification) {
        log.info("SMS to {} ({}): {}", patron.getName(), patron.getPhone(), notification.getSubject());
    }
}
