package com.chenbrush.smartcampus.util;

import org.jspecify.annotations.Nullable;

/**
 * 将计步传感器“开机以来累计步数”换算为当天步数。
 *
 * <p>该类只包含可在 JVM 中测试的状态转换，不访问 Android API。传感器累计值
 * 在设备重启后可能归零，因此同一天内出现更小的累计值时保留当天已有步数，
 * 并以新值重新建立基准。手动编辑后也会重新建立基准，避免下一次传感器事件
 * 把手动输入的步数覆盖或叠加错误的历史增量。</p>
 */
public final class DailyStepTracker {

    public static final long NO_SENSOR_ANCHOR = -1L;

    private String trackingDate;
    private int todaySteps;
    private long lastSensorTotal = NO_SENSOR_ANCHOR;
    private boolean sensorAnchored;

    public DailyStepTracker(
            @Nullable String persistedDate,
            int persistedSteps,
            long persistedLastSensorTotal,
            String currentDate
    ) {
        requireValidDate(currentDate);
        trackingDate = currentDate;
        todaySteps = clampSteps(persistedSteps);

        if (DateUtil.isValidDate(persistedDate)) {
            if (persistedDate.equals(currentDate)) {
                restoreSensorAnchor(persistedLastSensorTotal);
            } else {
                todaySteps = 0;
            }
            return;
        }

        // 旧版本只保存了 today_step，没有日期和传感器基准。将其视为当天手动录入值，
        // 收到首个传感器事件时再建立基准，避免升级后直接清零或叠加开机累计步数。
    }

    public Snapshot refreshDate(String currentDate) {
        requireValidDate(currentDate);
        if (!trackingDate.equals(currentDate)) {
            trackingDate = currentDate;
            todaySteps = 0;
            clearSensorAnchor();
        }
        return snapshot();
    }

    public Snapshot onSensorStep(String currentDate, long sensorTotal) {
        if (sensorTotal < 0L) {
            throw new IllegalArgumentException("Sensor total must not be negative");
        }
        refreshDate(currentDate);

        if (!sensorAnchored) {
            sensorAnchored = true;
            lastSensorTotal = sensorTotal;
            return snapshot();
        }

        if (sensorTotal < lastSensorTotal) {
            // 设备重启或传感器累计值重置时，无法恢复重置前尚未观察到的步数；
            // 保留当天已记录步数，并从新累计值重新累加。
            lastSensorTotal = sensorTotal;
            return snapshot();
        }

        long delta = sensorTotal - lastSensorTotal;
        lastSensorTotal = sensorTotal;
        todaySteps = saturatingAdd(todaySteps, delta);
        return snapshot();
    }

    public Snapshot onManualSteps(String currentDate, int manualSteps) {
        if (manualSteps < 0) {
            throw new IllegalArgumentException("Step count must not be negative");
        }
        refreshDate(currentDate);
        todaySteps = manualSteps;
        clearSensorAnchor();
        return snapshot();
    }

    public Snapshot snapshot() {
        return new Snapshot(
                trackingDate,
                todaySteps,
                sensorAnchored ? lastSensorTotal : NO_SENSOR_ANCHOR
        );
    }

    private void restoreSensorAnchor(long persistedLastSensorTotal) {
        if (persistedLastSensorTotal >= 0L) {
            sensorAnchored = true;
            lastSensorTotal = persistedLastSensorTotal;
        } else {
            clearSensorAnchor();
        }
    }

    private void clearSensorAnchor() {
        sensorAnchored = false;
        lastSensorTotal = NO_SENSOR_ANCHOR;
    }

    private static void requireValidDate(String date) {
        if (!DateUtil.isValidDate(date)) {
            throw new IllegalArgumentException("Date must use yyyy-MM-dd");
        }
    }

    private static int clampSteps(int steps) {
        return Math.max(0, steps);
    }

    private static int saturatingAdd(int currentSteps, long delta) {
        long total = (long) currentSteps + delta;
        return total >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) total;
    }

    public static final class Snapshot {

        private final String trackingDate;
        private final int todaySteps;
        private final long lastSensorTotal;

        private Snapshot(String trackingDate, int todaySteps, long lastSensorTotal) {
            this.trackingDate = trackingDate;
            this.todaySteps = todaySteps;
            this.lastSensorTotal = lastSensorTotal;
        }

        public String getTrackingDate() {
            return trackingDate;
        }

        public int getTodaySteps() {
            return todaySteps;
        }

        public long getLastSensorTotal() {
            return lastSensorTotal;
        }
    }
}
