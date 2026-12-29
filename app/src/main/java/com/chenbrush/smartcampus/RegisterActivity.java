package com.chenbrush.smartcampus;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.chenbrush.smartcampus.dao.UserDao;
import com.chenbrush.smartcampus.databinding.ActivityRegisterBinding;
import com.chenbrush.smartcampus.util.AccountValidator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 新用户注册页。
 */
public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private UserDao userDao;
    private ExecutorService databaseExecutor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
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
        prefillDefaultClassName();
        prefillStudentId();
    }

    private void setupActions() {
        binding.toolBar.setNavigationOnClickListener(view -> finish());
        binding.btnRegister.setOnClickListener(view -> submitRegistration());
        binding.tietRegisterConfirmPassword.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitRegistration();
                return true;
            }
            return false;
        });
    }

    private void prefillStudentId() {
        if (getIntent() == null) {
            return;
        }
        String studentId = AccountValidator.normalizeIdentifier(
                getIntent().getStringExtra(LoginActivity.EXTRA_STUDENT_ID)
        );
        if (!studentId.isEmpty() && binding.tietRegisterStudentId.getText() != null
                && binding.tietRegisterStudentId.getText().length() == 0) {
            binding.tietRegisterStudentId.setText(studentId);
            binding.tietRegisterStudentId.setSelection(studentId.length());
        }
    }

    private void prefillDefaultClassName() {
        if (binding.tietRegisterClassName.getText() == null
                || binding.tietRegisterClassName.getText().length() == 0) {
            binding.tietRegisterClassName.setText(R.string.rank_class_fixed_value);
            binding.tietRegisterClassName.setSelection(
                    binding.tietRegisterClassName.length()
            );
        }
    }

    private void submitRegistration() {
        clearErrors();
        String studentId = AccountValidator.normalizeIdentifier(textOf(
                binding.tietRegisterStudentId
        ));
        String nickName = AccountValidator.normalizeProfileText(textOf(
                binding.tietRegisterNickName
        ));
        String className = AccountValidator.normalizeProfileText(textOf(
                binding.tietRegisterClassName
        ));
        String password = textOf(binding.tietRegisterPassword);
        String confirmPassword = textOf(binding.tietRegisterConfirmPassword);

        AccountValidator.ValidationResult validation =
                AccountValidator.validateRegistration(
                        studentId,
                        nickName,
                        className,
                        password,
                        confirmPassword
                );
        if (!validation.isValid()) {
            showValidationError(validation);
            return;
        }

        hideKeyboard();
        setLoading(true);
        databaseExecutor.execute(() -> {
            try {
                UserDao.RegistrationResult result = userDao.register(
                        studentId,
                        nickName,
                        className,
                        password
                );
                runOnUiThread(() -> handleRegistrationResult(studentId, result));
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (binding == null || isFinishing() || isDestroyed()) {
                        return;
                    }
                    setLoading(false);
                    Snackbar.make(
                            binding.getRoot(),
                            R.string.register_failed,
                            Snackbar.LENGTH_LONG
                    ).show();
                });
            }
        });
    }

    private void handleRegistrationResult(
            String studentId,
            UserDao.RegistrationResult result
    ) {
        if (binding == null || isFinishing() || isDestroyed()) {
            return;
        }
        if (result == UserDao.RegistrationResult.DUPLICATE_STUDENT_ID) {
            setLoading(false);
            binding.tilRegisterStudentId.setError(getString(
                    R.string.error_student_id_registered
            ));
            binding.tilRegisterPassword.setError(null);
            binding.tilRegisterConfirmPassword.setError(null);
            binding.tietRegisterPassword.setText("");
            binding.tietRegisterConfirmPassword.setText("");
            binding.tietRegisterStudentId.requestFocus();
            return;
        }

        Intent data = new Intent();
        data.putExtra(LoginActivity.EXTRA_STUDENT_ID, studentId);
        setResult(RESULT_OK, data);
        finish();
    }

    private void showValidationError(AccountValidator.ValidationResult validation) {
        AccountValidator.Field field = validation.getField();
        AccountValidator.Reason reason = validation.getReason();
        TextInputLayout targetLayout = null;
        android.widget.EditText targetInput = null;

        if (field == AccountValidator.Field.STUDENT_ID) {
            targetLayout = binding.tilRegisterStudentId;
            targetInput = binding.tietRegisterStudentId;
        } else if (field == AccountValidator.Field.NICK_NAME) {
            targetLayout = binding.tilRegisterNickName;
            targetInput = binding.tietRegisterNickName;
        } else if (field == AccountValidator.Field.CLASS_NAME) {
            targetLayout = binding.tilRegisterClassName;
            targetInput = binding.tietRegisterClassName;
        } else if (field == AccountValidator.Field.PASSWORD) {
            targetLayout = binding.tilRegisterPassword;
            targetInput = binding.tietRegisterPassword;
        } else if (field == AccountValidator.Field.CONFIRM_PASSWORD) {
            targetLayout = binding.tilRegisterConfirmPassword;
            targetInput = binding.tietRegisterConfirmPassword;
        }

        if (targetLayout == null || targetInput == null) {
            return;
        }
        targetLayout.setError(getString(errorMessageRes(reason)));
        targetInput.requestFocus();
    }

    private int errorMessageRes(AccountValidator.Reason reason) {
        if (reason == AccountValidator.Reason.STUDENT_ID_EMPTY) {
            return R.string.error_student_id_required;
        }
        if (reason == AccountValidator.Reason.STUDENT_ID_INVALID) {
            return R.string.error_student_id_format;
        }
        if (reason == AccountValidator.Reason.NICK_NAME_EMPTY) {
            return R.string.error_nickname_required;
        }
        if (reason == AccountValidator.Reason.NICK_NAME_TOO_LONG) {
            return R.string.error_nickname_too_long;
        }
        if (reason == AccountValidator.Reason.CLASS_NAME_EMPTY) {
            return R.string.error_class_name_required;
        }
        if (reason == AccountValidator.Reason.CLASS_NAME_TOO_LONG) {
            return R.string.error_class_name_too_long;
        }
        if (reason == AccountValidator.Reason.PASSWORD_EMPTY) {
            return R.string.error_password_required;
        }
        if (reason == AccountValidator.Reason.PASSWORD_TOO_SHORT
                || reason == AccountValidator.Reason.PASSWORD_TOO_LONG) {
            return R.string.error_password_length;
        }
        if (reason == AccountValidator.Reason.CONFIRM_PASSWORD_EMPTY) {
            return R.string.error_confirm_password_required;
        }
        return R.string.error_password_mismatch;
    }

    private void clearErrors() {
        binding.tilRegisterStudentId.setError(null);
        binding.tilRegisterNickName.setError(null);
        binding.tilRegisterClassName.setError(null);
        binding.tilRegisterPassword.setError(null);
        binding.tilRegisterConfirmPassword.setError(null);
    }

    private void setLoading(boolean loading) {
        binding.tilRegisterStudentId.setEnabled(!loading);
        binding.tilRegisterNickName.setEnabled(!loading);
        binding.tilRegisterClassName.setEnabled(!loading);
        binding.tilRegisterPassword.setEnabled(!loading);
        binding.tilRegisterConfirmPassword.setEnabled(!loading);
        binding.btnRegister.setEnabled(!loading);
        binding.progressRegister.setVisibility(loading ? View.VISIBLE : View.GONE);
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

    private static String textOf(android.widget.EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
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
