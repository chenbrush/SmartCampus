package com.chenbrush.smartcampus;

import android.app.Application;
import android.text.TextUtils;

import cn.bmob.v3.Bmob;

public class SmartCampus extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        if (!TextUtils.isEmpty(BuildConfig.BMOB_APPLICATION_ID)) {
            Bmob.initialize(this, BuildConfig.BMOB_APPLICATION_ID);
        }
    }
}
