package com.airtribe.library.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Small helpers for the messages the services write. */
public final class Text {

    private Text() {
    }

    /** {@code plural(1, "copy", "copies")} is "1 copy", {@code plural(3, ...)} is "3 copies". */
    public static String plural(long count, String singular, String plural) {
        return count + " " + (count == 1 ? singular : plural);
    }

    public static String quote(String title) {
        return "'" + title + "'";
    }

    public static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Cuts long text and ends it with "..." (plain ASCII, safe on every console). */
    public static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max || max < 4) {
            return text;
        }
        return text.substring(0, max - 3) + "...";
    }
}
