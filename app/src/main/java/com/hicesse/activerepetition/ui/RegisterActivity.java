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
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;

public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirestoreRepository repo;
    private ScrollView rootScroll;
    private TextInputLayout tilDisplayName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private EditText edtDisplayName;
    private EditText edtEmail;
    private EditText edtPassword;
    private TextView txtError;
    private Button btnRegister;
    private Button btnBackLogin;
    private ProgressBar progress;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                        | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        setContentView(R.layout.activity_register);

        rootScroll = findViewById(R.id.rootRegister);
        WindowInsetsHelper.applyTopBottomInsets(rootScroll);
        WindowInsetsHelper.setStatusBarColor(this, R.color.ar_bg);
        applySystemBarsAndImeInsets(rootScroll);

        ViewCompat.setAccessibilityHeading(findViewById(R.id.txtRegisterHeadline), true);

        auth = FirebaseAuth.getInstance();
        repo = new FirestoreRepository();

        tilDisplayName = findViewById(R.id.tilRegDisplayName);
        tilEmail = findViewById(R.id.tilRegEmail);
        tilPassword = findViewById(R.id.tilRegPassword);
        edtDisplayName = findViewById(R.id.edtDisplayName);
        edtEmail = findViewById(R.id.edtRegEmail);
        edtPassword = findViewById(R.id.edtRegPassword);
        txtError = findViewById(R.id.txtRegisterError);
        btnRegister = findViewById(R.id.btnRegister);
        btnBackLogin = findViewById(R.id.btnBackLogin);
        progress = findViewById(R.id.progressRegister);

        attachClearErrorWatcher(edtDisplayName, tilDisplayName);
        attachClearErrorWatcher(edtEmail, tilEmail);
        attachClearErrorWatcher(edtPassword, tilPassword);

        edtPassword.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || isEnter) {
                attemptRegister();
                return true;
            }
            return false;
        });

        btnRegister.setOnClickListener(v -> attemptRegister());
        btnBackLogin.setOnClickListener(v -> {
            if (isLoading) return;
            finish();
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (isLoading) return true;
        finish();
        return true;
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

    private void attemptRegister() {
        if (isLoading) return;

        String displayName = edtDisplayName.getText() != null
                ? edtDisplayName.getText().toString().trim() : "";
        String email = edtEmail.getText() != null ? edtEmail.getText().toString().trim() : "";
        String password = edtPassword.getText() != null ? edtPassword.getText().toString() : "";

        txtError.setVisibility(View.GONE);
        clearFieldError(tilDisplayName);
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
        } else if (password.length() < 6) {
            tilPassword.setError("Password must be at least 6 characters.");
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
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (isFinishing() || isDestroyed()) return;
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        setLoading(false);
                        showError("Registration succeeded but user session is missing.");
                        return;
                    }
                    if (!displayName.isEmpty()) {
                        UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                                .setDisplayName(displayName)
                                .build();
                        user.updateProfile(profileUpdate);
                    }
                    repo.createUserProfile(user.getUid(), email, displayName, new FirestoreRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void data) {
                            if (isFinishing() || isDestroyed()) return;
                            setLoading(false);
                            goToDashboard();
                        }

                        @Override
                        public void onError(String errorMessage) {
                            if (isFinishing() || isDestroyed()) return;
                            // User is created in Auth; proceed to dashboard even if offline
                            setLoading(false);
                            goToDashboard();
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    showError(mapRegisterError(e));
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
        tilDisplayName.setEnabled(!loading);
        tilEmail.setEnabled(!loading);
        tilPassword.setEnabled(!loading);
        edtDisplayName.setEnabled(!loading);
        edtEmail.setEnabled(!loading);
        edtPassword.setEnabled(!loading);
        btnRegister.setEnabled(!loading);
        btnBackLogin.setEnabled(!loading);
        btnRegister.setText(loading ? "Creating account..." : "Create account");
        btnRegister.setAlpha(loading ? 0.82f : 1.0f);
        btnBackLogin.setAlpha(loading ? 0.5f : 1.0f);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showError(String msg) {
        txtError.setVisibility(View.VISIBLE);
        txtError.setText(msg);
        scrollViewIntoView(findViewById(R.id.cardRegisterForm));
    }

    public static String mapRegisterError(Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "You appear to be offline. Check your connection and try again.";
        }
        if (e instanceof FirebaseTooManyRequestsException) {
            return "Too many attempts. Please wait a moment and try again.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "An account with this email already exists. Try signing in instead.";
        }
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "Password is too weak. Use at least 6 characters.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Please enter a valid email address.";
        }
        return e != null && e.getMessage() != null ? e.getMessage() : "Registration failed.";
    }
}
