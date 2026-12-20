package com.airtribe.library.cli;

import com.airtribe.library.model.Genre;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reads answers and prints text. The streams are passed in, so tests can type into the menu
 * with a script and read what it printed. Questions that need a number or a choice ask again
 * until the answer is valid; free text is passed on to the services, which validate it.
 */
public final class ConsoleIO {

    private final BufferedReader in;
    private final PrintStream out;

    public ConsoleIO(InputStream in, PrintStream out) {
        this.in = new BufferedReader(new InputStreamReader(Objects.requireNonNull(in)));
        this.out = Objects.requireNonNull(out);
    }

    public PrintStream out() {
        return out;
    }

    public void println() {
        out.println();
    }

    public void println(String text) {
        out.println(text);
    }

    /** Prints the prompt and returns the trimmed answer ("" for just Enter). */
    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String line = in.readLine();
            if (line == null) {
                throw new InputClosedException();
            }
            return line.trim();
        } catch (IOException e) {
            throw new InputClosedException(e);
        }
    }

    public String readRequired(String prompt) {
        while (true) {
            String answer = readLine(prompt);
            if (!answer.isEmpty()) {
                return answer;
            }
            println("  This value is required.");
        }
    }

    /** null for just Enter. */
    public String readOptional(String prompt) {
        String answer = readLine(prompt);
        return answer.isEmpty() ? null : answer;
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            Integer value = parseInt(readLine(prompt), min, max);
            if (value != null) {
                return value;
            }
            println("  Please enter a whole number from " + min + " to " + max + ".");
        }
    }

    /** Just Enter gives {@code defaultValue}. */
    public int readInt(String prompt, int min, int max, int defaultValue) {
        Integer value = readOptionalInt(prompt, min, max);
        return value == null ? defaultValue : value;
    }

    /** null for just Enter. */
    public Integer readOptionalInt(String prompt, int min, int max) {
        while (true) {
            String answer = readLine(prompt);
            if (answer.isEmpty()) {
                return null;
            }
            Integer value = parseInt(answer, min, max);
            if (value != null) {
                return value;
            }
            println("  Please enter a whole number from " + min + " to " + max + ", or press Enter to skip.");
        }
    }

    public boolean confirm(String prompt) {
        while (true) {
            String answer = readLine(prompt + " (y/n): ").toLowerCase(Locale.ROOT);
            if (answer.equals("y") || answer.equals("yes")) {
                return true;
            }
            if (answer.equals("n") || answer.equals("no")) {
                return false;
            }
            println("  Please answer y or n.");
        }
    }

    /**
     * Prints a numbered list and returns the chosen option. The answer can be the number or the
     * label. With a default, just Enter picks it.
     */
    public <T> T choose(String heading, List<T> options, Function<T, String> label, T defaultValue) {
        if (options.isEmpty()) {
            throw new IllegalArgumentException("nothing to choose from");
        }
        println(heading);
        for (int i = 0; i < options.size(); i++) {
            println(String.format("  %2d. %s", i + 1, label.apply(options.get(i))));
        }
        String prompt = "Choose 1-" + options.size()
                + (defaultValue == null ? "" : " (press Enter for " + label.apply(defaultValue) + ")") + ": ";
        return readChoice(prompt, options, label, defaultValue);
    }

    /** Like {@link #choose}, with the options on the same line as the question. For short lists. */
    public <T> T chooseInline(String question, List<T> options, Function<T, String> label, T defaultValue) {
        StringBuilder prompt = new StringBuilder(question).append(" (");
        for (int i = 0; i < options.size(); i++) {
            prompt.append(i == 0 ? "" : ", ").append(i + 1).append(" ").append(label.apply(options.get(i)));
        }
        prompt.append(")");
        if (defaultValue != null) {
            prompt.append(", press Enter for ").append(label.apply(defaultValue));
        }
        prompt.append(": ");
        return readChoice(prompt.toString(), options, label, defaultValue);
    }

    /**
     * Reads genres as numbers or names separated by commas. Just Enter keeps {@code current};
     * "none" clears them.
     */
    public Set<Genre> readGenres(String question, Set<Genre> current) {
        List<Genre> genres = List.of(Genre.values());
        StringBuilder list = new StringBuilder("  Genres:");
        for (int i = 0; i < genres.size(); i++) {
            list.append(i == 0 ? " " : ", ").append(i + 1).append(" ").append(genres.get(i).label());
        }
        println(list.toString());
        String keep = current.isEmpty() ? "press Enter for none"
                : "press Enter to keep " + current.stream().map(Genre::label).collect(Collectors.joining(", "))
                + ", type none to clear";
        while (true) {
            String answer = readLine(question + ", numbers or names separated by commas (" + keep + "): ");
            if (answer.isEmpty()) {
                return current;
            }
            if (answer.equalsIgnoreCase("none")) {
                return EnumSet.noneOf(Genre.class);
            }
            Set<Genre> chosen = EnumSet.noneOf(Genre.class);
            boolean valid = true;
            for (String token : answer.split(",")) {
                Integer number = parseInt(token.trim(), 1, genres.size());
                Genre genre = number != null ? genres.get(number - 1) : Genre.parse(token).orElse(null);
                if (genre == null) {
                    println("  '" + token.trim() + "' is not a genre number or name.");
                    valid = false;
                    break;
                }
                chosen.add(genre);
            }
            if (valid) {
                return chosen;
            }
        }
    }

    private <T> T readChoice(String prompt, List<T> options, Function<T, String> label, T defaultValue) {
        while (true) {
            String answer = readLine(prompt);
            if (answer.isEmpty() && defaultValue != null) {
                return defaultValue;
            }
            Integer number = parseInt(answer, 1, options.size());
            if (number != null) {
                return options.get(number - 1);
            }
            for (T option : options) {
                if (label.apply(option).equalsIgnoreCase(answer)
                        || (option instanceof Enum<?> e && e.name().equalsIgnoreCase(answer.replace(' ', '_')))) {
                    return option;
                }
            }
            println("  Please choose a number from 1 to " + options.size() + ".");
        }
    }

    private static Integer parseInt(String text, int min, int max) {
        try {
            int value = Integer.parseInt(text.trim());
            return value >= min && value <= max ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
