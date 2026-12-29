package com.chenbrush.smartcampus.pref;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.concurrent.TimeUnit;

/**
 * 会话与用户摘要的 SharedPreferences 封装。
 *
 * <p>只保存非敏感用户摘要、登录状态和过期时间，不保存密码、哈希或盐。</p>
 */
public final class SessionPrefs {

    public static final long SESSION_DURATION_MILLIS = TimeUnit.DAYS.toMillis(7);

    private static final String PREFS_NAME = "smart_campus_session";
    private static final String KEY_STUDENT_ID = "student_id";
    private static final String KEY_NICK_NAME = "nick_name";
    private static final String KEY_CLASS_NAME = "class_name";
    private static final String KEY_EXPIRES_AT = "expires_at";
    private static final String KEY_LOGIN_STATUS = "login_status";

    private final SharedPreferences preferences;

    public SessionPrefs(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getStudentId() {
        return preferences.getString(KEY_STUDENT_ID, "");
    }

    public String getNickName() {
        return preferences.getString(KEY_NICK_NAME, "");
    }

    public String getClassName() {
        return preferences.getString(KEY_CLASS_NAME, "");
    }

    public long getExpiresAt() {
        return preferences.getLong(KEY_EXPIRES_AT, 0L);
    }

    public boolean getLoginStatus() {
        return preferences.getBoolean(KEY_LOGIN_STATUS, false);
    }

    public boolean hasValidSession() {
        return SessionPolicy.isValid(
                getLoginStatus(),
                getStudentId(),
                getNickName(),
                getClassName(),
                getExpiresAt(),
                System.currentTimeMillis()
        );
    }

    public boolean hasStoredSessionData() {
        return getLoginStatus()
                || getExpiresAt() > 0L
                || !TextUtils.isEmpty(getStudentId())
                || !TextUtils.isEmpty(getNickName())
                || !TextUtils.isEmpty(getClassName());
    }

    public void saveSession(
            String studentId,
            String nickName,
            String className,
            long expiresAt
    ) {
        preferences.edit()
                .putString(KEY_STUDENT_ID, studentId)
                .putString(KEY_NICK_NAME, nickName)
                .putString(KEY_CLASS_NAME, className)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .putBoolean(KEY_LOGIN_STATUS, true)
                .apply();
    }

    public void updateNickName(String nickName) {
        preferences.edit()
                .putString(KEY_NICK_NAME, nickName)
                .apply();
    }

    public void clear() {
        preferences.edit().clear().apply();
    }
}
