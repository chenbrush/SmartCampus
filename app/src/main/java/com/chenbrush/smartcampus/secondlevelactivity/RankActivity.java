package com.chenbrush.smartcampus.secondlevelactivity;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.BuildConfig;
import com.chenbrush.smartcampus.LoginActivity;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.adapter.RankListAdapter;
import com.chenbrush.smartcampus.databinding.ActivityRankBinding;
import com.chenbrush.smartcampus.model.CZZYRankRecord;
import com.chenbrush.smartcampus.network.RankRepository;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.util.DateUtil;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.color.MaterialColors;

import java.util.List;

import cn.bmob.v3.exception.BmobException;

/**
 * 班级步数排行榜页面。
 *
 * <p>按“班级 + 日期”从 Bmob 查询 {@code CZZYRankRecord}，按步数降序展示前 20 名，
 * 并高亮本人。查询只读，不上报或修改云端数据。</p>
 */
public class RankActivity extends AppCompatActivity {

    private static final String TAG = "RankActivity";
    private static final String DATE_PICKER_TAG = "rank_date_picker";

    private final RankRepository rankRepository = new RankRepository();

    private ActivityRankBinding binding;
    private SessionPrefs sessionPrefs;
    private String selectedDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionPrefs = new SessionPrefs(this);
        if (!sessionPrefs.hasValidSession()) {
            sessionPrefs.clear();
            startActivity(LoginActivity.createLoginIntent(this));
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        binding = ActivityRankBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        selectedDate = DateUtil.today();

        applySystemBarInsets();
        setupToolbar();
        setupFilters();
        setupActions();
    }

    private void applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });
    }

    private void setupToolbar() {
        binding.toolBar.setNavigationOnClickListener(view -> finish());
    }

    private void setupFilters() {
        binding.etRankStudentId.setText(sessionPrefs.getStudentId());
        updateDateButton();
    }

    private void setupActions() {
        binding.btnRankDate.setOnClickListener(view -> showDatePicker());
        binding.btnRankQuery.setOnClickListener(view -> performQuery());
        binding.btnRankRetry.setOnClickListener(view -> performQuery());
        binding.swipeRankRefresh.setOnRefreshListener(this::refreshFromSwipe);
        binding.swipeRankRefresh.setColorSchemeColors(
                MaterialColors.getColor(
                        binding.swipeRankRefresh,
                        androidx.appcompat.R.attr.colorPrimary
                )
        );
    }

    private void showDatePicker() {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.rank_date_picker_title)
                .setSelection(DateUtil.toUtcMillis(selectedDate))
                .build();
        datePicker.addOnPositiveButtonClickListener(selection -> {
            selectedDate = DateUtil.fromUtcMillis(selection);
            updateDateButton();
        });
        datePicker.show(getSupportFragmentManager(), DATE_PICKER_TAG);
    }

    private void updateDateButton() {
        binding.btnRankDate.setText(getString(R.string.rank_date_default, selectedDate));
    }

    private void performQuery() {
        performQuery(false);
    }

    private void refreshFromSwipe() {
        performQuery(true);
    }

    private void performQuery(boolean fromSwipe) {
        if (TextUtils.isEmpty(BuildConfig.BMOB_APPLICATION_ID)) {
            if (fromSwipe) {
                binding.swipeRankRefresh.setRefreshing(false);
            }
            showConfigError();
            return;
        }

        String className = getString(R.string.rank_class_fixed_value);
        if (!fromSwipe) {
            showLoading();
        }
        rankRepository.queryTopRankings(className, selectedDate, new RankRepository.Callback() {
            @Override
            public void onSuccess(List<CZZYRankRecord> records) {
                postToUi(() -> {
                    showRankings(records);
                    stopSwipeRefresh(fromSwipe);
                });
            }

            @Override
            public void onError(BmobException error) {
                Log.w(TAG, "query rankings failed", error);
                postToUi(() -> {
                    showNetworkError(error);
                    stopSwipeRefresh(fromSwipe);
                });
            }
        });
    }

    private void stopSwipeRefresh(boolean fromSwipe) {
        if (fromSwipe) {
            binding.swipeRankRefresh.setRefreshing(false);
        }
    }

    private void showRankings(List<CZZYRankRecord> records) {
        if (records == null || records.isEmpty()) {
            showEmpty();
            return;
        }

        RankListAdapter adapter = new RankListAdapter(textOf(binding.etRankStudentId));
        RecyclerView recyclerView = binding.rvRank;
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        adapter.submitList(records);

        binding.progressRank.setVisibility(View.GONE);
        binding.tvRankEmpty.setVisibility(View.GONE);
        binding.tvRankError.setVisibility(View.GONE);
        binding.btnRankRetry.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);
    }

    private void showLoading() {
        binding.progressRank.setVisibility(View.VISIBLE);
        binding.rvRank.setVisibility(View.GONE);
        binding.tvRankEmpty.setVisibility(View.GONE);
        binding.tvRankError.setVisibility(View.GONE);
        binding.btnRankRetry.setVisibility(View.GONE);
    }

    private void showEmpty() {
        binding.progressRank.setVisibility(View.GONE);
        binding.rvRank.setVisibility(View.GONE);
        binding.tvRankError.setVisibility(View.GONE);
        binding.btnRankRetry.setVisibility(View.GONE);
        binding.tvRankEmpty.setVisibility(View.VISIBLE);
    }

    private void showNetworkError(BmobException error) {
        binding.progressRank.setVisibility(View.GONE);
        binding.rvRank.setVisibility(View.GONE);
        binding.tvRankEmpty.setVisibility(View.GONE);
        if (error == null) {
            binding.tvRankError.setText(R.string.rank_error_network);
        } else {
            String message = error.getMessage();
            if (TextUtils.isEmpty(message)) {
                message = getString(R.string.rank_unknown_error);
            }
            binding.tvRankError.setText(getString(
                    R.string.rank_error_network_detail,
                    error.getErrorCode(),
                    message
            ));
        }
        binding.tvRankError.setVisibility(View.VISIBLE);
        binding.btnRankRetry.setVisibility(View.VISIBLE);
    }

    private void showConfigError() {
        binding.progressRank.setVisibility(View.GONE);
        binding.rvRank.setVisibility(View.GONE);
        binding.tvRankEmpty.setVisibility(View.GONE);
        binding.btnRankRetry.setVisibility(View.GONE);
        binding.tvRankError.setText(R.string.rank_error_config);
        binding.tvRankError.setVisibility(View.VISIBLE);
    }

    private void postToUi(Runnable action) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || binding == null) {
                return;
            }
            action.run();
        });
    }

    private String textOf(android.widget.EditText editText) {
        return editText.getText() == null
                ? ""
                : editText.getText().toString().trim();
    }
}
