package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.lock.StudyLockPreferences;
import com.hicesse.activerepetition.notification.ReminderPreferences;
import com.hicesse.activerepetition.notification.ReminderScheduler;
import com.hicesse.activerepetition.ui.auth.GoogleSignInHelper;
import com.hicesse.activerepetition.widget.DueCardsWidgetProvider;

/**
 * Local Study Lock unlock screen in The Card Catalog style.
 * Blocks access to authenticated screens until the user enters their passcode or signs out.
 */
public class AppLockActivity extends AppCompatActivity {

    private TextView txtHint;
    private TextView txtError;
    private TextInputLayout tilPasscode;
    private TextInputEditText edtPasscode;
    private MaterialButton btnUnlock;

    private String activeUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            goToLogin();
            return;
        }
        activeUid = user.getUid();
        if (!StudyLockPreferences.isEnabled(this, activeUid)) {
            AppLockSessionTracker.markSessionUnlocked();
            finish();
            return;
        }

        setContentView(R.layout.activity_app_lock);

        ScrollView root = findViewById(R.id.rootAppLock);
        WindowInsetsHelper.applyTopBottomInsets(root);
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);
        ViewCompat.setAccessibilityHeading(findViewById(R.id.txtAppLockHeadline), true);

        txtHint = findViewById(R.id.txtAppLockHint);
        txtError = findViewById(R.id.txtAppLockError);
        tilPasscode = findViewById(R.id.tilAppLockPasscode);
        edtPasscode = findViewById(R.id.edtAppLockPasscode);
        btnUnlock = findViewById(R.id.btnAppLockUnlock);
        View btnForgot = findViewById(R.id.btnAppLockForgotSignOut);

        String hint = StudyLockPreferences.getHint(this, activeUid);
        boolean showHint = StudyLockPreferences.shouldShowHintOnLockScreen(this, activeUid);
        if (showHint && !hint.isEmpty()) {
            txtHint.setText(getString(R.string.app_lock_hint_prefix, hint));
            txtHint.setVisibility(View.VISIBLE);
        } else {
            txtHint.setVisibility(View.GONE);
        }

        btnUnlock.setOnClickListener(v -> attemptUnlock());
        edtPasscode.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptUnlock();
                return true;
            }
            return false;
        });

        btnForgot.setOnClickListener(v -> confirmSignOutReset());

        // Pressing Back minimizes the app instead of bypassing the lock screen.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true);
            }
        });
    }

    private void attemptUnlock() {
        txtError.setVisibility(View.GONE);
        tilPasscode.setError(null);

        String candidate = edtPasscode.getText() != null ? edtPasscode.getText().toString() : "";
        if (candidate.isEmpty()) {
            tilPasscode.setError(getString(R.string.study_lock_error_empty));
            return;
        }

        if (StudyLockPreferences.verifyPasscode(this, activeUid, candidate)) {
            AppLockSessionTracker.markSessionUnlocked();
            finish();
        } else {
            txtError.setText(R.string.app_lock_wrong_passcode);
            txtError.setVisibility(View.VISIBLE);
            edtPasscode.setText("");
        }
    }

    private void confirmSignOutReset() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.app_lock_forgot_title)
                .setMessage(R.string.app_lock_forgot_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.app_lock_forgot_confirm, (d, which) -> signOutAndClearLock())
                .show();
    }

    private void signOutAndClearLock() {
        btnUnlock.setEnabled(false);
        StudyLockPreferences.clear(this);
        AppLockSessionTracker.resetSession();
        ReminderPreferences.clearTaskSchedule(this);
        ReminderScheduler.cancel(this);
        DueCardsWidgetProvider.clearAndRefresh(this);
        FirebaseAuth.getInstance().signOut();
        GoogleSignInHelper.clearCredentialState(this, () -> {
            if (!isFinishing() && !isDestroyed()) {
                goToLogin();
            }
        });
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
