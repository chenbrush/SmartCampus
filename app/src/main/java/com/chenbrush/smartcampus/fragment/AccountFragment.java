package com.chenbrush.smartcampus.fragment;

import android.os.Bundle;
import android.text.TextUtils;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.chenbrush.smartcampus.LoginActivity;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.adapter.SegmentedListAdapter;
import com.chenbrush.smartcampus.databinding.FragmentAccountBinding;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * A simple {@link Fragment} subclass.
 * Use the {@link AccountFragment#newInstance} factory method to
 * create an instance of this fragment.
 */
public class AccountFragment extends Fragment {

    private static final long ITEM_ID_CHANGE_NAME = 1L;
    private static final long ITEM_ID_CHANGE_STUDENT_ID = 2L;
    private static final long ITEM_ID_LOGOUT = 3L;

    // TODO: Rename parameter arguments, choose names that match
    // the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
    private static final String ARG_PARAM1 = "param1";
    private static final String ARG_PARAM2 = "param2";

    // TODO: Rename and change types of parameters
    private String mParam1;
    private String mParam2;

    private final SegmentedListAdapter listAdapter = new SegmentedListAdapter();

    @Nullable
    private FragmentAccountBinding binding;
    private SessionPrefs sessionPrefs;

    public AccountFragment() {
        // Required empty public constructor
    }

    /**
     * Use this factory method to create a new instance of
     * this fragment using the provided parameters.
     *
     * @param param1 Parameter 1.
     * @param param2 Parameter 2.
     * @return A new instance of fragment AccountFragment.
     */
    // TODO: Rename and change types and number of parameters
    public static AccountFragment newInstance(String param1, String param2) {
        AccountFragment fragment = new AccountFragment();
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
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        binding = FragmentAccountBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionPrefs = new SessionPrefs(requireContext());
        if (binding != null) {
            binding.rvList.setAdapter(listAdapter);

            ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                // 底部系统栏由外层 BottomNavigationView 预留，页面本身不再重复留白。
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
                return insets;
            });
        }
        addDefaultEntriesIfNeeded();
        listAdapter.setOnItemClickListener((item, position) -> {
            if (item.getId() == ITEM_ID_LOGOUT) {
                showLogoutConfirmation();
            }
        });
        refreshAccountSummary();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshAccountSummary();
    }

    private void refreshAccountSummary() {
        if (binding == null || sessionPrefs == null) {
            return;
        }
        String nickName = sessionPrefs.getNickName();
        if (TextUtils.isEmpty(nickName)) {
            nickName = getString(R.string.account_unknown_user);
        }
        binding.accountStudentName.setText(nickName);
        binding.accountStudentId.setText(getString(
                R.string.account_identity_summary,
                sessionPrefs.getStudentId(),
                sessionPrefs.getClassName()
        ));
    }

    private void showLogoutConfirmation() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.account_logout_confirm_title)
                .setMessage(R.string.account_logout_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.account_logout, (dialog, which) -> logout())
                .show();
    }

    private void logout() {
        sessionPrefs.clear();
        startActivity(LoginActivity.createLoginIntent(requireContext()));
        requireActivity().finish();
    }

    private void addDefaultEntriesIfNeeded() {
        if (listAdapter.getItemCount() != 0) {
            return;
        }
        listAdapter.submitItems(Arrays.asList(
                new SegmentedListAdapter.Item(
                        ITEM_ID_CHANGE_NAME,
                        getString(R.string.account_change_name),
                        null,
                        0,
                        0
                ),
                new SegmentedListAdapter.Item(
                        ITEM_ID_CHANGE_STUDENT_ID,
                        getString(R.string.account_change_student_id),
                        null,
                        0,
                        0
                ),
                new SegmentedListAdapter.Item(
                        ITEM_ID_LOGOUT,
                        getString(R.string.account_logout),
                        null,
                        0,
                        0
                )
        ));
    }

    @Override
    public void onDestroyView() {
        if (binding != null) {
            binding.rvList.setAdapter(null);
        }
        binding = null;
        super.onDestroyView();
    }
}
