package com.chenbrush.smartcampus;

import android.app.Application;

import com.google.android.material.color.DynamicColors;

public class SmartCampus extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
