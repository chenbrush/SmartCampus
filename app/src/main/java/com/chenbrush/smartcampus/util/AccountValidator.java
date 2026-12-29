package com.chenbrush.smartcampus.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * 登录与注册输入校验，不依赖 Android 组件，便于单元测试。
 */
public final class AccountValidator {

    public static final int MIN_STUDENT_ID_LENGTH = 6;
    public static final int MAX_STUDENT_ID_LENGTH = 20;
    public static final int MAX_NICK_NAME_LENGTH = 20;
    public static final int MAX_CLASS_NAME_LENGTH = 40;
    public static final int MIN_PASSWORD_LENGTH = 6;
    public static final int MAX_PASSWORD_LENGTH = 64;

    private static final Pattern STUDENT_ID_PATTERN =
            Pattern.compile("^\\d{" + MIN_STUDENT_ID_LENGTH + ","
                    + MAX_STUDENT_ID_LENGTH + "}$");

    private AccountValidator() {
    }

    public enum Field {
        STUDENT_ID,
        NICK_NAME,
        CLASS_NAME,
        PASSWORD,
        CONFIRM_PASSWORD
    }

    public enum Reason {
        STUDENT_ID_EMPTY,
        STUDENT_ID_INVALID,
        NICK_NAME_EMPTY,
        NICK_NAME_TOO_LONG,
        CLASS_NAME_EMPTY,
        CLASS_NAME_TOO_LONG,
        PASSWORD_EMPTY,
        PASSWORD_TOO_SHORT,
        PASSWORD_TOO_LONG,
        CONFIRM_PASSWORD_EMPTY,
        PASSWORD_MISMATCH
    }

    public static final class ValidationResult {
        @Nullable
        private final Field field;
        @Nullable
        private final Reason reason;

        private ValidationResult(@Nullable Field field, @Nullable Reason reason) {
            this.field = field;
            this.reason = reason;
        }

        public static ValidationResult valid() {
            return new ValidationResult(null, null);
        }

        public static ValidationResult invalid(@NonNull Field field, @NonNull Reason reason) {
            return new ValidationResult(field, reason);
        }

        public boolean isValid() {
            return field == null;
        }

        @Nullable
        public Field getField() {
            return field;
        }

        @Nullable
        public Reason getReason() {
            return reason;
        }
    }

    @NonNull
    public static String normalizeIdentifier(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @NonNull
    public static String normalizeProfileText(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @NonNull
    public static ValidationResult validateLogin(
            @Nullable String studentId,
            @Nullable String password
    ) {
        String normalizedStudentId = normalizeIdentifier(studentId);
        ValidationResult studentIdResult = validateStudentId(normalizedStudentId);
        if (!studentIdResult.isValid()) {
            return studentIdResult;
        }
        if (password == null || password.isEmpty()) {
            return ValidationResult.invalid(Field.PASSWORD, Reason.PASSWORD_EMPTY);
        }
        return ValidationResult.valid();
    }

    @NonNull
    public static ValidationResult validateRegistration(
            @Nullable String studentId,
            @Nullable String nickName,
            @Nullable String className,
            @Nullable String password,
            @Nullable String confirmPassword
    ) {
        ValidationResult studentIdResult = validateStudentId(normalizeIdentifier(studentId));
        if (!studentIdResult.isValid()) {
            return studentIdResult;
        }

        ValidationResult nickNameResult = validateNickName(nickName);
        if (!nickNameResult.isValid()) {
            return nickNameResult;
        }

        String normalizedClassName = normalizeProfileText(className);
        if (normalizedClassName.isEmpty()) {
            return ValidationResult.invalid(Field.CLASS_NAME, Reason.CLASS_NAME_EMPTY);
        }
        if (normalizedClassName.length() > MAX_CLASS_NAME_LENGTH) {
            return ValidationResult.invalid(Field.CLASS_NAME, Reason.CLASS_NAME_TOO_LONG);
        }

        if (password == null || password.isEmpty()) {
            return ValidationResult.invalid(Field.PASSWORD, Reason.PASSWORD_EMPTY);
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            return ValidationResult.invalid(Field.PASSWORD, Reason.PASSWORD_TOO_SHORT);
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            return ValidationResult.invalid(Field.PASSWORD, Reason.PASSWORD_TOO_LONG);
        }
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            return ValidationResult.invalid(
                    Field.CONFIRM_PASSWORD,
                    Reason.CONFIRM_PASSWORD_EMPTY
            );
        }
        if (!password.equals(confirmPassword)) {
            return ValidationResult.invalid(
                    Field.CONFIRM_PASSWORD,
                    Reason.PASSWORD_MISMATCH
            );
        }
        return ValidationResult.valid();
    }

    @NonNull
    private static ValidationResult validateStudentId(@NonNull String studentId) {
        if (studentId.isEmpty()) {
            return ValidationResult.invalid(Field.STUDENT_ID, Reason.STUDENT_ID_EMPTY);
        }
        if (!STUDENT_ID_PATTERN.matcher(studentId).matches()) {
            return ValidationResult.invalid(Field.STUDENT_ID, Reason.STUDENT_ID_INVALID);
        }
        return ValidationResult.valid();
    }

    @NonNull
    public static ValidationResult validateNickName(@Nullable String nickName) {
        String normalizedNickName = normalizeProfileText(nickName);
        if (normalizedNickName.isEmpty()) {
            return ValidationResult.invalid(
                    Field.NICK_NAME,
                    Reason.NICK_NAME_EMPTY
            );
        }

        if (normalizedNickName.length() > MAX_NICK_NAME_LENGTH) {
            return ValidationResult.invalid(
                    Field.NICK_NAME,
                    Reason.NICK_NAME_TOO_LONG
            );
        }

        return ValidationResult.valid();
    }
}
