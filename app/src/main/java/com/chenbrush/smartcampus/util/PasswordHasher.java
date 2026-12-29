package com.chenbrush.smartcampus.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * 使用随机盐和 PBKDF2-HMAC-SHA256 派生、校验密码。
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 210_000;
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int HASH_LENGTH_BITS = 256;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    public static final class HashedPassword {
        @NonNull
        private final byte[] hash;
        @NonNull
        private final byte[] salt;

        private HashedPassword(@NonNull byte[] hash, @NonNull byte[] salt) {
            this.hash = hash.clone();
            this.salt = salt.clone();
        }

        @NonNull
        public byte[] getHash() {
            return hash.clone();
        }

        @NonNull
        public byte[] getSalt() {
            return salt.clone();
        }
    }

    @NonNull
    public static HashedPassword hash(@NonNull String password)
            throws GeneralSecurityException {
        byte[] salt = new byte[SALT_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        byte[] hash = derive(password, salt);
        return new HashedPassword(hash, salt);
    }

    public static boolean verify(
            @Nullable String password,
            @Nullable byte[] expectedHash,
            @Nullable byte[] salt
    ) {
        if (password == null
                || expectedHash == null
                || expectedHash.length == 0
                || salt == null
                || salt.length < SALT_LENGTH_BYTES) {
            return false;
        }
        try {
            byte[] actualHash = derive(password, salt);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (GeneralSecurityException | IllegalArgumentException ignored) {
            return false;
        }
    }

    @NonNull
    static byte[] derive(@NonNull String password, @NonNull byte[] salt)
            throws GeneralSecurityException {
        if (salt.length < SALT_LENGTH_BYTES) {
            throw new IllegalArgumentException("Salt is too short");
        }
        char[] passwordChars = password.toCharArray();
        PBEKeySpec keySpec = new PBEKeySpec(
                passwordChars,
                salt,
                ITERATIONS,
                HASH_LENGTH_BITS
        );
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(keySpec).getEncoded();
        } finally {
            keySpec.clearPassword();
            Arrays.fill(passwordChars, '\0');
        }
    }
}
