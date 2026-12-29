package com.chenbrush.smartcampus.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.NonNull;

/**
 * 应用 SQLite 数据库定义。
 *
 * <p>表名、列名与列类型统一在此维护，业务查询由 dao 包负责。</p>
 */
public final class SmartCampusDatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "smart_campus.db";
    public static final int DATABASE_VERSION = 1;

    public static final String TABLE_USERS = "users";
    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_STUDENT_ID = "student_id";
    public static final String COLUMN_NICK_NAME = "nick_name";
    public static final String COLUMN_CLASS_NAME = "class_name";
    public static final String COLUMN_PASSWORD_HASH = "password_hash";
    public static final String COLUMN_SALT = "salt";
    public static final String COLUMN_CREATE_TIME = "create_time";

    private static final String SQL_CREATE_USERS =
            "CREATE TABLE " + TABLE_USERS + " ("
                    + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COLUMN_STUDENT_ID + " TEXT NOT NULL UNIQUE "
                    + "CHECK(length(trim(" + COLUMN_STUDENT_ID + ")) > 0), "
                    + COLUMN_NICK_NAME + " TEXT NOT NULL "
                    + "CHECK(length(trim(" + COLUMN_NICK_NAME + ")) > 0), "
                    + COLUMN_CLASS_NAME + " TEXT NOT NULL "
                    + "CHECK(length(trim(" + COLUMN_CLASS_NAME + ")) > 0), "
                    + COLUMN_PASSWORD_HASH + " BLOB NOT NULL, "
                    + COLUMN_SALT + " BLOB NOT NULL, "
                    + COLUMN_CREATE_TIME + " INTEGER NOT NULL"
                    + ")";

    private static SmartCampusDatabaseHelper instance;

    private SmartCampusDatabaseHelper(@NonNull Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    public static synchronized SmartCampusDatabaseHelper getInstance(
            @NonNull Context context
    ) {
        if (instance == null) {
            instance = new SmartCampusDatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL(SQL_CREATE_USERS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        // 后续版本必须在此逐版本编写保留用户数据的迁移语句。
        if (oldVersion < 1) {
            onCreate(database);
        }
    }
}
