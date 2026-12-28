package com.chenbrush.smartcampus;

import android.os.Bundle;
import android.view.MenuItem;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.chenbrush.smartcampus.adapter.ViewPagerAdapter;
import com.chenbrush.smartcampus.databinding.ActivityMainBinding;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.navigation.NavigationBarView;

import org.jspecify.annotations.Nullable;

public class MainActivity extends AppCompatActivity {

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        getWindow().setNavigationBarContrastEnforced(false);
        DynamicColors.applyToActivitiesIfAvailable(getApplication());
        setContentView(R.layout.activity_main);

        BottomNavigationView navigationView = findViewById(R.id.navigation);
        ViewPager2 viewPager2 = findViewById(R.id.view);

        viewPager2.setAdapter(new ViewPagerAdapter(this));

        viewPager2.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                switch (position){
                    case 2:
                        navigationView.setSelectedItemId(R.id.nav_account);
                        break;

                    case 1:
                        navigationView.setSelectedItemId(R.id.nav_item);
                        break;

                    default:
                        navigationView.setSelectedItemId(R.id.nav_home);
                        break;
                }
            }
        });

        navigationView.setOnItemSelectedListener(menuItem -> {
            if (menuItem.getItemId() == R.id.nav_home) {
                viewPager2.setCurrentItem(0, true);
                return true;
            } else if (menuItem.getItemId() == R.id.nav_item) {
                viewPager2.setCurrentItem(1, true);
                return true;
            }else if (menuItem.getItemId() == R.id.nav_account) {
                viewPager2.setCurrentItem(2, true);
                return true;
            }

            return false;
        });

        ViewCompat.setOnApplyWindowInsetsListener(navigationView, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, systemBars.bottom);
            return insets;
        });

    }
}
