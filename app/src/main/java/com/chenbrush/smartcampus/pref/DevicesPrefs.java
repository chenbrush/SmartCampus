package com.chenbrush.smartcampus.pref;

import static android.content.Context.MODE_PRIVATE;

import android.content.Context;
import android.content.SharedPreferences;

import com.chenbrush.smartcampus.BuildConfig;

import java.util.StringJoiner;

public final class DevicesPrefs {
    private static final String PREFS_NAME = "device_prefs";
    private static final String KEY_DEVICE_ID = "device_id";
    private static final String KEY_TAG_TEMP = "tag_temp";
    private static final String KEY_TAG_HUM = "tag_hum";
    private static final String KEY_TAG_LIGHT = "tag_light";
    private static final String KEY_TAG_LAMP = "tag_lamp";
    private static final String KEY_TAG_FAN = "tag_fan";

    private final SharedPreferences sharedPreferences;

    public DevicesPrefs(Context context) {
        sharedPreferences = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    public String getDeviceId() {
        return sharedPreferences.getString(KEY_DEVICE_ID, BuildConfig.NLE_CLOUD_DEVICE_ID);
    }

    public void setDeviceId(String deviceId) {
        sharedPreferences.edit()
            .putString(KEY_DEVICE_ID, deviceId)
            .apply();
    }

    public String getTagTemp() {
        return sharedPreferences.getString(KEY_TAG_TEMP, BuildConfig.NLE_CLOUD_TAG_TEMP);
    }

    public void setTagTemp(String tag) {
        sharedPreferences.edit()
            .putString(KEY_TAG_TEMP, tag)
            .apply();
    }

    public String getTagHum() {
        return sharedPreferences.getString(KEY_TAG_HUM, BuildConfig.NLE_CLOUD_TAG_HUM);
    }

    public void setTagHum(String tag) {
        sharedPreferences.edit()
            .putString(KEY_TAG_HUM, tag)
            .apply();
    }

    public String getTagLight() {
        return sharedPreferences.getString(KEY_TAG_LIGHT, BuildConfig.NLE_CLOUD_TAG_LIGHT);
    }

    public void setTagLight(String tag) {
        sharedPreferences.edit()
            .putString(KEY_TAG_LIGHT, tag)
            .apply();
    }

    public String getTagLamp() {
        return sharedPreferences.getString(KEY_TAG_LAMP, BuildConfig.NLE_CLOUD_TAG_LAMP);
    }

    public void setTagLamp(String tag) {
        sharedPreferences.edit()
            .putString(KEY_TAG_LAMP, tag)
            .apply();
    }

    public String getTagFan() {
        return sharedPreferences.getString(KEY_TAG_FAN, BuildConfig.NLE_CLOUD_TAG_FAN);
    }

    public void setTagFan(String tag) {
        sharedPreferences.edit()
            .putString(KEY_TAG_FAN, tag)
            .apply();
    }

    public String getAllDevicesTag() {
        StringJoiner joiner = new StringJoiner(",");
        addTag(joiner, getTagTemp());
        addTag(joiner, getTagHum());
        addTag(joiner, getTagLight());
        addTag(joiner, getTagFan());
        addTag(joiner, getTagLamp());
        return joiner.toString();
    }

    private static void addTag(StringJoiner joiner, String rawTag) {
        if (rawTag != null && !rawTag.trim().isEmpty()) {
            joiner.add(rawTag.trim());
        }
    }
}
