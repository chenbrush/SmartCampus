package com.chenbrush.smartcampus;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.chenbrush.smartcampus.adapter.ViewPagerAdapter;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.color.DynamicColors;

import org.jspecify.annotations.Nullable;

/**
 * 登录后的主界面，进入及恢复前台时均检查会话有效性。
 */
public class MainActivity extends AppCompatActivity {

    private SessionPrefs sessionPrefs;
    private boolean redirectingToLogin;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionPrefs = new SessionPrefs(this);
        if (!sessionPrefs.hasValidSession()) {
            redirectToLogin();
            return;
        }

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
                if (position == 2) {
                    navigationView.setSelectedItemId(R.id.nav_account);
                } else if (position == 1) {
                    navigationView.setSelectedItemId(R.id.nav_item);
                } else {
                    navigationView.setSelectedItemId(R.id.nav_home);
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
            } else if (menuItem.getItemId() == R.id.nav_account) {
                viewPager2.setCurrentItem(2, true);
                return true;
            }

            return false;
        });

        ViewCompat.setOnApplyWindowInsetsListener(navigationView, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, 0, 0, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionPrefs != null && !sessionPrefs.hasValidSession()) {
            redirectToLogin();
        }
    }

    private void redirectToLogin() {
        if (redirectingToLogin) {
            return;
        }
        redirectingToLogin = true;
        if (sessionPrefs != null) {
            sessionPrefs.clear();
        }
        startActivity(LoginActivity.createLoginIntent(this));
        finish();
    }
}
