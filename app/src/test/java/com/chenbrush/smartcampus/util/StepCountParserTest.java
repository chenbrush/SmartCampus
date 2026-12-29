package com.chenbrush.smartcampus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class StepCountParserTest {

    @Test
    public void parse_acceptsNonNegativeInteger() {
        assertEquals(0, StepCountParser.parse("0"));
        assertEquals(12345, StepCountParser.parse(" 12345 "));
        assertEquals(Integer.MAX_VALUE, StepCountParser.parse("2147483647"));
    }

    @Test
    public void parse_rejectsEmptyOrNullInput() {
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse("   "));
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse(null));
    }

    @Test
    public void parse_rejectsNonDigitsAndOverflow() {
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse("-1"));
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse("12.5"));
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> StepCountParser.parse("2147483648"));
    }
}
