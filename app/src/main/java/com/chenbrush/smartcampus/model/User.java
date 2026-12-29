package com.chenbrush.smartcampus.model;

import androidx.annotation.NonNull;

/**
 * 本地用户账号。
 *
 * <p>密码只以盐和派生哈希形式短暂承载，不提供明文密码字段。</p>
 */
public final class User {

    @NonNull
    private final String studentId;
    @NonNull
    private final String nickName;
    @NonNull
    private final String className;
    @NonNull
    private final byte[] passwordHash;
    @NonNull
    private final byte[] salt;
    private final long createTime;

    public User(
            @NonNull String studentId,
            @NonNull String nickName,
            @NonNull String className,
            @NonNull byte[] passwordHash,
            @NonNull byte[] salt,
            long createTime
    ) {
        this.studentId = studentId;
        this.nickName = nickName;
        this.className = className;
        this.passwordHash = passwordHash.clone();
        this.salt = salt.clone();
        this.createTime = createTime;
    }

    @NonNull
    public String getStudentId() {
        return studentId;
    }

    @NonNull
    public String getNickName() {
        return nickName;
    }

    @NonNull
    public String getClassName() {
        return className;
    }

    @NonNull
    public byte[] getPasswordHash() {
        return passwordHash.clone();
    }

    @NonNull
    public byte[] getSalt() {
        return salt.clone();
    }

    public long getCreateTime() {
        return createTime;
    }
}
