package com.chenbrush.smartcampus.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.chenbrush.smartcampus.DormitorySensorActivity;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.ServiceListsActivity;
import com.chenbrush.smartcampus.SportActivity;
import com.chenbrush.smartcampus.adapter.SegmentedListAdapter;
import com.chenbrush.smartcampus.databinding.FragmentListBinding;

import java.util.Arrays;
import java.util.List;

public class ListFragment extends Fragment {

    private static final long ITEM_ID_SPORT_SERVICE = 1L;
    private static final long ITEM_ID_DORM_MONITORING = 2L;

    private final SegmentedListAdapter listAdapter = new SegmentedListAdapter();
    @Nullable
    private FragmentListBinding binding;

    @Override
    public View onCreateView(
        @NonNull LayoutInflater inflater,
        @Nullable ViewGroup container,
        @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(
        @NonNull View view,
        @Nullable Bundle savedInstanceState
    ) {
        super.onViewCreated(view, savedInstanceState);
        if (binding != null) {
            binding.rvList.setAdapter(listAdapter);
            ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }
        listAdapter.setOnItemCountChangedListener(this::updateEmptyState);
        updateEmptyState(listAdapter.getItemCount());
        addDefaultEntriesIfNeeded();

        listAdapter.setOnItemClickListener((item, position) -> {
            if (position == 0) {
                startActivity(new Intent(requireContext(), SportActivity.class));
            } else if (position == 1) {
                startActivity(new Intent(requireContext(), DormitorySensorActivity.class));
            } else if (position == 2) {
                startActivity(new Intent(requireContext(), ServiceListsActivity.class));
            }
        });
    }

    public void submitItems(@Nullable List<SegmentedListAdapter.Item> items) {
        listAdapter.submitItems(items);
    }

    private void addDefaultEntriesIfNeeded() {
        if (listAdapter.getItemCount() != 0) {
            return;
        }
        listAdapter.submitItems(Arrays.asList(
            new SegmentedListAdapter.Item(
                ITEM_ID_SPORT_SERVICE,
                getString(com.chenbrush.smartcampus.R.string.list_sport_service),
                null,
                com.chenbrush.smartcampus.R.drawable.ic_sport_service_24,
                0
            ),
            new SegmentedListAdapter.Item(
                ITEM_ID_DORM_MONITORING,
                getString(com.chenbrush.smartcampus.R.string.list_dorm_monitoring),
                null,
                com.chenbrush.smartcampus.R.drawable.ic_dorm_monitoring_24,
                0
            ),
            new SegmentedListAdapter.Item(
                3L,
                getString(R.string.campus_service_guide),
                getString(R.string.campus_service_guide_info),
                R.drawable.help_clinic_24px,
                0

            )
        ));
    }

    @Override
    public void onDestroyView() {
        listAdapter.setOnItemCountChangedListener(null);
        if (binding != null) {
            binding.rvList.setAdapter(null);
        }
        binding = null;
        super.onDestroyView();
    }

    private void updateEmptyState(int itemCount) {
        if (binding == null) {
            return;
        }
        boolean isEmpty = itemCount == 0;
        binding.tvListEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvList.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }
}
