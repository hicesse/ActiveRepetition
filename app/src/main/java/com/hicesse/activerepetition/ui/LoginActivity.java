package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.hicesse.activerepetition.R;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private ScrollView rootScroll;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private EditText edtEmail;
    private EditText edtPassword;
    private TextView txtError;
    private Button btnLogin;
    private Button btnGoRegister;
    private ProgressBar progress;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            goToDashboard();
            return;
        }

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                        | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        setContentView(R.layout.activity_login);

        rootScroll = findViewById(R.id.rootLogin);
        WindowInsetsHelper.applyTopBottomInsets(rootScroll);
        WindowInsetsHelper.setStatusBarColor(this, R.color.ar_bg);
        applySystemBarsAndImeInsets(rootScroll);

        ViewCompat.setAccessibilityHeading(findViewById(R.id.txtLoginHeadline), true);

        tilEmail = findViewById(R.id.tilLoginEmail);
        tilPassword = findViewById(R.id.tilLoginPassword);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        txtError = findViewById(R.id.txtLoginError);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoRegister = findViewById(R.id.btnGoRegister);
        progress = findViewById(R.id.progressLogin);

        attachClearErrorWatcher(edtEmail, tilEmail);
        attachClearErrorWatcher(edtPassword, tilPassword);

        edtPassword.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || isEnter) {
                attemptLogin();
                return true;
            }
            return false;
        });

        btnLogin.setOnClickListener(v -> attemptLogin());
        btnGoRegister.setOnClickListener(v -> {
            if (isLoading) return;
            startActivity(new Intent(this, RegisterActivity.class));
        });
    }

    private void applySystemBarsAndImeInsets(View view) {
        final int baseLeft = view.getPaddingLeft();
        final int baseTop = view.getPaddingTop();
        final int baseRight = view.getPaddingRight();
        final int baseBottom = view.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets combined = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(
                    baseLeft + combined.left,
                    baseTop + combined.top,
                    baseRight + combined.right,
                    baseBottom + combined.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    private void attachClearErrorWatcher(EditText editText, TextInputLayout til) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (til.getError() != null) {
                    til.setError(null);
                    til.setErrorEnabled(false);
                }
                if (txtError.getVisibility() == View.VISIBLE) {
                    txtError.setVisibility(View.GONE);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void attemptLogin() {
        if (isLoading) return;

        String email = edtEmail.getText() != null ? edtEmail.getText().toString().trim() : "";
        String password = edtPassword.getText() != null ? edtPassword.getText().toString() : "";

        txtError.setVisibility(View.GONE);
        clearFieldError(tilEmail);
        clearFieldError(tilPassword);

        View firstInvalid = null;
        View firstInvalidContainer = null;

        if (email.isEmpty()) {
            tilEmail.setError("Email address is required.");
            firstInvalid = edtEmail;
            firstInvalidContainer = tilEmail;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Please enter a valid email address.");
            firstInvalid = edtEmail;
            firstInvalidContainer = tilEmail;
        }

        if (password.isEmpty()) {
            tilPassword.setError("Password is required.");
            if (firstInvalid == null) {
                firstInvalid = edtPassword;
                firstInvalidContainer = tilPassword;
            }
        }

        if (firstInvalid != null) {
            firstInvalid.requestFocus();
            scrollViewIntoView(firstInvalidContainer);
            return;
        }

        hideKeyboard();
        setLoading(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    goToDashboard();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    showError(mapAuthError(e));
                });
    }

    private void clearFieldError(TextInputLayout til) {
        til.setError(null);
        til.setErrorEnabled(false);
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) {
            focus = rootScroll;
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && focus != null) {
            imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    private void scrollViewIntoView(View target) {
        if (rootScroll == null || target == null) return;
        rootScroll.post(() -> {
            Rect rect = new Rect(0, 0, target.getWidth(), target.getHeight());
            rootScroll.offsetDescendantRectToMyCoords(target, rect);
            rootScroll.smoothScrollTo(0, Math.max(0, rect.top - 48));
        });
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        tilEmail.setEnabled(!loading);
        tilPassword.setEnabled(!loading);
        edtEmail.setEnabled(!loading);
        edtPassword.setEnabled(!loading);
        btnLogin.setEnabled(!loading);
        btnGoRegister.setEnabled(!loading);
        btnLogin.setText(loading ? "Signing in..." : "Sign in");
        btnLogin.setAlpha(loading ? 0.82f : 1.0f);
        btnGoRegister.setAlpha(loading ? 0.5f : 1.0f);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showError(String msg) {
        txtError.setVisibility(View.VISIBLE);
        txtError.setText(msg);
        scrollViewIntoView(findViewById(R.id.cardLoginForm));
    }

    public static String mapAuthError(Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "You appear to be offline. Check your connection and try again.";
        }
        if (e instanceof FirebaseTooManyRequestsException) {
            return "Too many sign-in attempts. Please wait a moment and try again.";
        }
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Invalid email or password.";
        }
        return e != null && e.getMessage() != null ? e.getMessage() : "Authentication failed.";
    }
}
