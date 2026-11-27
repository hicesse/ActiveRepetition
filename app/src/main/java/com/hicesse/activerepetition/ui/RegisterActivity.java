package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;

public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirestoreRepository repo;
    private EditText edtDisplayName;
    private EditText edtEmail;
    private EditText edtPassword;
    private TextView txtError;
    private Button btnRegister;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootRegister));
        WindowInsetsHelper.setStatusBarColor(this, R.color.ar_bg);

        auth = FirebaseAuth.getInstance();
        repo = new FirestoreRepository();

        edtDisplayName = findViewById(R.id.edtDisplayName);
        edtEmail = findViewById(R.id.edtRegEmail);
        edtPassword = findViewById(R.id.edtRegPassword);
        txtError = findViewById(R.id.txtRegisterError);
        btnRegister = findViewById(R.id.btnRegister);
        progress = findViewById(R.id.progressRegister);
        Button btnBackLogin = findViewById(R.id.btnBackLogin);

        btnRegister.setOnClickListener(v -> attemptRegister());
        btnBackLogin.setOnClickListener(v -> finish());
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void attemptRegister() {
        String displayName = edtDisplayName.getText().toString().trim();
        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString();

        txtError.setVisibility(View.GONE);

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Please enter a valid email address.");
            return;
        }
        if (password.length() < 6) {
            showError("Password must be at least 6 characters.");
            return;
        }

        setLoading(true);
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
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
                            setLoading(false);
                            goToDashboard();
                        }

                        @Override
                        public void onError(String errorMessage) {
                            // User is created in Auth; proceed to dashboard even if offline
                            setLoading(false);
                            goToDashboard();
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthUserCollisionException) {
                        showError("Email is already registered.");
                    } else if (e instanceof FirebaseAuthWeakPasswordException) {
                        showError("Password is too weak. Use at least 6 characters.");
                    } else {
                        showError(e.getMessage() != null ? e.getMessage() : "Registration failed.");
                    }
                });
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        btnRegister.setEnabled(!loading);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showError(String msg) {
        txtError.setText(msg);
        txtError.setVisibility(View.VISIBLE);
    }
}
