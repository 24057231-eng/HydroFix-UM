package com.ecocodelabs.hydrofixum.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.ecocodelabs.hydrofixum.R;

public class SignupActivity extends AppCompatActivity{
    private EditText etSignupName;
    private EditText etSignupEmail;
    private EditText etSignupPassword;
    private Spinner spSignupRole;
    private Button btnSignup;
    private TextView tvGoToLogin;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.auth_activity_signup);

        sessionManager = new SessionManager(this);

        etSignupName = findViewById(R.id.etSignupName);
        etSignupEmail = findViewById(R.id.etSignupEmail);
        etSignupPassword = findViewById(R.id.etSignupPassword);
        spSignupRole = findViewById(R.id.spSignupRole);
        btnSignup = findViewById(R.id.btnSignup);
        tvGoToLogin = findViewById(R.id.tvGoToLogin);

        String[] roles = {"Student","Maintenance/Admin"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, roles);
        spSignupRole.setAdapter(adapter);

        btnSignup.setOnClickListener(v -> handleSignup());

        tvGoToLogin.setOnClickListener(v -> finish());
    }

    private void handleSignup(){
        String name = etSignupName.getText().toString().trim();
        String email = etSignupEmail.getText().toString().trim();
        String password = etSignupPassword.getText().toString().trim();

        if (TextUtils.isEmpty(name)){
            etSignupName.setError("Please enter your name");
            etSignupName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email)){
            etSignupEmail.setError("Please enter your email");
            etSignupEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)){
            etSignupPassword.setError("Please enter your password");
            etSignupPassword.requestFocus();
            return;
        }

        String role = spSignupRole.getSelectedItem().toString();

        sessionManager.saveLoginSession(name,email,role);
        Toast.makeText(this, "Account created! Role: "+role, Toast.LENGTH_SHORT).show();
        finish();
    }
}
