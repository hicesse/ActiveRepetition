package com.hicesse.activerepetition.ui.auth;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.CancellationSignal;
import android.util.Log;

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
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Credential Manager + Firebase Auth wrapper for Google-only (@gmail.com) sign-in
 * and fresh re-authentication prior to account deletion.
 */
public final class GoogleSignInHelper {

    private static final String TAG_SIGN_IN = "GoogleSignIn";
    private static final String TAG_ACCOUNT_DELETION = "AccountDeletion";

    public interface Callback {
        void onSuccess(@NonNull FirebaseUser user, boolean isNewUser);
        void onRejectedNonGmail(@Nullable String email);
        void onCancelled();
        void onError(@NonNull String message);
    }

    public interface ReauthCallback {
        void onReauthenticated(@NonNull FirebaseUser user);
        void onWrongAccount(@NonNull String message);
        void onCancelled();
        void onError(@NonNull String message);
    }

    private GoogleSignInHelper() {}

    /**
     * Returns true iff an active network with internet capability is available.
     */
    public static boolean isOnline(@NonNull Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return true;
        Network active = cm.getActiveNetwork();
        if (active == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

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

        requestGoogleCredentialWithFallback(
                activity,
                serverClientId,
                cancellationSignal,
                TAG_SIGN_IN,
                new CredentialResultHandler() {
                    @Override
                    public void onCredential(@NonNull GetCredentialResponse result) {
                        handleCredentialResponse(result, callback);
                    }

                    @Override
                    public void onCancelled() {
                        callback.onCancelled();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        callback.onError(message);
                    }
                }
        );
    }

    /**
     * Requests a fresh Google credential via Credential Manager and re-authenticates the
     * currently signed-in Firebase user (never calls signInWithCredential).
     * Aborts on cancellation, non-@gmail.com account, email mismatch, or UID mismatch.
     */
    public static void reauthenticateCurrentUser(
            @NonNull Activity activity,
            @NonNull String serverClientId,
            @Nullable CancellationSignal cancellationSignal,
            @NonNull ReauthCallback callback
    ) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            callback.onError("You are not signed in.");
            return;
        }
        if (serverClientId.trim().isEmpty()) {
            callback.onError("Google sign-in is not configured for this build.");
            return;
        }

        final String expectedUid = currentUser.getUid();
        final String currentEmail = currentUser.getEmail();

