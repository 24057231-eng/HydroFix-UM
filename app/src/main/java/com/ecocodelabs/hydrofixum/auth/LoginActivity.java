package com.ecocodelabs.hydrofixum.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.ecocodelabs.hydrofixum.MainActivity;
import com.ecocodelabs.hydrofixum.R;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;

public class LoginActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private Button login;
    private TextView status;
    private final CancellationSignal cancellation = new CancellationSignal();
    private final FirebaseAuth.AuthStateListener listener = state -> {
        if (state.getCurrentUser() != null && !isFinishing()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.auth_activity_login);
        getSharedPreferences("hydrofix_session", MODE_PRIVATE).edit().clear().apply();
        login = findViewById(R.id.btnLogin);
        status = findViewById(R.id.status);

        // The Google Services plugin generates this resource only for configured projects.
        int clientId = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        if (clientId == 0 || FirebaseApp.initializeApp(this) == null) {
            login.setEnabled(false);
            status.setText(R.string.auth_setup);
            return;
        }
        auth = FirebaseAuth.getInstance();
        login.setOnClickListener(v -> signIn(getString(clientId)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (auth != null) auth.addAuthStateListener(listener);
    }

    @Override
    protected void onStop() {
        if (auth != null) auth.removeAuthStateListener(listener);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        cancellation.cancel();
        super.onDestroy();
    }

    private void signIn(String clientId) {
        login.setEnabled(false);
        status.setText(null);
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(clientId)
                        .build())
                .build();
        CredentialManager.create(this).getCredentialAsync(this, request, cancellation,
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        if (!isDestroyed()) authenticate(result.getCredential());
                    }

                    @Override
                    public void onError(GetCredentialException error) {
                        showSignInHelp(error instanceof GetCredentialCancellationException);
                    }
                });
    }

    private void authenticate(Credential credential) {
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            showSignInHelp(false);
            return;
        }
        try {
            String token = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
            auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .addOnFailureListener(error -> {
                        showSignInHelp(false);
                    });
        } catch (Exception error) {
            showSignInHelp(false);
        }
    }

    private void showSignInHelp(boolean cancelled) {
        if (isFinishing() || isDestroyed()) return;
        login.setEnabled(true);
        // A cancelled picker does not tell us which account was selected.
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.auth_incomplete)
                .setMessage(cancelled ? R.string.auth_account_hint : R.string.auth_failed)
                .setPositiveButton(R.string.auth_retry, (dialog, which) -> login.performClick())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
