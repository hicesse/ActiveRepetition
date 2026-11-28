package com.hicesse.activerepetition.ui.auth;

import android.app.Activity;
import android.content.Context;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialInterruptedException;
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Credential Manager + Firebase Auth wrapper for Google-only (@gmail.com) sign-in.
 */
public final class GoogleSignInHelper {

    public interface Callback {
        void onSuccess(@NonNull FirebaseUser user, boolean isNewUser);
        void onRejectedNonGmail(@Nullable String email);
        void onCancelled();
        void onError(@NonNull String message);
    }

    private GoogleSignInHelper() {}

    /**
     * Launches the Credential Manager Google account picker, validates that the chosen account
     * is an allowed @gmail.com address BEFORE signing in to Firebase, and exchanges the ID token
     * for a Firebase session only if validation succeeds.
     */
    public static void signIn(
            @NonNull Activity activity,
            @NonNull String serverClientId,
            @Nullable CancellationSignal cancellationSignal,
            @NonNull Callback callback
    ) {
        if (serverClientId.trim().isEmpty()) {
            callback.onError("Google sign-in is not configured for this build.");
            return;
        }

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(false)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        CredentialManager credentialManager = CredentialManager.create(activity);
        credentialManager.getCredentialAsync(
                activity,
                request,
                cancellationSignal,
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(@NonNull GetCredentialResponse result) {
                        handleCredentialResponse(result, callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            callback.onCancelled();
                            return;
                        }
                        callback.onError(mapCredentialException(e));
                    }
                }
        );
    }

    private static void handleCredentialResponse(
            @NonNull GetCredentialResponse result,
            @NonNull Callback callback
    ) {
        Credential credential = result.getCredential();
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            callback.onError("Unexpected credential type returned by Google.");
            return;
        }

        GoogleIdTokenCredential googleCredential;
        try {
            googleCredential = GoogleIdTokenCredential.createFrom(credential.getData());
        } catch (Exception e) {
            callback.onError("Could not read your Google account details. Please try again.");
            return;
        }

        String email = googleCredential.getId();
        if (!GmailValidator.isAllowedGmail(email)) {
            callback.onRejectedNonGmail(email);
            return;
        }

        String idToken = googleCredential.getIdToken();
        if (idToken == null || idToken.trim().isEmpty()) {
            callback.onError("Google did not return a valid sign-in token. Please try again.");
            return;
        }

        AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseAuth.getInstance()
                .signInWithCredential(firebaseCredential)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user == null) {
                        callback.onError("Sign-in succeeded, but your user session is missing.");
                        return;
                    }
                    boolean isNewUser = authResult.getAdditionalUserInfo() != null
                            && authResult.getAdditionalUserInfo().isNewUser();
                    callback.onSuccess(user, isNewUser);
                })
                .addOnFailureListener(e -> callback.onError(mapFirebaseAuthException(e)));
    }

    /**
     * Clears saved Credential Manager state so the next sign-in shows the account chooser.
     * Always invokes {@code onComplete} on the main executor regardless of success or error.
     */
    public static void clearCredentialState(
            @NonNull Context context,
            @NonNull Runnable onComplete
    ) {
        AtomicBoolean completed = new AtomicBoolean(false);
        Runnable finishOnce = () -> {
            if (completed.compareAndSet(false, true)) {
                onComplete.run();
            }
        };

        try {
            CredentialManager credentialManager = CredentialManager.create(context);
            ClearCredentialStateRequest clearRequest = new ClearCredentialStateRequest();
            credentialManager.clearCredentialStateAsync(
                    clearRequest,
                    null,
                    ContextCompat.getMainExecutor(context),
                    new CredentialManagerCallback<Void, ClearCredentialException>() {
                        @Override
                        public void onResult(Void result) {
                            finishOnce.run();
                        }

                        @Override
                        public void onError(@NonNull ClearCredentialException e) {
                            finishOnce.run();
                        }
                    }
            );
        } catch (Exception ignored) {
            finishOnce.run();
        }
    }

    @NonNull
    public static String mapCredentialException(@Nullable GetCredentialException e) {
        if (e instanceof NoCredentialException) {
            return "No Google account found on this device. Add a @gmail.com account in Android Settings and try again.";
        }
        if (e instanceof GetCredentialInterruptedException) {
            return "Sign-in was interrupted. Please try again.";
        }
        if (e instanceof GetCredentialProviderConfigurationException) {
            return "Google Play services is unavailable or needs an update to sign in.";
        }
        String raw = e != null && e.getMessage() != null ? e.getMessage() : "";
        String lower = raw.toLowerCase(Locale.US);
        if (lower.contains("network") || lower.contains("offline") || lower.contains("internet")) {
            return "You appear to be offline. Check your connection and try again.";
        }
        return "Could not complete Google sign-in. Please try again.";
    }

    @NonNull
    public static String mapFirebaseAuthException(@Nullable Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "You appear to be offline. Check your connection and try again.";
        }
        if (e instanceof FirebaseTooManyRequestsException) {
            return "Too many sign-in attempts. Please wait a moment and try again.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "An account with this email already exists with a different sign-in method.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Google sign-in credentials could not be verified. Please try again.";
        }
        return e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                ? e.getMessage()
                : "Authentication failed. Please try again.";
    }
}
