package com.airtribe.library.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IsbnTest {

    @Test
    void acceptsIsbn13WithOrWithoutHyphens() {
        assertEquals("9780441172719", Isbn.normalize("9780441172719").orElseThrow());
        assertEquals("9780441172719", Isbn.normalize("978-0-441-17271-9").orElseThrow());
        assertEquals("9780441172719", Isbn.normalize(" 978 0441 172719 ").orElseThrow());
    }

    @Test
    void convertsIsbn10ToIsbn13() {
        assertEquals("9780441172719", Isbn.normalize("0-441-17271-7").orElseThrow());
    }

    @Test
    void acceptsIsbn10WithXCheckDigit() {
        // 0-8044-2957-X is a well-known ISBN-10 example with check digit X
        assertTrue(Isbn.isValid("0-8044-2957-X"));
        assertTrue(Isbn.isValid("080442957x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"9780441172710", "0441172718", "978044117271", "97804411727190", "978-0-441-1727A-9",
            "X441172717", "", "   ", "abc"})
    void rejectsWrongCheckDigitLengthOrCharacters(String raw) {
        assertFalse(Isbn.isValid(raw), raw);
    }

    @Test
    void rejectsNull() {
        assertTrue(Isbn.normalize(null).isEmpty());
    }

    @Test
    void digitsOfKeepsOnlyDigitsAndX() {
        assertEquals("0553293", Isbn.digitsOf("0-553-293"));
        assertEquals("", Isbn.digitsOf(null));
    }
}
