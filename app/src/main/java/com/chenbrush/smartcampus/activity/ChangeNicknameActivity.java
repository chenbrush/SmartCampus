package com.chenbrush.smartcampus.activity;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.chenbrush.smartcampus.LoginActivity;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.dao.UserDao;
import com.chenbrush.smartcampus.databinding.ActivityChangeNicknameBinding;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.util.AccountValidator;
import com.google.android.material.snackbar.Snackbar;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 修改当前登录用户的昵称，学号与密码保持不变。
 */
public final class ChangeNicknameActivity extends AppCompatActivity {

    private ActivityChangeNicknameBinding binding;
    private SessionPrefs sessionPrefs;
    private UserDao userDao;
    private ExecutorService databaseExecutor;

    @NonNull
    public static Intent createIntent(@NonNull Context context) {
        return new Intent(context, ChangeNicknameActivity.class);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionPrefs = new SessionPrefs(this);
        if (!sessionPrefs.hasValidSession()) {
            redirectToLogin();
            return;
        }

        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityChangeNicknameBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });

        userDao = new UserDao(this);
        databaseExecutor = Executors.newSingleThreadExecutor();
        binding.etChangeNickname.setText(sessionPrefs.getNickName());
        binding.etChangeNickname.setSelection(binding.etChangeNickname.length());
        binding.toolBar.setNavigationOnClickListener(view -> finish());
        binding.btnSaveNickname.setOnClickListener(view -> submitNickname());
        binding.etChangeNickname.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitNickname();
                return true;
            }
            return false;
        });
    }

    private void submitNickname() {
        binding.tilChangeNickname.setError(null);
        String newNickName = AccountValidator.normalizeProfileText(textOf());
        AccountValidator.ValidationResult validation =
                AccountValidator.validateNickName(newNickName);
        if (!validation.isValid()) {
            binding.tilChangeNickname.setError(getString(
                    errorMessageRes(validation.getReason())
            ));
            binding.etChangeNickname.requestFocus();
            return;
        }
        if (newNickName.equals(sessionPrefs.getNickName())) {
            binding.tilChangeNickname.setError(getString(
                    R.string.account_change_nickname_unchanged
            ));
            binding.etChangeNickname.requestFocus();
            return;
        }

        String studentId = sessionPrefs.getStudentId();
        hideKeyboard();
        setLoading(true);
        databaseExecutor.execute(() -> {
            try {
                UserDao.NicknameUpdateResult result =
                        userDao.updateNickname(studentId, newNickName);
                if (result == UserDao.NicknameUpdateResult.SUCCESS) {
                    sessionPrefs.updateNickName(newNickName);
                } else {
                    sessionPrefs.clear();
                }
                runOnUiThread(() -> handleUpdateResult(result));
            } catch (RuntimeException error) {
                runOnUiThread(this::showUpdateFailure);
            }
        });
    }

    private void handleUpdateResult(@NonNull UserDao.NicknameUpdateResult result) {
        if (result == UserDao.NicknameUpdateResult.USER_NOT_FOUND) {
            redirectToLogin();
            return;
        }
        if (binding == null || isFinishing() || isDestroyed()) {
            return;
        }
        Toast.makeText(this, R.string.account_change_nickname_success, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showUpdateFailure() {
        if (binding == null || isFinishing() || isDestroyed()) {
            return;
        }
        setLoading(false);
        Snackbar.make(
                binding.getRoot(),
                R.string.account_change_nickname_failed,
                Snackbar.LENGTH_LONG
        ).show();
    }

    private int errorMessageRes(AccountValidator.Reason reason) {
        if (reason == AccountValidator.Reason.NICK_NAME_TOO_LONG) {
            return R.string.error_nickname_too_long;
        }
        return R.string.error_nickname_required;
    }

    private void setLoading(boolean loading) {
        binding.tilChangeNickname.setEnabled(!loading);
        binding.btnSaveNickname.setEnabled(!loading);
        binding.progressChangeNickname.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void hideKeyboard() {
        View focusedView = getCurrentFocus();
        if (focusedView == null) {
            return;
        }
        InputMethodManager manager = getSystemService(InputMethodManager.class);
        if (manager != null) {
            manager.hideSoftInputFromWindow(focusedView.getWindowToken(), 0);
        }
        focusedView.clearFocus();
    }

    private String textOf() {
        return binding.etChangeNickname.getText() == null
                ? ""
                : binding.etChangeNickname.getText().toString();
    }

    private void redirectToLogin() {
        if (sessionPrefs != null) {
            sessionPrefs.clear();
        }
        startActivity(LoginActivity.createLoginIntent(this));
        finish();
    }

    @Override
    protected void onDestroy() {
        if (databaseExecutor != null) {
            databaseExecutor.shutdownNow();
        }
        binding = null;
        super.onDestroy();
    }
}
