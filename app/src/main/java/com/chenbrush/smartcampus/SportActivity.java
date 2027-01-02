package com.chenbrush.smartcampus;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.adapter.SegmentedListAdapter;
import com.chenbrush.smartcampus.model.CZZYRankRecord;
import com.chenbrush.smartcampus.model.RankingSummary;
import com.chenbrush.smartcampus.network.RankRepository;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.pref.StepAndSportPrefs;
import com.chenbrush.smartcampus.secondlevelactivity.RankActivity;
import com.chenbrush.smartcampus.secondlevelactivity.StartSportActivity;
import com.chenbrush.smartcampus.util.DateUtil;
import com.chenbrush.smartcampus.util.StepCountParser;
import com.chenbrush.smartcampus.util.StepRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Locale;

import cn.bmob.v3.exception.BmobException;

public class SportActivity extends AppCompatActivity {

    private static final String TAG = "SportActivity";

    private static final long ITEM_ID_EDIT_TARGET = 0L;
    private static final long ITEM_ID_EDIT_TODAY_STEPS = 1L;
    private static final long ITEM_ID_VIEW_RANK = 2L;

    private final SegmentedListAdapter adapter = new SegmentedListAdapter();
    private StepAndSportPrefs stepAndSportPrefs;
    private SessionPrefs sessionPrefs;
    private RankRepository rankRepository;
    private TextView tvStepNumber;
    private ProgressBar progressStep;
    private TextView tvGoalStepNumber;
    private TextView tvRankNumber;
    private TextView tvRemainOfAbove;
    private TextView tvFirstStep;
    private TextView tvSportRankStatus;
    private View progressSportRank;
    private View btnSportRankRetry;
    private int rankingRequestId;
    private StepRepository stepRepository;
    private ActivityResultLauncher<String> recognitionPermissionLauncher;
    private boolean activityResumed;
    private boolean trackingStarted;
    private boolean permissionRequestInFlight;
    private boolean sensorUnavailableNotified;
    private TextView tvWeekSportValue;
    private CircularProgressIndicator cirProgressWeekSport;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        recognitionPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                this::handleRecognitionPermissionResult
        );
        sessionPrefs = new SessionPrefs(this);
        if (!sessionPrefs.hasValidSession()) {
            sessionPrefs.clear();
            startActivity(LoginActivity.createLoginIntent(this));
            finish();
            return;
        }
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sport);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        stepAndSportPrefs = new StepAndSportPrefs(this);
        stepRepository = StepRepository.getInstance(this);
        rankRepository = new RankRepository();
        findViewById(R.id.tool_bar).setOnClickListener(view -> finish());

        RecyclerView recyclerView = findViewById(R.id.rv_list);
        recyclerView.setAdapter(adapter);
        addDefaultItem();

        tvStepNumber = findViewById(R.id.tv_step_number);
        tvGoalStepNumber = findViewById(R.id.tv_goal_step_number);
        tvGoalStepNumber.setText(String.valueOf(stepAndSportPrefs.getGoalSteps()));
        tvWeekSportValue = findViewById(R.id.tv_week_sport_value);
        progressStep = findViewById(R.id.progress_step);
        tvRankNumber = findViewById(R.id.tv_rank_number);
        tvRemainOfAbove = findViewById(R.id.tv_remain_of_above);
        tvFirstStep = findViewById(R.id.tv_first_step);
        tvSportRankStatus = findViewById(R.id.tv_sport_rank_status);
        progressSportRank = findViewById(R.id.progress_sport_rank);
        btnSportRankRetry = findViewById(R.id.btn_sport_rank_retry);
        MaterialButton btnStartSport = findViewById(R.id.btn_start_sport);
        MaterialButton btnEditSport = findViewById(R.id.btn_edit_sport);
        cirProgressWeekSport = findViewById(R.id.cir_progress_week_sport);

        btnSportRankRetry.setOnClickListener(view -> syncTodayRanking());
        btnStartSport.setOnClickListener(view -> startActivity(new Intent(SportActivity.this, StartSportActivity.class)));
        btnEditSport.setOnClickListener(view -> {
            View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_view, null, false);
            TextInputLayout tilTodayStep = dialogView.findViewById(R.id.til_today_step);
            TextInputEditText etTodayStepValue = dialogView.findViewById(R.id.et_today_step_value);
            etTodayStepValue.setText(String.valueOf(stepAndSportPrefs.getWeekSportSetValue()));
            etTodayStepValue.setSelection(etTodayStepValue.length());
            tilTodayStep.setHint(getString(R.string.sport_edit_week_sport_set_value));

            AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .setTitle(getString(R.string.sport_edit_week_sport_set_value))
                .setPositiveButton(R.string.action_confirm, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
            dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view1 -> {
                    CharSequence input = etTodayStepValue.getText();
                    try {
                        int value = StepCountParser.parse(
                            input == null ? "0" : input.toString()
                        );
                        stepAndSportPrefs.saveSportSetValue(value);
                        showSportValue();
                        Integer currentSteps = stepRepository.getSteps().getValue();
                        renderTodaySteps(currentSteps == null
                            ? stepAndSportPrefs.getTodaySteps()
                            : currentSteps);
                        dialog.dismiss();
                    } catch (IllegalArgumentException exception) {
                        tilTodayStep.setError(getString(R.string.today_step_invalid));
                    }
                })
            );
            dialog.show();

        });

        adapter.setOnItemClickListener((item, position) -> {
            if (item.getId() == ITEM_ID_VIEW_RANK) {
                startActivity(new Intent(this, RankActivity.class));
            } else if (item.getId() == ITEM_ID_EDIT_TODAY_STEPS) {
                showEditTodayStepsDialog();
            } else if (item.getId() == ITEM_ID_EDIT_TARGET) {
                showEditGoalStepsDialog();
            }
        });

        Integer currentSteps = stepRepository.getSteps().getValue();
        renderTodaySteps(currentSteps == null ? stepAndSportPrefs.getTodaySteps() : currentSteps);
        stepRepository.getSteps().observe(this, this::renderTodaySteps);
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        if (sessionPrefs == null) {
            return;
        }
        if (!sessionPrefs.hasValidSession()) {
            sessionPrefs.clear();
            startActivity(LoginActivity.createLoginIntent(this));
            finish();
            return;
        }
        ensureStepTracking();
        syncTodayRanking();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        stopStepTracking();
        super.onPause();
    }

    private void ensureStepTracking() {
        if (stepRepository == null || trackingStarted || permissionRequestInFlight) {
            return;
        }
        if (!stepRepository.isSupported()) {
            if (!sensorUnavailableNotified) {
                sensorUnavailableNotified = true;
                showSportMessage(R.string.sport_step_sensor_unavailable, 0, null);
            }
            return;
        }
        if (stepRepository.hasPermission()) {
            startStepTracking();
            return;
        }
        if (!stepAndSportPrefs.hasRequestedRecognitionPermission()) {
            requestRecognitionPermission();
        } else {
            showPermissionManualMessage();
        }
    }

    private void requestRecognitionPermission() {
        if (!activityResumed || permissionRequestInFlight) {
            return;
        }
        stepAndSportPrefs.markRecognitionPermissionRequested();
        permissionRequestInFlight = true;
        recognitionPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION);
    }

    private void handleRecognitionPermissionResult(boolean granted) {
        permissionRequestInFlight = false;
        if (!activityResumed) {
            return;
        }
        if (granted) {
            ensureStepTracking();
        } else {
            showPermissionManualMessage();
        }
    }

    private void startStepTracking() {
        if (!activityResumed
                || trackingStarted
                || stepRepository == null
                || !stepRepository.isSupported()
                || !stepRepository.hasPermission()) {
            return;
        }
        stepRepository.startTracking();
        trackingStarted = true;
    }

    private void stopStepTracking() {
        if (trackingStarted && stepRepository != null) {
            stepRepository.stopTracking();
            trackingStarted = false;
        }
    }

    private void showPermissionManualMessage() {
        showSportMessage(
                R.string.sport_step_permission_manual,
                R.string.sport_step_permission_grant,
                this::requestRecognitionPermission
        );
    }

    private void showSportMessage(int messageRes, int actionRes, Runnable action) {
        View root = findViewById(R.id.main);
        if (root == null || !activityResumed) {
            return;
        }
        Snackbar snackbar = Snackbar.make(root, messageRes, Snackbar.LENGTH_LONG);
        if (actionRes != 0 && action != null) {
            snackbar.setAction(actionRes, view -> action.run());
        }
        snackbar.show();
    }

    private void renderTodaySteps(int steps) {
        if (tvStepNumber == null || progressStep == null || stepAndSportPrefs == null) {
            return;
        }
        tvStepNumber.setText(String.valueOf(steps));
        progressStep.setMax(Math.max(1, stepAndSportPrefs.getGoalSteps()));
        progressStep.setProgress(steps, true);
    }

    private void showDevelopBuilding(){
        Toast.makeText(this, "功能开发中，敬请期待", Toast.LENGTH_SHORT).show();
    }

    private void showEditGoalStepsDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_view, null, false);
        TextInputLayout tilTodayStep = dialogView.findViewById(R.id.til_today_step);
        TextInputEditText etTodayStepValue = dialogView.findViewById(R.id.et_today_step_value);
        etTodayStepValue.setText(String.valueOf(stepAndSportPrefs.getGoalSteps()));
        etTodayStepValue.setSelection(etTodayStepValue.length());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
            .setView(dialogView)
            .setTitle("编辑每日目标步数")
            .setPositiveButton(R.string.action_confirm, null)
            .setNegativeButton(R.string.action_cancel, null)
            .create();
        dialog.setOnShowListener(ignored ->
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                CharSequence input = etTodayStepValue.getText();
                try {
                    int steps = StepCountParser.parse(
                        input == null ? "0" : input.toString()
                    );
                    stepAndSportPrefs.saveGoalSteps(steps);
                    tvGoalStepNumber.setText(String.valueOf(steps));
                    Integer currentSteps = stepRepository.getSteps().getValue();
                    renderTodaySteps(currentSteps == null
                            ? stepAndSportPrefs.getTodaySteps()
                            : currentSteps);
                    dialog.dismiss();
                } catch (IllegalArgumentException exception) {
                    tilTodayStep.setError(getString(R.string.today_step_invalid));
                }
            })
        );
        dialog.show();
    }

    private void showEditTodayStepsDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_view, null, false);
        TextInputLayout tilTodayStep = dialogView.findViewById(R.id.til_today_step);
        TextInputEditText etTodayStepValue = dialogView.findViewById(R.id.et_today_step_value);
        etTodayStepValue.setText(String.valueOf(stepAndSportPrefs.getTodaySteps()));
        etTodayStepValue.setSelection(etTodayStepValue.length());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .setTitle(R.string.edit_today_step)
                .setPositiveButton(R.string.action_confirm, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                    CharSequence input = etTodayStepValue.getText();
                    try {
                        int steps = StepCountParser.parse(
                                input == null ? "0" : input.toString()
                        );
                        stepRepository.applyManualSteps(steps);
                        dialog.dismiss();
                        syncTodayRanking();
                    } catch (IllegalArgumentException exception) {
                        tilTodayStep.setError(getString(R.string.today_step_invalid));
                    }
                })
        );
        dialog.show();
    }

    private void syncTodayRanking() {
        if (tvRankNumber == null
                || tvRemainOfAbove == null
                || tvFirstStep == null
                || rankRepository == null) {
            return;
        }
        int requestId = ++rankingRequestId;
        showRankingLoading();

        if (TextUtils.isEmpty(BuildConfig.BMOB_APPLICATION_ID)) {
            showRankingError(requestId, R.string.rank_error_config, false);
            return;
        }

        CZZYRankRecord record = new CZZYRankRecord();
        record.setStudentId(sessionPrefs.getStudentId());
        record.setNickName(sessionPrefs.getNickName());
        record.setClassName(sessionPrefs.getClassName());
        record.setSteps(stepAndSportPrefs.getTodaySteps());
        record.setDate(DateUtil.today());

        rankRepository.syncRanking(record, new RankRepository.SummaryCallback() {
            @Override
            public void onSuccess(@androidx.annotation.NonNull RankingSummary summary) {
                postRankingResult(requestId, () -> showRankingSummary(summary));
            }

            @Override
            public void onError(@androidx.annotation.NonNull BmobException error) {
                Log.w(TAG, "sync ranking failed", error);
                postRankingResult(
                        requestId,
                        () -> showRankingError(
                                requestId,
                                R.string.rank_status_sync_failed,
                                true
                        )
                );
            }
        });
    }

    private void showRankingLoading() {
        tvRankNumber.setText(R.string.rank_value_placeholder);
        tvRemainOfAbove.setText(R.string.rank_value_placeholder);
        tvFirstStep.setText(R.string.rank_value_placeholder);
        progressSportRank.setVisibility(View.VISIBLE);
        tvSportRankStatus.setText(R.string.rank_status_syncing);
        tvSportRankStatus.setVisibility(View.VISIBLE);
        btnSportRankRetry.setVisibility(View.GONE);
        showSportValue();
    }

    private void showRankingSummary(RankingSummary summary) {
        NumberFormat numberFormat = NumberFormat.getIntegerInstance(Locale.getDefault());
        tvRankNumber.setText(getString(R.string.main_rank_value, summary.getRank()));
        tvRemainOfAbove.setText(summary.isFirstPlace()
                ? getString(R.string.main_rank_first_place)
                : getString(
                        R.string.main_steps_value,
                        numberFormat.format(summary.getStepsBehindPrevious())
                ));
        tvFirstStep.setText(getString(
                R.string.main_steps_value,
                numberFormat.format(summary.getFirstPlaceSteps())
        ));
        progressSportRank.setVisibility(View.GONE);
        tvSportRankStatus.setVisibility(View.GONE);
        btnSportRankRetry.setVisibility(View.GONE);
    }

    private void showRankingError(int requestId, int messageRes, boolean retryable) {
        if (requestId != rankingRequestId || tvSportRankStatus == null) {
            return;
        }
        tvRankNumber.setText(R.string.rank_value_placeholder);
        tvRemainOfAbove.setText(R.string.rank_value_placeholder);
        tvFirstStep.setText(R.string.rank_value_placeholder);
        progressSportRank.setVisibility(View.GONE);
        tvSportRankStatus.setText(messageRes);
        tvSportRankStatus.setVisibility(View.VISIBLE);
        btnSportRankRetry.setVisibility(retryable ? View.VISIBLE : View.GONE);
    }

    private void showSportValue() {
        int weekSportValue = stepAndSportPrefs.getWeekSportValue();
        int weekSportTarget = Math.max(1, stepAndSportPrefs.getWeekSportSetValue());
        cirProgressWeekSport.setMax(weekSportTarget);
        cirProgressWeekSport.setProgress(Math.min(weekSportValue, weekSportTarget));
        tvWeekSportValue.setText(String.valueOf(weekSportValue));
    }

    private void postRankingResult(int requestId, Runnable action) {
        View root = findViewById(R.id.main);
        if (root == null) {
            return;
        }
        root.post(() -> {
            if (!isFinishing()
                    && !isDestroyed()
                    && requestId == rankingRequestId) {
                action.run();
            }
        });
    }

    @Override
    protected void onDestroy() {
        rankingRequestId++;
        super.onDestroy();
    }

    private void addDefaultItem(){
        if (adapter.getItemCount() != 0) return;

        adapter.submitItems(Arrays.asList(
            new SegmentedListAdapter.Item(
                ITEM_ID_EDIT_TARGET,
                "编辑目标步数",
                null,
                R.drawable.edit_24px,
                0
            ),
            new SegmentedListAdapter.Item(
                ITEM_ID_EDIT_TODAY_STEPS,
                "编辑今日步数",
                null,
                R.drawable.contract_edit_24px,
                0
            ),
            new SegmentedListAdapter.Item(
                ITEM_ID_VIEW_RANK,
                "查看排行榜",
                null,
                R.drawable.format_list_numbered_24px,
                0
            )

        ));
    }
}