        requestGoogleCredentialWithFallback(
                activity,
                serverClientId,
                cancellationSignal,
                TAG_ACCOUNT_DELETION,
                new CredentialResultHandler() {
                    @Override
                    public void onCredential(@NonNull GetCredentialResponse result) {
                        handleReauthCredentialResponse(
                                currentUser, expectedUid, currentEmail, result, callback);
                    }

                    @Override
                    public void onCancelled() {
                        Log.i(TAG_ACCOUNT_DELETION, "Reauth picker cancelled; deletion aborted.");
                        callback.onCancelled();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        callback.onError(message);
                    }
                }
        );
    }

    private interface CredentialResultHandler {
        void onCredential(@NonNull GetCredentialResponse result);
        void onCancelled();
        void onError(@NonNull String message);
    }

    /**
     * Launches Google's explicit button Sign-In picker first ({@link GetSignInWithGoogleOption}),
     * falling back once to {@link GetGoogleIdOption} on {@link NoCredentialException}.
     */
    private static void requestGoogleCredentialWithFallback(
            @NonNull Activity activity,
            @NonNull String serverClientId,
            @Nullable CancellationSignal cancellationSignal,
            @NonNull String logTag,
            @NonNull CredentialResultHandler handler
    ) {
        CredentialManager credentialManager = CredentialManager.create(activity);
        GetCredentialRequest primaryRequest = buildSignInWithGoogleRequest(serverClientId);
        credentialManager.getCredentialAsync(
                activity,
                primaryRequest,
                cancellationSignal,
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(@NonNull GetCredentialResponse result) {
                        handler.onCredential(result);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException primaryError) {
                        if (primaryError instanceof GetCredentialCancellationException) {
                            handler.onCancelled();
                            return;
                        }
                        if (primaryError instanceof NoCredentialException) {
                            Log.w(logTag, "Primary Sign-In with Google picker returned NoCredentialException; retrying GetGoogleIdOption fallback.");
                            GetCredentialRequest fallbackRequest = buildGoogleIdRequest(serverClientId);
                            credentialManager.getCredentialAsync(
                                    activity,
                                    fallbackRequest,
                                    cancellationSignal,
                                    ContextCompat.getMainExecutor(activity),
                                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                                        @Override
                                        public void onResult(@NonNull GetCredentialResponse fallbackResult) {
                                            handler.onCredential(fallbackResult);
                                        }

                                        @Override
                                        public void onError(@NonNull GetCredentialException fallbackError) {
                                            if (fallbackError instanceof GetCredentialCancellationException) {
                                                handler.onCancelled();
                                                return;
                                            }
                                            Log.w(logTag, "Fallback Google ID picker failed: "
                                                    + fallbackError.getClass().getSimpleName());
                                            handler.onError(mapCredentialException(fallbackError));
                                        }
                                    }
                            );
                            return;
                        }
                        Log.w(logTag, "Google credential request failed: "
                                + primaryError.getClass().getSimpleName());
                        handler.onError(mapCredentialException(primaryError));
                    }
                }
        );
    }

    @NonNull
    private static GetCredentialRequest buildSignInWithGoogleRequest(@NonNull String serverClientId) {
        GetSignInWithGoogleOption signInWithGoogleOption =
                new GetSignInWithGoogleOption.Builder(serverClientId).build();

        return new GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build();
    }

    @NonNull
    private static GetCredentialRequest buildGoogleIdRequest(@NonNull String serverClientId) {
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(false)
                .build();

        return new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();
    }

    @Nullable
    private static GoogleIdTokenCredential parseGoogleCredential(
            @NonNull GetCredentialResponse result
    ) {
        Credential credential = result.getCredential();
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            return null;
        }
        try {
            return GoogleIdTokenCredential.createFrom(credential.getData());
        } catch (Exception e) {
            return null;
        }
    }

    private static void handleCredentialResponse(
            @NonNull GetCredentialResponse result,
            @NonNull Callback callback
    ) {
        GoogleIdTokenCredential googleCredential = parseGoogleCredential(result);
        if (googleCredential == null) {
            callback.onError("Could not read your Google account details. Please try again.");
            return;
        }

        String email = googleCredential.getId();
        if (!GmailValidator.isAllowedGoogleEmail(email)) {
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
                    if (!user.isEmailVerified()) {
                        FirebaseAuth.getInstance().signOut();
                        callback.onError("Please verify your Google account email before signing in.");
                        return;
                    }
                    boolean isNewUser = authResult.getAdditionalUserInfo() != null
                            && authResult.getAdditionalUserInfo().isNewUser();
                    callback.onSuccess(user, isNewUser);
                })
                .addOnFailureListener(e -> callback.onError(mapFirebaseAuthException(e)));
    }

    private static void handleReauthCredentialResponse(
            @NonNull FirebaseUser currentUser,
            @NonNull String expectedUid,
            @Nullable String currentEmail,
            @NonNull GetCredentialResponse result,
            @NonNull ReauthCallback callback
    ) {
        GoogleIdTokenCredential googleCredential = parseGoogleCredential(result);
        if (googleCredential == null) {
            callback.onError("Could not read your Google account details. Please try again.");
            return;
        }

        String chosenEmail = googleCredential.getId();
        if (!GmailValidator.isAllowedGoogleEmail(chosenEmail)) {
            Log.w(TAG_ACCOUNT_DELETION, "Reauth rejected blocked/invalid Google account; nothing deleted.");
            callback.onWrongAccount(
                    "This Google account domain is not supported. Account deletion was cancelled.");
            return;
        }

        if (!AccountDeletionGuard.isSameAccountEmail(currentEmail, chosenEmail)) {
            Log.w(TAG_ACCOUNT_DELETION,
                    "Reauth rejected mismatched account; expected current user, nothing deleted.");
            String expectedLabel = currentEmail != null && !currentEmail.trim().isEmpty()
                    ? " (" + currentEmail.trim() + ")"
                    : "";
            callback.onWrongAccount(
                    "You selected a different Google account. Choose the signed-in account"
                            + expectedLabel + " to delete it. Nothing was deleted.");
            return;
        }

        String idToken = googleCredential.getIdToken();
        if (idToken == null || idToken.trim().isEmpty()) {
            callback.onError("Google did not return a valid verification token. Please try again.");
            return;
        }

        AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(idToken, null);
        currentUser.reauthenticate(firebaseCredential)
                .addOnSuccessListener(unused -> {
                    FirebaseUser afterUser = FirebaseAuth.getInstance().getCurrentUser();
                    if (afterUser == null
                            || !AccountDeletionGuard.isSameUid(expectedUid, afterUser.getUid())) {
                        Log.w(TAG_ACCOUNT_DELETION,
                                "Post-reauth UID mismatch; deletion aborted, nothing deleted.");
                        callback.onWrongAccount(
                                "The selected Google account does not match your signed-in account. Nothing was deleted.");
                        return;
                    }
                    Log.i(TAG_ACCOUNT_DELETION, "Fresh Google reauth verified for uid=" + expectedUid);
                    callback.onReauthenticated(afterUser);
                })
                .addOnFailureListener(e -> {
                    String msg = e.getMessage() != null ? e.getMessage().toLowerCase(Locale.US) : "";
                    if (e instanceof FirebaseAuthInvalidCredentialsException
                            || msg.contains("mismatch")
                            || msg.contains("different user")) {
                        Log.w(TAG_ACCOUNT_DELETION, "Firebase reauth rejected mismatched credential.");
                        callback.onWrongAccount(
                                "The selected Google account does not match your signed-in account. Nothing was deleted.");
                        return;
                    }
                    callback.onError(mapFirebaseAuthException(e));
                });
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
        String raw = e != null && e.getMessage() != null ? e.getMessage() : "";
        String lower = raw.toLowerCase(Locale.US);
        if (e instanceof NoCredentialException) {
            if (lower.contains("28436")
                    || lower.contains("developer")
                    || lower.contains("caller")
                    || lower.contains("sha")
                    || lower.contains("fingerprint")
                    || lower.contains("client")
                    || lower.contains("10:")) {
                return "Google sign-in configuration mismatch (SHA-1 / OAuth client). Verify your Firebase SHA-1 fingerprint and google-services.json.";
            }
            return "Could not open Google account picker. Make sure a Google account is active on this phone, Google Play services is updated, and your Firebase SHA-1 is registered.";
        }
        if (e instanceof GetCredentialInterruptedException) {
            return "Sign-in was interrupted. Please try again.";
        }
        if (e instanceof GetCredentialProviderConfigurationException) {
            return "Google Play services is unavailable or needs an update to sign in.";
        }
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
        if (e instanceof FirebaseAuthRecentLoginRequiredException) {
            return "Please verify your Google account again before deleting your account.";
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
