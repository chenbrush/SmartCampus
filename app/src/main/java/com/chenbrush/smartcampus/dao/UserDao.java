package com.chenbrush.smartcampus.dao;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import com.chenbrush.smartcampus.db.SmartCampusDatabaseHelper;
import com.chenbrush.smartcampus.model.User;
import com.chenbrush.smartcampus.util.AccountValidator;
import com.chenbrush.smartcampus.util.PasswordHasher;

import java.security.GeneralSecurityException;

/**
 * 用户表的唯一数据访问入口。所有方法均应在工作线程调用。
 */
public final class UserDao {

    public enum RegistrationResult {
        SUCCESS,
        DUPLICATE_STUDENT_ID
    }

    public enum NicknameUpdateResult {
        SUCCESS,
        USER_NOT_FOUND
    }

    private static final byte[] DUMMY_SALT = new byte[]{
            (byte) 0x53, (byte) 0x6D, (byte) 0x61, (byte) 0x72,
            (byte) 0x74, (byte) 0x43, (byte) 0x61, (byte) 0x6D,
            (byte) 0x70, (byte) 0x75, (byte) 0x73, (byte) 0x2D,
            (byte) 0x44, (byte) 0x75, (byte) 0x6D, (byte) 0x6D
    };
    private static final byte[] DUMMY_HASH = new byte[32];

    private final SmartCampusDatabaseHelper databaseHelper;

    public UserDao(@NonNull Context context) {
        databaseHelper = SmartCampusDatabaseHelper.getInstance(context);
    }

    @WorkerThread
    public boolean studentIdExists(@NonNull String studentId) {
        String normalizedStudentId = AccountValidator.normalizeIdentifier(studentId);
        try (Cursor cursor = databaseHelper.getReadableDatabase().query(
                SmartCampusDatabaseHelper.TABLE_USERS,
                new String[]{SmartCampusDatabaseHelper.COLUMN_ID},
                SmartCampusDatabaseHelper.COLUMN_STUDENT_ID + " = ?",
                new String[]{normalizedStudentId},
                null,
                null,
                null,
                "1"
        )) {
            return cursor.moveToFirst();
        }
    }

    @WorkerThread
    @NonNull
    public RegistrationResult register(
            @NonNull String studentId,
            @NonNull String nickName,
            @NonNull String className,
            @NonNull String password
    ) {
        String normalizedStudentId = AccountValidator.normalizeIdentifier(studentId);
        String normalizedNickName = AccountValidator.normalizeProfileText(nickName);
        String normalizedClassName = AccountValidator.normalizeProfileText(className);
        AccountValidator.ValidationResult validation =
                AccountValidator.validateRegistration(
                        normalizedStudentId,
                        normalizedNickName,
                        normalizedClassName,
                        password,
                        password
                );
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Registration data is invalid");
        }

        if (studentIdExists(normalizedStudentId)) {
            return RegistrationResult.DUPLICATE_STUDENT_ID;
        }

        PasswordHasher.HashedPassword hashedPassword;
        try {
            hashedPassword = PasswordHasher.hash(password);
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Unable to derive password hash", error);
        }

        ContentValues values = new ContentValues();
        values.put(SmartCampusDatabaseHelper.COLUMN_STUDENT_ID, normalizedStudentId);
        values.put(SmartCampusDatabaseHelper.COLUMN_NICK_NAME, normalizedNickName);
        values.put(SmartCampusDatabaseHelper.COLUMN_CLASS_NAME, normalizedClassName);
        values.put(SmartCampusDatabaseHelper.COLUMN_PASSWORD_HASH, hashedPassword.getHash());
        values.put(SmartCampusDatabaseHelper.COLUMN_SALT, hashedPassword.getSalt());
        values.put(SmartCampusDatabaseHelper.COLUMN_CREATE_TIME, System.currentTimeMillis());

