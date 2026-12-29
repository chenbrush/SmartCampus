package com.chenbrush.smartcampus.pref;

import android.content.Context;
import android.content.SharedPreferences;

import com.chenbrush.smartcampus.model.CZZYRankRecord;

/**
 * 今日步数的 SharedPreferences 封装。
 */
public final class StepPrefs {

    // 沿用已有文件名和键名，避免升级后丢失已经保存的步数。
    private static final String PREFS_NAME = "motive";
    private static final String KEY_TODAY_STEPS = "today_step";
    private static final String KEY_GOAL_STEPS = "goal_step";

    private final SharedPreferences preferences;

    public StepPrefs(Context context) {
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

    public int getGoalSteps(){return Math.max(0, preferences.getInt(KEY_GOAL_STEPS, 6000));}

    public void saveGoalSteps(int i){
        if (i < 0) { throw new IllegalArgumentException("Step count must not be negative"); }
        preferences.edit()
            .putInt(KEY_GOAL_STEPS, i)
            .apply();
    }
}
