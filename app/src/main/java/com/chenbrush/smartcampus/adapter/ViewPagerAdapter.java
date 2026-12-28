package com.chenbrush.smartcampus.adapter;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.chenbrush.smartcampus.fragment.AccountFragment;
import com.chenbrush.smartcampus.fragment.ListFragment;
import com.chenbrush.smartcampus.fragment.MainFragment;

public class ViewPagerAdapter extends FragmentStateAdapter {
    public ViewPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
        super(fragmentActivity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        if (position == 0){
            return new MainFragment();
        } else if (position == 1) {
            return new ListFragment();
        }
        return new AccountFragment();
    }

    @Override
    public int getItemCount() {
        return 3;
    }
}
