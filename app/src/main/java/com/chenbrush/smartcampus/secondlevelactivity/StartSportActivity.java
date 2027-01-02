package com.chenbrush.smartcampus.secondlevelactivity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdate;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.MapView;
import com.amap.api.maps.MapsInitializer;
import com.amap.api.maps.model.MyLocationStyle;
import com.amap.api.services.core.ServiceSettings;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.pref.StepAndSportPrefs;
import com.chenbrush.smartcampus.util.SportTimer;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class StartSportActivity extends AppCompatActivity {

    private static final int LOCATION_PERMISSION_CODE = 10086;
    private static final long TIMER_TICK_MILLIS = 1_000L;
    private static final long MIN_SAVED_SPORT_MILLIS = 60_000L;
    private static final String STATE_ELAPSED_MILLIS = "sport_elapsed_millis";
    private static final String STATE_TIMER_RUNNING = "sport_timer_running";
    private static final String STATE_TIMER_STOPPED = "sport_timer_stopped";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SportTimer sportTimer = new SportTimer();

    private MapView mapView;
    private AMap aMap;
    private TextView tvTime;
    private MaterialButton btnPause;
    private MaterialButton btnStop;
    private StepAndSportPrefs stepAndSportPrefs;

    private final Runnable timerTick = () -> {
        if (!sportTimer.isRunning()) {
            return;
        }
        renderElapsedTime(SystemClock.elapsedRealtime());
        scheduleNextTimerTick();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_start_sport);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.tool_bar).setOnClickListener(view -> finish());

        MapsInitializer.updatePrivacyShow(this, true, true);
        MapsInitializer.updatePrivacyAgree(this, true);
        ServiceSettings.updatePrivacyShow(this, true, true);
        ServiceSettings.updatePrivacyAgree(this, true);

        mapView = findViewById(R.id.amap_map_view);
        mapView.onCreate(savedInstanceState);
        checkPermission();

        tvTime = findViewById(R.id.tv_time);
        btnPause = findViewById(R.id.btn_pause);
        btnStop = findViewById(R.id.btn_stop);
        stepAndSportPrefs = new StepAndSportPrefs(this);
        restoreOrStartTimer(savedInstanceState);
        renderElapsedTime(SystemClock.elapsedRealtime());
        renderTimerControls();
        scheduleNextTimerTick();

        btnPause.setOnClickListener(view -> toggleTimer());
        btnStop.setOnClickListener(view -> stopTimer());
    }

    private void restoreOrStartTimer(Bundle savedInstanceState) {
        long now = SystemClock.elapsedRealtime();
        if (savedInstanceState == null
                || !savedInstanceState.containsKey(STATE_TIMER_STOPPED)) {
            sportTimer.start(now);
            return;
        }
        sportTimer.restore(
                savedInstanceState.getLong(STATE_ELAPSED_MILLIS, 0L),
                savedInstanceState.getBoolean(STATE_TIMER_RUNNING, false),
                savedInstanceState.getBoolean(STATE_TIMER_STOPPED, false),
                now
        );
    }

    private void toggleTimer() {
        if (sportTimer.isStopped()) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (sportTimer.isRunning()) {
            sportTimer.pause(now);
            handler.removeCallbacks(timerTick);
        } else {
            sportTimer.start(now);
            scheduleNextTimerTick();
        }
        renderElapsedTime(now);
        renderTimerControls();
    }

    private void stopTimer() {
        long now = SystemClock.elapsedRealtime();
        if (sportTimer.elapsedMillis(now) < MIN_SAVED_SPORT_MILLIS) {
            showTooShortDialog();
            return;
        }
        finishSession(true);
    }

    private void showTooShortDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sport_duration_too_short_title)
                .setMessage(R.string.sport_duration_too_short_message)
                .setPositiveButton(
                        R.string.sport_duration_too_short_stop,
                        (dialogInterface, which) -> finishSession(false)
                )
                .setNegativeButton(R.string.sport_duration_too_short_continue, null)
                .show();
    }

    private void finishSession(boolean shouldSave) {
        if (sportTimer.isStopped()) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        long elapsedMillis = sportTimer.elapsedMillis(now);
        sportTimer.stop(now);
        handler.removeCallbacks(timerTick);
        renderElapsedTime(now);
        renderTimerControls();
        if (shouldSave) {
            long elapsedMinutes = elapsedMillis / MIN_SAVED_SPORT_MILLIS;
            int safeMinutes = (int) Math.min(elapsedMinutes, Integer.MAX_VALUE);
            stepAndSportPrefs.saveSportValue(safeMinutes);
        }
        finish();
    }

    private void renderElapsedTime(long nowMillis) {
        long totalSeconds = sportTimer.elapsedMillis(nowMillis) / TIMER_TICK_MILLIS;
        long hours = totalSeconds / 3_600L;
        long minutes = (totalSeconds / 60L) % 60L;
        long seconds = totalSeconds % 60L;
        tvTime.setText(getString(
                R.string.sport_duration_format,
                hours,
                minutes,
                seconds
        ));
    }

    private void renderTimerControls() {
        if (sportTimer.isStopped()) {
            btnPause.setEnabled(false);
            btnStop.setEnabled(false);
            btnPause.setIconResource(R.drawable.play_arrow_24px);
            btnPause.setText(R.string.resume);
            btnStop.setText(R.string.sport_timer_stopped);
            return;
        }

        btnPause.setEnabled(true);
        btnStop.setEnabled(true);
        btnStop.setText(R.string.stop);
        if (sportTimer.isRunning()) {
            btnPause.setIconResource(R.drawable.pause_24px);
            btnPause.setText(R.string.pause);
        } else {
            btnPause.setIconResource(R.drawable.play_arrow_24px);
            btnPause.setText(R.string.resume);
        }
    }

    private void scheduleNextTimerTick() {
        handler.removeCallbacks(timerTick);
        if (!sportTimer.isRunning()) {
            return;
        }
        long elapsedMillis = sportTimer.elapsedMillis(SystemClock.elapsedRealtime());
        long delayMillis = TIMER_TICK_MILLIS - elapsedMillis % TIMER_TICK_MILLIS;
        handler.postDelayed(timerTick, delayMillis);
    }

    private void checkPermission() {
        String[] perms;

        // android 12+ needs fine and coarse location access
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms = new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
        } else {
            perms = new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
        }

        boolean allGranted = true;
        for (String perm : perms) {
            if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_DENIED) {
                allGranted = false;
                break;
            }
        }

        if (!allGranted) {
            ActivityCompat.requestPermissions(this, perms, LOCATION_PERMISSION_CODE);
        } else {
            initMap();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults, int deviceId) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults, deviceId);
        if (requestCode != LOCATION_PERMISSION_CODE) {
            return;
        }

        boolean ok = true;
        for (int result : grantResults) {
            if (result == PackageManager.PERMISSION_DENIED) {
                ok = false;
                break;
            }
        }

        if (ok) {
            initMap();
        } else {
            Toast.makeText(this, "定位权限被拒绝，可以到设置中重新开启", Toast.LENGTH_SHORT).show();
        }
    }

    private void initMap() {
        aMap = mapView.getMap();
        // 创建一个新的位置样式
        MyLocationStyle myLocationStyle = new MyLocationStyle();
        myLocationStyle.interval(2000L);
        myLocationStyle.myLocationType(MyLocationStyle.LOCATION_TYPE_LOCATION_ROTATE);
        myLocationStyle.showMyLocation(true);
        aMap.setMyLocationStyle(myLocationStyle);
        aMap.setMyLocationEnabled(true);
        // 设置缩放大小
        CameraUpdate cameraUpdate = CameraUpdateFactory.zoomTo(17);
        aMap.animateCamera(cameraUpdate);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(timerTick);
        aMap = null;
        super.onDestroy();
        mapView.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
        if (sportTimer.isRunning()) {
            renderElapsedTime(SystemClock.elapsedRealtime());
            scheduleNextTimerTick();
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(timerTick);
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(
                STATE_ELAPSED_MILLIS,
                sportTimer.elapsedMillis(SystemClock.elapsedRealtime())
        );
        outState.putBoolean(STATE_TIMER_RUNNING, sportTimer.isRunning());
        outState.putBoolean(STATE_TIMER_STOPPED, sportTimer.isStopped());
        mapView.onSaveInstanceState(outState);
    }
}
