package com.airtribe.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A listener that writes every event to the log file (the audit trail) and keeps the most
 * recent ones in memory for the "recent activity" screen, plus a count per event type.
 */
public class ActivityLog implements LibraryEventListener {

    private static final Logger log = LoggerFactory.getLogger("com.airtribe.library.audit");

    private final int capacity;
    private final Deque<LibraryEvent> recent = new ArrayDeque<>();
    private final Map<LibraryEventType, Integer> counts = new EnumMap<>(LibraryEventType.class);

    public ActivityLog(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1");
        }
        this.capacity = capacity;
    }

    @Override
    public void onEvent(LibraryEvent event) {
        log.info("[{}] {}", event.type(), event.message());
        counts.merge(event.type(), 1, Integer::sum);
        recent.addFirst(event);
        while (recent.size() > capacity) {
            recent.removeLast();
        }
    }

    /** The newest {@code limit} events, newest first. */
    public List<LibraryEvent> recent(int limit) {
        List<LibraryEvent> result = new ArrayList<>();
        for (LibraryEvent event : recent) {
            if (result.size() >= limit) {
                break;
            }
            result.add(event);
        }
        return result;
    }

    public Map<LibraryEventType, Integer> counts() {
        return counts.isEmpty() ? Map.of() : new EnumMap<>(counts);
    }

    public int total() {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }
}
