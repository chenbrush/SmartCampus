package com.chenbrush.smartcampus.util;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.model.DormitorySensorSnapshot;

/**
 * 首页与寝室监测页共用的云平台数据显示格式。
 */
public final class DormitorySensorFormatter {

    private DormitorySensorFormatter() {
    }

    @NonNull
    public static String formatReading(
            @NonNull Context context,
            @NonNull DormitorySensorSnapshot.Reading reading,
            @StringRes int fallbackUnitRes
    ) {
        if (!reading.hasValue()) {
            return context.getString(R.string.sensor_value_placeholder);
        }
        String value = reading.getValue();
        String unit = reading.getUnit();
        if (unit == null || unit.trim().isEmpty()) {
            unit = context.getString(fallbackUnitRes);
        }
        if (unit.trim().isEmpty()) {
            return value;
        }
        return context.getString(R.string.sensor_value_with_unit, value, unit);
    }

    @NonNull
    public static String formatSwitch(
            @NonNull Context context,
            @NonNull DormitorySensorSnapshot.SwitchState switchState
    ) {
        if (switchState == DormitorySensorSnapshot.SwitchState.ON) {
            return context.getString(R.string.sensor_switch_on);
        }
        if (switchState == DormitorySensorSnapshot.SwitchState.OFF) {
            return context.getString(R.string.sensor_switch_off);
        }
        return context.getString(R.string.sensor_value_placeholder);
    }

    @NonNull
    public static String formatStatus(
            @NonNull Context context,
            @NonNull DormitorySensorSnapshot snapshot
    ) {
        if (snapshot.getLoadState() == DormitorySensorSnapshot.LoadState.LOADING) {
            return context.getString(R.string.sensor_status_loading);
        }
        if (snapshot.getLoadState() == DormitorySensorSnapshot.LoadState.SUCCESS) {
            if (snapshot.getConnectionState()
                    == DormitorySensorSnapshot.ConnectionState.OFFLINE) {
                return context.getString(
                        R.string.sensor_status_device_offline,
                        DateUtil.formatLocalTime(snapshot.getUpdatedAtMillis())
                );
            }
            return context.getString(
                    R.string.sensor_status_updated,
                    DateUtil.formatLocalTime(snapshot.getUpdatedAtMillis())
            );
        }

        DormitorySensorSnapshot.ErrorReason reason = snapshot.getErrorReason();
        if (reason == DormitorySensorSnapshot.ErrorReason.CONFIGURATION) {
            return context.getString(R.string.sensor_status_configuration_error);
        }
        if (snapshot.hasData()) {
            return context.getString(
                    R.string.sensor_status_stale,
                    DateUtil.formatLocalTime(snapshot.getUpdatedAtMillis())
            );
        }
        if (reason == DormitorySensorSnapshot.ErrorReason.AUTHENTICATION) {
            return context.getString(R.string.sensor_status_authentication_error);
        }
        if (reason == DormitorySensorSnapshot.ErrorReason.NETWORK) {
            return context.getString(R.string.sensor_status_network_error);
        }
        return context.getString(R.string.sensor_status_cloud_error);
    }
}
