package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.ui.auth.GoogleSignInHelper;
import com.hicesse.activerepetition.ui.onboarding.OnboardingPreferences;
import com.hicesse.activerepetition.update.AppUpdateChecker;

/**
 * Google-only (@gmail.com) sign-in screen in The Card Catalog style.
 */
public class LoginActivity extends AppCompatActivity {

    private ScrollView rootScroll;
    private LinearLayout bannerOffline;
    private TextView txtError;
    private MaterialButton btnContinueGoogle;
    private LinearLayout layoutLoading;

    private boolean isLoading = false;
    private boolean isOffline = false;
    @Nullable
    private CancellationSignal activeCancellationSignal;

    @Nullable
    private ConnectivityManager connectivityManager;
    @Nullable
    private ConnectivityManager.NetworkCallback networkCallback;
    private final AppUpdateChecker appUpdateChecker = new AppUpdateChecker();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            goToDashboard();
            return;
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }

        setContentView(R.layout.activity_login);

        rootScroll = findViewById(R.id.rootLogin);
        final int padL = rootScroll.getPaddingLeft();
        final int padT = rootScroll.getPaddingTop();
        final int padR = rootScroll.getPaddingRight();
        final int padB = rootScroll.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(rootScroll, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(padL + sys.left, padT + sys.top, padR + sys.right, padB + sys.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(rootScroll);

        ViewCompat.setAccessibilityHeading(findViewById(R.id.txtLoginHeadline), true);

        bannerOffline = findViewById(R.id.bannerAuthOffline);
        txtError = findViewById(R.id.txtLoginError);
        btnContinueGoogle = findViewById(R.id.btnContinueWithGoogle);
        layoutLoading = findViewById(R.id.layoutAuthLoading);

        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);

        TactileFeedback.attachPressSpring(btnContinueGoogle);
        btnContinueGoogle.setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            startGoogleSignIn();
        });
        updateConnectivityUi(isOnline());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isLoading && FirebaseAuth.getInstance().getCurrentUser() != null) {
            goToDashboard();
            return;
        }
        updateConnectivityUi(isOnline());
        registerNetworkObserver();
        appUpdateChecker.checkForUpdates(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterNetworkObserver();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        appUpdateChecker.dismiss();
        if (activeCancellationSignal != null && !activeCancellationSignal.isCanceled()) {
            activeCancellationSignal.cancel();
        }
        activeCancellationSignal = null;
    }

    private void registerNetworkObserver() {
        if (connectivityManager == null || networkCallback != null) return;
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        updateConnectivityUi(true);
                    }
                });
            }

            @Override
            public void onLost(@NonNull Network network) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        updateConnectivityUi(isOnline());
                    }
                });
            }

            @Override
            public void onCapabilitiesChanged(
                    @NonNull Network network,
                    @NonNull NetworkCapabilities capabilities
            ) {
                boolean hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        updateConnectivityUi(hasInternet);
                    }
                });
            }
        };
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
        } catch (Exception ignored) {
            networkCallback = null;
        }
    }

    private void unregisterNetworkObserver() {
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
                // Already unregistered
            }
            networkCallback = null;
        }
    }

    private boolean isOnline() {
        if (connectivityManager == null) return true;
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) return false;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void updateConnectivityUi(boolean online) {
        isOffline = !online;
        if (bannerOffline != null) {
            bannerOffline.setVisibility(isOffline ? View.VISIBLE : View.GONE);
        }
        if (isOffline && !isLoading && txtError != null) {
            txtError.setVisibility(View.GONE);
        }
        syncButtonState();
    }

    private void startGoogleSignIn() {
        if (isLoading) return;
        if (!isOnline()) {
            updateConnectivityUi(false);
            return;
        }

        txtError.setVisibility(View.GONE);
        setLoading(true);

        activeCancellationSignal = new CancellationSignal();
        String serverClientId = getString(R.string.default_web_client_id);

        GoogleSignInHelper.signIn(this, serverClientId, activeCancellationSignal, new GoogleSignInHelper.Callback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user, boolean isNewUser) {
                if (isFinishing() || isDestroyed()) return;
                if (isNewUser) {
                    OnboardingPreferences.markPending(LoginActivity.this, user.getUid());
                    String email = user.getEmail() != null ? user.getEmail() : "";
                    new FirestoreRepository().createUserProfile(
                            user.getUid(),
                            email,
                            user.getDisplayName(),
                            new FirestoreRepository.Callback<Void>() {
                                @Override
                                public void onSuccess(Void data) {
                                    if (isFinishing() || isDestroyed()) return;
                                    setLoading(false);
                                    goToDashboard();
                                }

                                @Override
                                public void onError(String errorMessage) {
                                    if (isFinishing() || isDestroyed()) return;
                                    setLoading(false);
                                    goToDashboard();
                                }
                            }
                    );
                } else {
                    setLoading(false);
                    goToDashboard();
                }
            }

            @Override
            public void onRejectedNonGmail(@Nullable String email) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                showError(getString(R.string.auth_error_gmail_only));
            }

            @Override
            public void onCancelled() {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
            }

            @Override
            public void onError(@NonNull String message) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                if (!isOnline()) {
                    updateConnectivityUi(false);
                } else {
                    showError(message);
                }
            }
        });
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        layoutLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnContinueGoogle.setText(loading ? R.string.auth_signing_in : R.string.auth_continue_google);
        syncButtonState();
    }

    private void syncButtonState() {
        if (btnContinueGoogle == null) return;
        boolean enabled = !isLoading && !isOffline;
        btnContinueGoogle.setEnabled(enabled);
        btnContinueGoogle.setAlpha(isLoading ? 0.82f : (isOffline ? 0.55f : 1.0f));
    }

    private void showError(@NonNull String msg) {
        txtError.setVisibility(View.VISIBLE);
        txtError.setText(msg);
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
