package com.chenbrush.smartcampus;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.adapter.SegmentedListAdapter;
import com.chenbrush.smartcampus.model.DormitorySensorSnapshot;
import com.chenbrush.smartcampus.network.DormitoryCloudRepository;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.util.DormitorySensorFormatter;

import java.util.Arrays;
import java.util.List;

/**
 * 寝室监测页：展示 NLE 云平台每 5 秒刷新的五项设备状态。
 */
public class DormitorySensorActivity extends AppCompatActivity {

    private final SegmentedListAdapter adapter = new SegmentedListAdapter();

    private TextView sensorStatusView;
    private LiveData<DormitorySensorSnapshot> sensorSnapshots;
    private Observer<DormitorySensorSnapshot> snapshotObserver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SessionPrefs sessionPrefs = new SessionPrefs(this);
        if (!sessionPrefs.hasValidSession()) {
            sessionPrefs.clear();
            startActivity(LoginActivity.createLoginIntent(this));
            finish();
            return;
        }

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_domitory_sensor);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });

        findViewById(R.id.tool_bar).setOnClickListener(view -> finish());
        sensorStatusView = findViewById(R.id.tv_sensor_status);

        RecyclerView recyclerView = findViewById(R.id.rv_list);
        recyclerView.setAdapter(adapter);

        sensorSnapshots = DormitoryCloudRepository
                .getInstance(getApplicationContext())
                .getSnapshots();
        DormitorySensorSnapshot initialSnapshot = sensorSnapshots.getValue();
        renderSnapshot(initialSnapshot == null
                ? DormitorySensorSnapshot.loading()
                : initialSnapshot);

        snapshotObserver = this::renderSnapshot;
        sensorSnapshots.observe(this, snapshotObserver);
    }

    private void renderSnapshot(DormitorySensorSnapshot snapshot) {
        if (isFinishing() || isDestroyed() || sensorStatusView == null) {
            return;
        }

        List<SegmentedListAdapter.Item> items = Arrays.asList(
                new SegmentedListAdapter.Item(
                        0L,
                        getString(R.string.temp),
                        DormitorySensorFormatter.formatReading(
                                this,
                                snapshot.getTemperature(),
                                R.string.sensor_unit_temperature
                        ),
                        R.drawable.thermometer_24px,
                        0
                ),
                new SegmentedListAdapter.Item(
                        1L,
                        getString(R.string.hum),
                        DormitorySensorFormatter.formatReading(
                                this,
                                snapshot.getHumidity(),
                                R.string.sensor_unit_humidity
                        ),
                        R.drawable.humidity_percentage_24px,
                        0
                ),
                new SegmentedListAdapter.Item(
                        2L,
                        getString(R.string.light),
                        DormitorySensorFormatter.formatReading(
                                this,
                                snapshot.getLight(),
                                R.string.sensor_unit_light
                        ),
                        R.drawable.wb_sunny_24px,
                        0
                ),
                new SegmentedListAdapter.Item(
                        3L,
                        getString(R.string.fan),
                        DormitorySensorFormatter.formatSwitch(this, snapshot.getFanState()),
                        R.drawable.mode_fan_24px,
                        0
                ),
                new SegmentedListAdapter.Item(
                        4L,
                        getString(R.string.lamp),
                        DormitorySensorFormatter.formatSwitch(this, snapshot.getLampState()),
                        R.drawable.lightbulb_24px,
                        0
                )
        );
        adapter.submitItems(items);
        sensorStatusView.setText(DormitorySensorFormatter.formatStatus(this, snapshot));
    }

    @Override
    protected void onDestroy() {
        if (sensorSnapshots != null && snapshotObserver != null) {
            sensorSnapshots.removeObserver(snapshotObserver);
        }
        super.onDestroy();
    }
}
