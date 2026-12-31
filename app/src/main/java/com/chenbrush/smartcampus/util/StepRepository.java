package com.chenbrush.smartcampus.util;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.chenbrush.smartcampus.pref.StepAndSportPrefs;

import java.time.Duration;
import java.time.ZonedDateTime;

public class StepRepository {
    private static volatile StepRepository instance;

    private final Object stateLock = new Object();
    private final StepCounterHelper stepCounterHelper;
    private final StepAndSportPrefs stepAndSportPrefs;
    private final DailyStepTracker dailyStepTracker;
    private final MutableLiveData<Integer> stepsLiveData;
    private final Handler mainHandler;
    private final Runnable dateBoundaryRefresh = this::refreshAtDateBoundary;
    private int activeSubscriberCount;

    private StepRepository(Context context) {
        Context appContext = context.getApplicationContext();
        stepAndSportPrefs = new StepAndSportPrefs(appContext);
        dailyStepTracker = new DailyStepTracker(
                stepAndSportPrefs.getTrackingDate(),
                stepAndSportPrefs.getTodaySteps(),
                stepAndSportPrefs.getLastSensorTotal(),
                DateUtil.today()
        );
        DailyStepTracker.Snapshot initialState =
                dailyStepTracker.refreshDate(DateUtil.today());
        saveState(initialState);
        stepsLiveData = new MutableLiveData<>(initialState.getTodaySteps());
        stepCounterHelper = new StepCounterHelper(appContext, this::handleSensorSteps);
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public static StepRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (StepRepository.class) {
                if (instance == null) {
                    instance = new StepRepository(context);
                }
            }
        }
        return instance;
    }

    public boolean isSupported() {
        return stepCounterHelper.isSupported();
    }

    public boolean hasPermission() {
        return stepCounterHelper.hasPermission();
    }

    // 页面 onResume 时调用：只要有任意一个页面在前台，传感器就保持运行
    public void startTracking() {
        synchronized (stateLock) {
            DailyStepTracker.Snapshot state =
                    dailyStepTracker.refreshDate(DateUtil.today());
            saveState(state);
            publishSteps(state.getTodaySteps());
            activeSubscriberCount++;
            if (activeSubscriberCount == 1) {
                stepCounterHelper.start();
                scheduleDateBoundaryRefresh();
            }
        }
    }

    // 页面 onPause 时调用：只有所有页面都退到后台时，才关闭传感器省电
    public void stopTracking() {
        synchronized (stateLock) {
            if (activeSubscriberCount == 0) {
                return;
            }
            activeSubscriberCount--;
            if (activeSubscriberCount == 0) {
                stepCounterHelper.stop();
                mainHandler.removeCallbacks(dateBoundaryRefresh);
            }
        }
    }

    // 供任意 Activity 或 Fragment 观察步数
    public LiveData<Integer> getSteps() {
        return stepsLiveData;
    }

    /**
     * 用户手动修正今日步数后，以该值作为新的起点继续接收真实传感器增量。
     */
    public void applyManualSteps(int stepCount) {
        DailyStepTracker.Snapshot state;
        synchronized (stateLock) {
            state = dailyStepTracker.onManualSteps(DateUtil.today(), stepCount);
            saveState(state);
        }
        publishSteps(state.getTodaySteps());
    }

    private void handleSensorSteps(int sensorTotal) {
        DailyStepTracker.Snapshot state;
        synchronized (stateLock) {
            state = dailyStepTracker.onSensorStep(DateUtil.today(), sensorTotal);
            saveState(state);
        }
        publishSteps(state.getTodaySteps());
    }

    private void refreshAtDateBoundary() {
        DailyStepTracker.Snapshot state;
        synchronized (stateLock) {
            state = dailyStepTracker.refreshDate(DateUtil.today());
            saveState(state);
            if (activeSubscriberCount > 0) {
                scheduleDateBoundaryRefresh();
            }
        }
        publishSteps(state.getTodaySteps());
    }

    private void scheduleDateBoundaryRefresh() {
        mainHandler.removeCallbacks(dateBoundaryRefresh);
        ZonedDateTime now = ZonedDateTime.now();
        ZonedDateTime nextDay = now.toLocalDate()
                .plusDays(1)
                .atStartOfDay(now.getZone());
        long delayMillis = Math.max(
                1_000L,
                Duration.between(now, nextDay).toMillis() + 250L
        );
        mainHandler.postDelayed(dateBoundaryRefresh, delayMillis);
    }

    private void saveState(DailyStepTracker.Snapshot state) {
        stepAndSportPrefs.saveTrackingState(
                state.getTrackingDate(),
                state.getTodaySteps(),
                state.getLastSensorTotal()
        );
    }

    private void publishSteps(int steps) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            stepsLiveData.setValue(steps);
        } else {
            stepsLiveData.postValue(steps);
        }
    }
}
