package com.chenbrush.smartcampus.util;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;

import org.jspecify.annotations.Nullable;

public class StepCounterHelper implements SensorEventListener {

    private final Context context;
    private final SensorManager sensorManager;
    private final @Nullable Sensor sensor;
    private final StepListener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean registered;

    public interface StepListener {
        void onStepChanged(int totalStep);
    }

    public StepCounterHelper(Context context, StepListener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        sensorManager = (SensorManager) this.context.getSystemService(Context.SENSOR_SERVICE);
        sensor = sensorManager != null ? sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) : null;
    }

    public boolean isSupported() {
        return sensorManager != null && sensor != null;
    }

    public boolean hasPermission() {
        return context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public boolean start() {
        if (registered) {
            return true;
        }
        if (!isSupported() || !hasPermission()) {
            return false;
        }
        try {
            registered = sensorManager.registerListener(
                this,
                sensor,
                SensorManager.SENSOR_DELAY_UI,
                mainHandler
            );
        } catch (SecurityException exception) {
            registered = false;
        }
        return registered;
    }

    public void stop() {
        if (sensorManager != null && registered) {
            sensorManager.unregisterListener(this);
        }
        registered = false;
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // TYPE_STEP_COUNTER 的精度变化不影响累计值换算，无需额外处理。
    }

    @Override
    public void onSensorChanged(SensorEvent sensorEvent) {
        if (!registered
                || sensorEvent.sensor.getType() != Sensor.TYPE_STEP_COUNTER
                || sensorEvent.values.length == 0) {
            return;
        }
        float rawTotal = sensorEvent.values[0];
        if (!Float.isFinite(rawTotal) || rawTotal < 0f) {
            return;
        }
        int totalStep = rawTotal >= Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : Math.round(rawTotal);
        listener.onStepChanged(totalStep);
    }
}
