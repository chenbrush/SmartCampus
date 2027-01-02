package com.chenbrush.smartcampus.pref;

import android.content.Context;
import android.content.SharedPreferences;

import com.chenbrush.smartcampus.util.DateUtil;

/**
 * 今日步数、目标与当前自然周运动量汇总的 SharedPreferences 封装。
 */
public final class StepAndSportPrefs {

    // 沿用已有文件名和键名，避免升级后丢失已经保存的步数。
    private static final String PREFS_NAME = "motive";
    private static final String KEY_TODAY_STEPS = "today_step";
    private static final String KEY_GOAL_STEPS = "goal_step";
    private static final String KEY_TRACKING_DATE = "tracking_date";
    private static final String KEY_LAST_SENSOR_TOTAL = "last_sensor_total";
    private static final String KEY_RECOGNITION_PERMISSION_REQUESTED =
            "recognition_permission_requested";
    private static final String KEY_WEEK_SPORT_VALUE = "week_sport_value";
    private static final String KEY_WEEK_SPORT_SET_VALUE = "week_sport_set_value";
    private static final String KEY_WEEK_SPORT_START_DATE = "week_sport_start_date";
    private static final long NO_SENSOR_ANCHOR = -1L;

    private final SharedPreferences preferences;

    public StepAndSportPrefs(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getTodaySteps() {
        return Math.max(0, preferences.getInt(KEY_TODAY_STEPS, 0));
    }

    public void saveTodaySteps(int stepCount) {
        if (stepCount < 0) {
            throw new IllegalArgumentException("Step count must not be negative");
        }
        preferences.edit()
                .putInt(KEY_TODAY_STEPS, stepCount)
                .apply();
    }

    public int getGoalSteps() {
        return Math.max(0, preferences.getInt(KEY_GOAL_STEPS, 6000));
    }

    public void saveGoalSteps(int stepCount) {
        if (stepCount < 0) {
            throw new IllegalArgumentException("Step count must not be negative");
        }
        preferences.edit()
                .putInt(KEY_GOAL_STEPS, stepCount)
                .apply();
    }

    public String getTrackingDate() {
        return preferences.getString(KEY_TRACKING_DATE, null);
    }

    public long getLastSensorTotal() {
        long value = preferences.getLong(KEY_LAST_SENSOR_TOTAL, NO_SENSOR_ANCHOR);
        return value < 0L ? NO_SENSOR_ANCHOR : value;
    }

    /**
     * 同一次提交中保存日期、今日步数和传感器基准，避免进程中断后出现半更新状态。
     */
    public void saveTrackingState(String date, int stepCount, long lastSensorTotal) {
        if (date == null || date.isEmpty()) {
            throw new IllegalArgumentException("Tracking date must not be empty");
        }
        if (stepCount < 0) {
            throw new IllegalArgumentException("Step count must not be negative");
        }
        if (lastSensorTotal < NO_SENSOR_ANCHOR) {
            throw new IllegalArgumentException("Sensor total must not be less than -1");
        }
        preferences.edit()
                .putString(KEY_TRACKING_DATE, date)
                .putInt(KEY_TODAY_STEPS, stepCount)
                .putLong(KEY_LAST_SENSOR_TOTAL, lastSensorTotal)
                .apply();
    }

    public boolean hasRequestedRecognitionPermission() {
        return preferences.getBoolean(KEY_RECOGNITION_PERMISSION_REQUESTED, false);
    }

    public void markRecognitionPermissionRequested() {
        preferences.edit()
                .putBoolean(KEY_RECOGNITION_PERMISSION_REQUESTED, true)
                .apply();
    }

    /**
     * 将一次有效运动的整分钟数累加到当前自然周。
     *
     * <p>旧版本只有累计值而没有所属周。无法判断旧值所属周时按 0 处理，避免把旧版本
     * 错误写入的设备开机分钟数继续带入本周汇总；首次保存时同时写入周起始日期。</p>
     */
    public void saveSportValue(int minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Sport duration must not be negative");
        }
        String weekStartDate = DateUtil.currentWeekStartDate();
        int currentValue = getWeekSportValue(weekStartDate);
        int updatedValue = (int) Math.min(
                Integer.MAX_VALUE,
                (long) currentValue + minutes
        );
        preferences.edit()
                .putString(KEY_WEEK_SPORT_START_DATE, weekStartDate)
                .putInt(KEY_WEEK_SPORT_VALUE, updatedValue)
                .apply();
    }

    public int getWeekSportValue() {
        return getWeekSportValue(DateUtil.currentWeekStartDate());
    }

    private int getWeekSportValue(String weekStartDate) {
        String storedWeekStartDate =
                preferences.getString(KEY_WEEK_SPORT_START_DATE, null);
        if (!weekStartDate.equals(storedWeekStartDate)) {
            return 0;
        }
        return Math.max(0, preferences.getInt(KEY_WEEK_SPORT_VALUE, 0));
    }

    public void saveSportSetValue(int i) {
        if (i < 0) {
            throw new IllegalArgumentException("Sport target must not be negative");
        }
        preferences.edit()
                .putInt(KEY_WEEK_SPORT_SET_VALUE, i)
                .apply();
    }

    public int getWeekSportSetValue() {
        return Math.max(0, preferences.getInt(KEY_WEEK_SPORT_SET_VALUE, 0));
    }
}
