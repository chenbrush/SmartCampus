package com.chenbrush.smartcampus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AccountValidatorTest {

    @Test
    public void validateRegistration_acceptsValidInput() {
        AccountValidator.ValidationResult result =
                AccountValidator.validateRegistration(
                        " 20260001 ",
                        " 青禾 ",
                        " CZZYiot2026-2027-251 ",
                        "Campus#2026",
                        "Campus#2026"
                );

        assertTrue(result.isValid());
    }

    @Test
    public void validateRegistration_rejectsInvalidStudentId() {
        assertReason(
                AccountValidator.validateRegistration(
                        "",
                        "青禾",
                        "物联网班",
                        "Campus#2026",
                        "Campus#2026"
                ),
                AccountValidator.Field.STUDENT_ID,
                AccountValidator.Reason.STUDENT_ID_EMPTY
        );
        assertReason(
                AccountValidator.validateRegistration(
                        "2026-ab",
                        "青禾",
                        "物联网班",
                        "Campus#2026",
                        "Campus#2026"
                ),
                AccountValidator.Field.STUDENT_ID,
                AccountValidator.Reason.STUDENT_ID_INVALID
        );
    }

    @Test
    public void validateRegistration_rejectsInvalidProfileFields() {
        assertReason(
                AccountValidator.validateRegistration(
                        "20260001",
                        " ",
                        "物联网班",
                        "Campus#2026",
                        "Campus#2026"
                ),
                AccountValidator.Field.NICK_NAME,
                AccountValidator.Reason.NICK_NAME_EMPTY
        );
        assertReason(
                AccountValidator.validateRegistration(
                        "20260001",
                        "青禾",
                        "",
                        "Campus#2026",
                        "Campus#2026"
                ),
                AccountValidator.Field.CLASS_NAME,
                AccountValidator.Reason.CLASS_NAME_EMPTY
        );
    }

    @Test
    public void validateRegistration_enforcesPasswordRules() {
        assertReason(
                AccountValidator.validateRegistration(
                        "20260001",
                        "青禾",
                        "物联网班",
                        "12345",
                        "12345"
                ),
                AccountValidator.Field.PASSWORD,
                AccountValidator.Reason.PASSWORD_TOO_SHORT
        );
        assertReason(
                AccountValidator.validateRegistration(
                        "20260001",
                        "青禾",
                        "物联网班",
                        "Campus#2026",
                        "Campus#2027"
                ),
                AccountValidator.Field.CONFIRM_PASSWORD,
                AccountValidator.Reason.PASSWORD_MISMATCH
        );
    }

    @Test
    public void validateLogin_requiresValidStudentIdAndNonEmptyPassword() {
        assertTrue(AccountValidator.validateLogin("20260001", "secret").isValid());
        assertFalse(AccountValidator.validateLogin("", "secret").isValid());
        assertFalse(AccountValidator.validateLogin("20260001", "").isValid());
    }

    @Test
    public void validateNickName_acceptsNameAtLengthLimit() {
        String twentyCharacters = "01234567890123456789";

        assertTrue(AccountValidator.validateNickName(" 青禾 ").isValid());
        assertTrue(AccountValidator.validateNickName(twentyCharacters).isValid());
    }

    @Test
    public void validateNickName_rejectsEmptyOrTooLongName() {
        assertReason(
                AccountValidator.validateNickName(null),
                AccountValidator.Field.NICK_NAME,
                AccountValidator.Reason.NICK_NAME_EMPTY
        );
        assertReason(
                AccountValidator.validateNickName("   "),
                AccountValidator.Field.NICK_NAME,
                AccountValidator.Reason.NICK_NAME_EMPTY
        );
        assertReason(
                AccountValidator.validateNickName("012345678901234567890"),
                AccountValidator.Field.NICK_NAME,
                AccountValidator.Reason.NICK_NAME_TOO_LONG
        );
    }

    private static void assertReason(
            AccountValidator.ValidationResult result,
            AccountValidator.Field field,
            AccountValidator.Reason reason
    ) {
        assertFalse(result.isValid());
        assertEquals(field, result.getField());
        assertEquals(reason, result.getReason());
    }
}
