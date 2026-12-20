package com.airtribe.library.cli;

import com.airtribe.library.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Prints rows as an aligned text table. Cells longer than {@link #MAX_CELL} characters are cut
 * with "..." so a long title cannot push the table off the screen. The last column is never
 * cut: nothing follows it, and it usually holds the explanation. Plain ASCII only.
 */
public final class TablePrinter {

    static final int MAX_CELL = 44;

    private TablePrinter() {
    }

    public static List<String> render(List<String> headers, List<List<String>> rows) {
        int columns = headers.size();
        int[] widths = new int[columns];
        for (int c = 0; c < columns; c++) {
            widths[c] = headers.get(c).length();
        }
        List<List<String>> cells = new ArrayList<>();
        for (List<String> row : rows) {
            List<String> cut = new ArrayList<>();
            for (int c = 0; c < columns; c++) {
                String value = c < row.size() && row.get(c) != null ? row.get(c) : "";
                if (c < columns - 1) {
                    value = Text.truncate(value, MAX_CELL);
                }
                widths[c] = Math.max(widths[c], value.length());
                cut.add(value);
            }
            cells.add(cut);
        }
        List<String> lines = new ArrayList<>();
        lines.add(line(headers, widths));
        StringBuilder rule = new StringBuilder();
        for (int c = 0; c < columns; c++) {
            rule.append(c == 0 ? "" : "  ").append("-".repeat(widths[c]));
        }
        lines.add(rule.toString());
        cells.forEach(row -> lines.add(line(row, widths)));
        return lines;
    }

    /** Prints the table indented by two spaces, or "(none)" when there are no rows. */
    public static void print(Consumer<String> out, List<String> headers, List<List<String>> rows) {
        if (rows.isEmpty()) {
            out.accept("  (none)");
            return;
        }
        render(headers, rows).forEach(line -> out.accept("  " + line));
    }

    private static String line(List<String> values, int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int c = 0; c < widths.length; c++) {
            String value = c < values.size() ? values.get(c) : "";
            line.append(c == 0 ? "" : "  ").append(value).append(" ".repeat(widths[c] - value.length()));
        }
        return line.toString().stripTrailing();
    }
}
