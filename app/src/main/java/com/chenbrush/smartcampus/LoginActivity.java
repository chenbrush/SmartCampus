package com.chenbrush.smartcampus;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.chenbrush.smartcampus.dao.UserDao;
import com.chenbrush.smartcampus.databinding.ActivityLoginBinding;
import com.chenbrush.smartcampus.model.User;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.chenbrush.smartcampus.util.AccountValidator;
import com.google.android.material.snackbar.Snackbar;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 登录页，同时负责启动时的自动登录分流。
 */
public class LoginActivity extends AppCompatActivity {

    public static final String EXTRA_STUDENT_ID = "com.chenbrush.smartcampus.extra.STUDENT_ID";

    private ActivityLoginBinding binding;
    private SessionPrefs sessionPrefs;
    private UserDao userDao;
    private ExecutorService databaseExecutor;
    private ActivityResultLauncher<Intent> registerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());

        sessionPrefs = new SessionPrefs(this);
        if (sessionPrefs.hasValidSession()) {
            openMain();
            return;
        }
        if (sessionPrefs.hasStoredSessionData()) {
            sessionPrefs.clear();
        }

        registerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() != RESULT_OK
                            || result.getData() == null
                            || binding == null) {
                        return;
                    }
                    String studentId = AccountValidator.normalizeIdentifier(
                            result.getData().getStringExtra(EXTRA_STUDENT_ID)
                    );
                    if (!studentId.isEmpty()) {
                        binding.tietLoginAccount.setText(studentId);
                        binding.tietLoginAccount.setSelection(studentId.length());
                    }
                    binding.tietLoginPassword.setText("");
                    binding.tilLoginPassword.setError(null);
                    binding.tietLoginPassword.requestFocus();
                    showMessage(getString(R.string.login_register_success));
                }
        );

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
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
        setupActions();
    }

    private void setupActions() {
        binding.btnLogin.setOnClickListener(view -> submitLogin());
        binding.btnRegister.setOnClickListener(view -> openRegister());
        binding.tietLoginPassword.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitLogin();
                return true;
            }
            return false;
        });
    }

    private void submitLogin() {
        clearLoginErrors();
        String studentId = AccountValidator.normalizeIdentifier(textOfAccount());
        String password = textOfPassword();
        AccountValidator.ValidationResult validation =
                AccountValidator.validateLogin(studentId, password);
        if (!validation.isValid()) {
            showValidationError(validation);
            return;
        }

        setLoading(true);
        databaseExecutor.execute(() -> {
            try {
                User user = userDao.login(studentId, password);
                runOnUiThread(() -> handleLoginResult(user));
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (binding == null || isFinishing() || isDestroyed()) {
                        return;
                    }
                    setLoading(false);
                    showMessage(getString(R.string.login_failed));
                });
            }
        });
    }

    private void handleLoginResult(User user) {
        if (binding == null || isFinishing() || isDestroyed()) {
            return;
        }
        setLoading(false);
        if (user == null) {
            binding.tietLoginPassword.setText("");
            binding.tilLoginPassword.setError(getString(R.string.login_invalid_credentials));
            binding.tietLoginPassword.requestFocus();
            return;
        }

        sessionPrefs.saveSession(
                user.getStudentId(),
                user.getNickName(),
                user.getClassName(),
                System.currentTimeMillis() + SessionPrefs.SESSION_DURATION_MILLIS
        );
        openMain();
    }

    private void openRegister() {
        Intent intent = new Intent(this, RegisterActivity.class);
        String studentId = AccountValidator.normalizeIdentifier(textOfAccount());
        if (!studentId.isEmpty()) {
            intent.putExtra(EXTRA_STUDENT_ID, studentId);
        }
        registerLauncher.launch(intent);
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    public static Intent createLoginIntent(Context context) {
        return new Intent(context, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    private void showValidationError(AccountValidator.ValidationResult validation) {
        AccountValidator.Field field = validation.getField();
        AccountValidator.Reason reason = validation.getReason();
        if (field == AccountValidator.Field.STUDENT_ID) {
            binding.tilLoginAccount.setError(getString(
                    reason == AccountValidator.Reason.STUDENT_ID_EMPTY
                            ? R.string.error_student_id_required
                            : R.string.error_student_id_format
            ));
            binding.tietLoginAccount.requestFocus();
        } else if (field == AccountValidator.Field.PASSWORD) {
            binding.tilLoginPassword.setError(getString(R.string.error_password_required));
            binding.tietLoginPassword.requestFocus();
        }
    }

    private void clearLoginErrors() {
        binding.tilLoginAccount.setError(null);
        binding.tilLoginPassword.setError(null);
    }

    private void setLoading(boolean loading) {
        binding.tilLoginAccount.setEnabled(!loading);
        binding.tilLoginPassword.setEnabled(!loading);
        binding.btnLogin.setEnabled(!loading);
        binding.btnRegister.setEnabled(!loading);
        binding.progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private String textOfAccount() {
        return binding.tietLoginAccount.getText() == null
                ? ""
                : binding.tietLoginAccount.getText().toString();
    }

    private String textOfPassword() {
        return binding.tietLoginPassword.getText() == null
                ? ""
                : binding.tietLoginPassword.getText().toString();
    }

    private void showMessage(String message) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        }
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
