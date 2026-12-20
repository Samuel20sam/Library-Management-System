package com.airtribe.library.util;

import com.airtribe.library.exception.FieldError;
import com.airtribe.library.exception.ValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Collects every problem with an input before failing, so the user sees all of them at once:
 * <pre>
 *   new Validator().notBlank("title", title, 200).email("email", email).throwIfInvalid();
 * </pre>
 */
public final class Validator {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?\\d{8,15}$");

    private final List<FieldError> errors = new ArrayList<>();

    public Validator notBlank(String field, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            add(field, "must not be empty");
        } else if (value.trim().length() > maxLength) {
            add(field, "must be at most " + maxLength + " characters");
        }
        return this;
    }

    public Validator email(String field, String value) {
        if (value == null || value.isBlank()) {
            add(field, "must not be empty");
        } else if (!EMAIL.matcher(value.trim()).matches()) {
            add(field, "must be a valid email address, for example name@example.com");
        }
        return this;
    }

    /** Empty is fine; otherwise 8 to 15 digits, spaces and hyphens allowed, optional leading +. */
    public Validator optionalPhone(String field, String value) {
        if (value != null && !value.isBlank()
                && !PHONE.matcher(value.replaceAll("[\\s-]", "")).matches()) {
            add(field, "must have 8 to 15 digits, optionally starting with +");
        }
        return this;
    }

    public Validator range(String field, Integer value, int min, int max) {
        if (value == null) {
            add(field, "must not be empty");
        } else if (value < min || value > max) {
            add(field, "must be between " + min + " and " + max);
        }
        return this;
    }

    public Validator notNull(String field, Object value) {
        if (value == null) {
            add(field, "must not be empty");
        }
        return this;
    }

    public Validator check(boolean condition, String field, String issue) {
        if (!condition) {
            add(field, issue);
        }
        return this;
    }

    public Validator add(String field, String issue) {
        errors.add(new FieldError(field, issue));
        return this;
    }

    public boolean isValid() {
        return errors.isEmpty();
    }

    public List<FieldError> errors() {
        return List.copyOf(errors);
    }

    public void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
