package com.airtribe.library.event;

/** Everything that happens in the library and is announced to listeners. */
public enum LibraryEventType {
    BRANCH_ADDED,
    BOOK_ADDED,
    BOOK_UPDATED,
    BOOK_REMOVED,
    COPIES_ADDED,
    COPY_REMOVED,
    PATRON_REGISTERED,
    PATRON_UPDATED,
    BOOK_CHECKED_OUT,
    BOOK_RETURNED,
    LOAN_RENEWED,
    LOAN_OVERDUE,
    RESERVATION_PLACED,
    RESERVATION_READY,
    RESERVATION_FULFILLED,
    RESERVATION_CANCELLED,
    RESERVATION_EXPIRED,
    TRANSFER_STARTED,
    TRANSFER_RECEIVED,
    DATE_ADVANCED
}
