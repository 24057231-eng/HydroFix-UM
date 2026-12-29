package com.ecocodelabs.hydrofixum.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.ecocodelabs.hydrofixum.R;

public class LoginActivity extends AppCompatActivity {

    private EditText etLoginEmail;
    private EditText etLoginPassword;
    private Button btnLogin;
    private TextView tvGoToSignup;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.auth_activity_login);

        sessionManager  = new SessionManager(this);

        if (sessionManager.isLoggedIn()) {
            Toast.makeText(this, "Welcome back, " + sessionManager.getUserName(), Toast.LENGTH_SHORT).show();
        }

        etLoginEmail = findViewById(R.id.etLoginEmail);
        etLoginPassword = findViewById(R.id.etLoginPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvGoToSignup = findViewById(R.id.tvGoToSignup);

        btnLogin.setOnClickListener(v -> handleLogin());

        tvGoToSignup.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, SignupActivity.class);
            startActivity(intent);
        });

    }

    private void handleLogin() {
        String email = etLoginEmail.getText().toString().trim();
        String password = etLoginPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email)){
            etLoginEmail.setError("Please enter your email");
            etLoginEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)){
            etLoginPassword.setError("Please enter your password");
            etLoginPassword.requestFocus();
            return;
        }

        String savedEmail = sessionManager.getUserEmail();
        if (!savedEmail.isEmpty() && savedEmail.equalsIgnoreCase(email)){
            sessionManager.saveLoginSession(
                    sessionManager.getUserName(),
                    email,
                    sessionManager.getUserRole()
            );
        } else {
            sessionManager.saveLoginSession("UM User",email,"Student");
        }

        Toast.makeText(this, "Login successful! Role: "+sessionManager.getUserRole(), Toast.LENGTH_SHORT).show();
        // finish();
    }
}
