package com.chenbrush.smartcampus.pref;

/**
 * 会话是否可用于自动登录的纯 Java 判断。
 */
final class SessionPolicy {

    private SessionPolicy() {
    }

    static boolean isValid(
            boolean loginStatus,
            String studentId,
            String nickName,
            String className,
            long expiresAt,
            long now
    ) {
        return loginStatus
                && expiresAt > now
                && studentId != null
                && !studentId.isEmpty()
                && nickName != null
                && !nickName.isEmpty()
                && className != null
                && !className.isEmpty();
    }
}
