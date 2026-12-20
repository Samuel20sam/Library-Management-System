package com.airtribe.library.util;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/** Readable sequential IDs such as {@code P-001} or {@code C-0042}. IDs are never reused. */
public final class IdGenerator {

    private final String prefix;
    private final int width;
    private final AtomicInteger counter = new AtomicInteger();

    public IdGenerator(String prefix, int width) {
        this.prefix = Objects.requireNonNull(prefix, "prefix");
        if (width < 1) {
            throw new IllegalArgumentException("width must be at least 1");
        }
        this.width = width;
    }

    public String next() {
        return prefix + "-" + String.format("%0" + width + "d", counter.incrementAndGet());
    }
}
