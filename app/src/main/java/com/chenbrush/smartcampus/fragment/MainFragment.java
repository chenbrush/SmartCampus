package com.chenbrush.smartcampus.fragment;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.chenbrush.smartcampus.BuildConfig;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.databinding.FragmentMainBinding;
import com.chenbrush.smartcampus.model.CZZYRankRecord;
import com.chenbrush.smartcampus.model.RankingSummary;
import com.chenbrush.smartcampus.network.RankRepository;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.pref.StepPrefs;
import com.chenbrush.smartcampus.util.DateUtil;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.text.NumberFormat;
import java.util.Locale;

import cn.bmob.v3.exception.BmobException;

/**
 * A simple {@link Fragment} subclass.
 * Use the {@link MainFragment#newInstance} factory method to
 * create an instance of this fragment.
 */
public class MainFragment extends Fragment {

    private static final String TAG = "MainFragment";

    // TODO: Rename parameter arguments, choose names that match
    // the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
    private static final String ARG_PARAM1 = "param1";
    private static final String ARG_PARAM2 = "param2";

    // TODO: Rename and change types of parameters
    private String mParam1;
    private String mParam2;

    private FragmentMainBinding binding;
    private StepPrefs stepPrefs;
    private SessionPrefs sessionPrefs;
    private RankRepository rankRepository;
    private int rankingRequestId;

    public MainFragment() {
        // Required empty public constructor
    }

    /**
     * Use this factory method to create a new instance of
     * this fragment using the provided parameters.
     *
     * @param param1 Parameter 1.
     * @param param2 Parameter 2.
     * @return A new instance of fragment MainFragment.
     */
    // TODO: Rename and change types and number of parameters
    public static MainFragment newInstance(String param1, String param2) {
        MainFragment fragment = new MainFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PARAM1, param1);
        args.putString(ARG_PARAM2, param2);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mParam1 = getArguments().getString(ARG_PARAM1);
            mParam2 = getArguments().getString(ARG_PARAM2);
        }
        stepPrefs = new StepPrefs(requireContext());
        sessionPrefs = new SessionPrefs(requireContext());
        rankRepository = new RankRepository();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        binding = FragmentMainBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // 底部系统栏由外层 BottomNavigationView 预留，页面本身不再重复留白。
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        binding.btnHomeRankRetry.setOnClickListener(button -> syncTodayRanking());
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshTodaySteps();
        syncTodayRanking();
    }

    private void refreshTodaySteps() {
        if (binding == null) {
            return;
        }
        binding.tvStepNumber.setText(String.valueOf(stepPrefs.getTodaySteps()));
        binding.progressStep.setMax(stepPrefs.getGoalSteps());
        binding.progressStep.setProgress(stepPrefs.getTodaySteps(), true);
        binding.tvBackAccount.setText(sessionPrefs.getNickName());
    }

    private void syncTodayRanking() {
        if (binding == null || rankRepository == null) {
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
        record.setSteps(stepPrefs.getTodaySteps());
        record.setDate(DateUtil.today());

        rankRepository.syncRanking(record, new RankRepository.SummaryCallback() {
            @Override
            public void onSuccess(@NonNull RankingSummary summary) {
                postRankingResult(requestId, () -> showRankingSummary(summary));
            }

            @Override
            public void onError(@NonNull BmobException error) {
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
        binding.tvRankNumber.setText(R.string.rank_value_placeholder);
        binding.tvRemainOfAbove.setText(R.string.rank_value_placeholder);
        binding.tvFirstStep.setText(R.string.rank_value_placeholder);
        binding.progressHomeRank.setVisibility(View.VISIBLE);
        binding.tvHomeRankStatus.setText(R.string.rank_status_syncing);
        binding.tvHomeRankStatus.setVisibility(View.VISIBLE);
        binding.btnHomeRankRetry.setVisibility(View.GONE);
    }

    private void showRankingSummary(@NonNull RankingSummary summary) {
        NumberFormat numberFormat = NumberFormat.getIntegerInstance(Locale.getDefault());
        binding.tvRankNumber.setText(getString(
                R.string.main_rank_value,
                summary.getRank()
        ));
        binding.tvRemainOfAbove.setText(summary.isFirstPlace()
                ? getString(R.string.main_rank_first_place)
                : getString(
                        R.string.main_steps_value,
                        numberFormat.format(summary.getStepsBehindPrevious())
                ));
        binding.tvFirstStep.setText(getString(
                R.string.main_steps_value,
                numberFormat.format(summary.getFirstPlaceSteps())
        ));
        binding.progressHomeRank.setVisibility(View.GONE);
        binding.tvHomeRankStatus.setVisibility(View.GONE);
        binding.btnHomeRankRetry.setVisibility(View.GONE);
    }

    private void showRankingError(int requestId, int messageRes, boolean retryable) {
        if (binding == null || requestId != rankingRequestId) {
            return;
        }
        binding.tvRankNumber.setText(R.string.rank_value_placeholder);
        binding.tvRemainOfAbove.setText(R.string.rank_value_placeholder);
        binding.tvFirstStep.setText(R.string.rank_value_placeholder);
        binding.progressHomeRank.setVisibility(View.GONE);
        binding.tvHomeRankStatus.setText(messageRes);
        binding.tvHomeRankStatus.setVisibility(View.VISIBLE);
        binding.btnHomeRankRetry.setVisibility(retryable ? View.VISIBLE : View.GONE);
    }

    private void postRankingResult(int requestId, Runnable action) {
        if (binding == null) {
            return;
        }
        View root = binding.getRoot();
        root.post(() -> {
            if (binding != null && requestId == rankingRequestId) {
                action.run();
            }
        });
    }

    @Override
    public void onDestroyView() {
        rankingRequestId++;
        binding = null;
        super.onDestroyView();
    }
}
