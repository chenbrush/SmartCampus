package com.chenbrush.smartcampus.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class PasswordHasherTest {

    @Test
    public void hash_usesUniqueSaltAndVerifiesOriginalPassword() throws Exception {
        PasswordHasher.HashedPassword first = PasswordHasher.hash("Campus#2026");
        PasswordHasher.HashedPassword second = PasswordHasher.hash("Campus#2026");

        assertFalse(Arrays.equals(first.getSalt(), second.getSalt()));
        assertFalse(Arrays.equals(first.getHash(), second.getHash()));
        assertTrue(PasswordHasher.verify(
                "Campus#2026",
                first.getHash(),
                first.getSalt()
        ));
        assertTrue(PasswordHasher.verify(
                "Campus#2026",
                second.getHash(),
                second.getSalt()
        ));
    }

    @Test
    public void verify_rejectsWrongOrMalformedCredentials() throws Exception {
        PasswordHasher.HashedPassword hashed = PasswordHasher.hash("Campus#2026");

        assertFalse(PasswordHasher.verify(
                "campus#2026",
                hashed.getHash(),
                hashed.getSalt()
        ));
        assertFalse(PasswordHasher.verify(
                "Campus#2026",
                new byte[0],
                hashed.getSalt()
        ));
        assertFalse(PasswordHasher.verify(
                "Campus#2026",
                hashed.getHash(),
                new byte[4]
        ));
        assertFalse(PasswordHasher.verify(null, hashed.getHash(), hashed.getSalt()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void derive_rejectsShortSalt() throws Exception {
        PasswordHasher.derive("Campus#2026", new byte[4]);
    }
}
