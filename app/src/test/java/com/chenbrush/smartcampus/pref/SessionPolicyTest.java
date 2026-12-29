package com.chenbrush.smartcampus.pref;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SessionPolicyTest {

    private static final long NOW = 1_800_000_000_000L;

    @Test
    public void isValid_acceptsCompleteUnexpiredSession() {
        assertTrue(SessionPolicy.isValid(
                true,
                "20260001",
                "青禾",
                "物联网班",
                NOW + 1L,
                NOW
        ));
    }

    @Test
    public void isValid_rejectsExpiredOrIncompleteSession() {
        assertFalse(SessionPolicy.isValid(
                true,
                "20260001",
                "青禾",
                "物联网班",
                NOW,
                NOW
        ));
        assertFalse(SessionPolicy.isValid(
                false,
                "20260001",
                "青禾",
                "物联网班",
                NOW + 10_000L,
                NOW
        ));
        assertFalse(SessionPolicy.isValid(
                true,
                "20260001",
                "",
                "物联网班",
                NOW + 10_000L,
                NOW
        ));
    }
}
