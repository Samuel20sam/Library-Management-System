package com.airtribe.library.event;

/** Observer pattern: the observer side. Implementations react to library events. */
@FunctionalInterface
public interface LibraryEventListener {

    void onEvent(LibraryEvent event);
}