        try {
            databaseHelper.getWritableDatabase().insertOrThrow(
                    SmartCampusDatabaseHelper.TABLE_USERS,
                    null,
                    values
            );
            return RegistrationResult.SUCCESS;
        } catch (SQLiteConstraintException error) {
            if (studentIdExists(normalizedStudentId)) {
                return RegistrationResult.DUPLICATE_STUDENT_ID;
            }
            throw error;
        } catch (SQLException error) {
            throw new IllegalStateException("Unable to save user", error);
        }
    }

    @WorkerThread
    @NonNull
    public NicknameUpdateResult updateNickname(
            @NonNull String studentId,
            @NonNull String newNickName
    ) {
        String normalizedStudentId = AccountValidator.normalizeIdentifier(studentId);
        String normalizedNickName = AccountValidator.normalizeProfileText(newNickName);
        if (!AccountValidator.validateNickName(normalizedNickName).isValid()) {
            throw new IllegalArgumentException("Nickname is invalid");
        }

        ContentValues values = new ContentValues();
        values.put(SmartCampusDatabaseHelper.COLUMN_NICK_NAME, normalizedNickName);
        try {
            int updatedRows = databaseHelper.getWritableDatabase().update(
                    SmartCampusDatabaseHelper.TABLE_USERS,
                    values,
                    SmartCampusDatabaseHelper.COLUMN_STUDENT_ID + " = ?",
                    new String[]{normalizedStudentId}
            );
            return updatedRows == 1
                    ? NicknameUpdateResult.SUCCESS
                    : NicknameUpdateResult.USER_NOT_FOUND;
        } catch (SQLException error) {
            throw new IllegalStateException("Unable to update nickname", error);
        }
    }

    @WorkerThread
    @Nullable
    public User login(@NonNull String studentId, @NonNull String password) {
        String normalizedStudentId = AccountValidator.normalizeIdentifier(studentId);
        if (normalizedStudentId.isEmpty() || password.isEmpty()) {
            return null;
        }

        User user = findByStudentId(normalizedStudentId);
        if (user == null) {
            // 不存在的学号也执行一次派生，降低通过响应耗时枚举账号的风险。
            PasswordHasher.verify(password, DUMMY_HASH, DUMMY_SALT);
            return null;
        }
        return PasswordHasher.verify(
                password,
                user.getPasswordHash(),
                user.getSalt()
        ) ? user : null;
    }

    @WorkerThread
    @Nullable
    public User findByStudentId(@NonNull String studentId) {
        String normalizedStudentId = AccountValidator.normalizeIdentifier(studentId);
        String[] columns = new String[]{
                SmartCampusDatabaseHelper.COLUMN_STUDENT_ID,
                SmartCampusDatabaseHelper.COLUMN_NICK_NAME,
                SmartCampusDatabaseHelper.COLUMN_CLASS_NAME,
                SmartCampusDatabaseHelper.COLUMN_PASSWORD_HASH,
                SmartCampusDatabaseHelper.COLUMN_SALT,
                SmartCampusDatabaseHelper.COLUMN_CREATE_TIME
        };
        try (Cursor cursor = databaseHelper.getReadableDatabase().query(
                SmartCampusDatabaseHelper.TABLE_USERS,
                columns,
                SmartCampusDatabaseHelper.COLUMN_STUDENT_ID + " = ?",
                new String[]{normalizedStudentId},
                null,
                null,
                null,
                "1"
        )) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            return new User(
                    cursor.getString(cursor.getColumnIndexOrThrow(
                            SmartCampusDatabaseHelper.COLUMN_STUDENT_ID
                    )),
                    cursor.getString(cursor.getColumnIndexOrThrow(
                            SmartCampusDatabaseHelper.COLUMN_NICK_NAME
                    )),
                    cursor.getString(cursor.getColumnIndexOrThrow(
                            SmartCampusDatabaseHelper.COLUMN_CLASS_NAME
                    )),
                    cursor.getBlob(cursor.getColumnIndexOrThrow(
                            SmartCampusDatabaseHelper.COLUMN_PASSWORD_HASH
                    )),
                    cursor.getBlob(cursor.getColumnIndexOrThrow(
                            SmartCampusDatabaseHelper.COLUMN_SALT
                    )),
                    cursor.getLong(cursor.getColumnIndexOrThrow(
                            SmartCampusDatabaseHelper.COLUMN_CREATE_TIME
                    ))
            );
        }
    }
}
