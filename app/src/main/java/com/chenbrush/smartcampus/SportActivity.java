package com.chenbrush.smartcampus;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.adapter.SegmentedListAdapter;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.pref.StepPrefs;
import com.chenbrush.smartcampus.secondlevelactivity.RankActivity;
import com.chenbrush.smartcampus.util.StepCountParser;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Arrays;

public class SportActivity extends AppCompatActivity {

    private static final long ITEM_ID_EDIT_TARGET = 0L;
    private static final long ITEM_ID_EDIT_TODAY_STEPS = 1L;
    private static final long ITEM_ID_VIEW_RANK = 2L;

    private final SegmentedListAdapter adapter = new SegmentedListAdapter();
    private StepPrefs stepPrefs;
    private TextView tvStepNumber;
    private ProgressBar progressStep;
    private TextView tvGoalStepNumber;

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
        setContentView(R.layout.activity_sport);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        stepPrefs = new StepPrefs(this);
        findViewById(R.id.tool_bar).setOnClickListener(view -> finish());
        RecyclerView recyclerView = findViewById(R.id.rv_list);
        recyclerView.setAdapter(adapter);
        addDefaultItem();

        tvStepNumber = findViewById(R.id.tv_step_number);
        tvGoalStepNumber = findViewById(R.id.tv_goal_step_number);
        tvStepNumber.setText(String.valueOf(stepPrefs.getTodaySteps()));
        tvGoalStepNumber.setText(String.valueOf(stepPrefs.getGoalSteps()));
        progressStep = findViewById(R.id.progress_step);
        progressStep.setMax(stepPrefs.getGoalSteps());
        progressStep.setProgress(stepPrefs.getTodaySteps(), true);

        adapter.setOnItemClickListener((item, position) -> {
            if (item.getId() == ITEM_ID_VIEW_RANK) {
                startActivity(new Intent(this, RankActivity.class));
            } else if (item.getId() == ITEM_ID_EDIT_TODAY_STEPS) {
                showEditTodayStepsDialog();
            } else if (item.getId() == ITEM_ID_EDIT_TARGET) {
                showEditGoalStepsDialog();
            }
        });
    }

    private void showEditGoalStepsDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_view, null, false);
        TextInputLayout tilTodayStep = dialogView.findViewById(R.id.til_today_step);
        TextInputEditText etTodayStepValue = dialogView.findViewById(R.id.et_today_step_value);
        etTodayStepValue.setText(String.valueOf(stepPrefs.getGoalSteps()));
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
                    stepPrefs.saveGoalSteps(steps);
                    tvGoalStepNumber.setText(String.valueOf(steps));
                    progressStep.setMax(stepPrefs.getGoalSteps());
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
        etTodayStepValue.setText(String.valueOf(stepPrefs.getTodaySteps()));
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
                        stepPrefs.saveTodaySteps(steps);
                        tvStepNumber.setText(String.valueOf(steps));
                        progressStep.setProgress(stepPrefs.getTodaySteps(), true);
                        dialog.dismiss();
                    } catch (IllegalArgumentException exception) {
                        tilTodayStep.setError(getString(R.string.today_step_invalid));
                    }
                })
        );
        dialog.show();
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
