package com.chenbrush.smartcampus.model;

import androidx.annotation.Nullable;

import cn.bmob.v3.BmobObject;

/**
 * 班级步数排行榜的 Bmob 表实体。
 *
 * <p>Bmob 带类型查询会以“类的简单名”作为表名，因此类名必须与云端表
 * {@code CZZYRankRecord} 保持一致；字段名也必须与云端字段一致，不能随意改名。</p>
 */
public class CZZYRankRecord extends BmobObject {

    public static final String TABLE_NAME = "CZZYRankRecord";
    public static final String FIELD_STUDENT_ID = "studentId";
    public static final String FIELD_NICK_NAME = "nickName";
    public static final String FIELD_CLASS_NAME = "className";
    public static final String FIELD_STEPS = "steps";
    public static final String FIELD_DATE = "date";

    private String studentId;
    private String nickName;
    private String className;
    /**
     * Bmob 4.2.5 查询时先把数值解析成 Double，再重新序列化为 JSON。
     * 较大整数会变成科学计数法，Gson 无法直接写入 Integer；使用 Number
     * 可由 Gson 的 LazilyParsedNumber 接收并在取值时还原为整数。
     */
    private Number steps;
    private String date;

    @Nullable
    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    @Nullable
    public String getNickName() {
        return nickName;
    }

    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    @Nullable
    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    @Nullable
    public Integer getSteps() {
        if (steps == null) {
            return null;
        }
        double rawSteps = steps.doubleValue();
        if (rawSteps <= 0.0d) {
            return 0;
        }
        if (rawSteps >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return (int) rawSteps;
    }

    public void setSteps(Integer steps) {
        this.steps = steps;
    }

    @Nullable
    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}
