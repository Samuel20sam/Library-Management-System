package com.airtribe.library.cli;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuidedDemoTest {

    private static String runDemo() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new GuidedDemo(new PrintStream(output, true, StandardCharsets.UTF_8)).run();
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void walksThroughEveryStepAndEveryRule() {
        String output = runDemo();
        for (int step = 1; step <= 11; step++) {
            assertTrue(output.contains("==================== Step " + step + ":"), "step " + step);
        }
        List<String> expected = List.of(
                "ERROR [VALIDATION_ERROR] Validation failed: isbn must be a valid ISBN-10 or ISBN-13",
                "ERROR [DUPLICATE] ISBN 9780441172719 is already in the catalogue",
                "ERROR [LIMIT_EXCEEDED] Asha Rao already has 3 of the 3 books allowed for Student members",
                "Available at: Riverside Branch (1)",
                "[notify] To Meera Iyer <meera.iyer@example.com>: Your reserved book is ready",
                "[notify] To Karan Singh <karan.singh@example.com>: Your hold has expired",
                "2 days late, late fee 4.00",
                "the copy now belongs to Riverside Branch",
                "ERROR [INVALID_OPERATION] 'Foundation' cannot be renewed because other patrons are waiting for it",
                "-> 1. 'Foundation' (score 0.70)",
                "Activity log total: 42 -> 43");
        for (String line : expected) {
            assertTrue(output.contains(line), line);
        }
        assertFalse(output.contains("Unexpected"));
    }

    @Test
    void isTheSameOnEveryRun() {
        assertEquals(runDemo(), runDemo());
    }
}
