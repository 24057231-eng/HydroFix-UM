package com.ecocodelabs.hydrofixum;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.exceptions.ClearCredentialException;

import com.bumptech.glide.Glide;
import com.ecocodelabs.hydrofixum.auth.LoginActivity;
import com.ecocodelabs.hydrofixum.report.ReportController;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends AppCompatActivity {
    private static final String SELECTED_TAB = "selected_tab";
    private static final String REPORT_NAV_OPEN = "report_nav_open";
    private MainTabs tabs;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        if (FirebaseApp.initializeApp(this) != null) auth = FirebaseAuth.getInstance();
        findViewById(R.id.btnLogout).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.auth_confirm_logout)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.auth_logout, (dialog, which) -> signOut())
                        .show());
        findViewById(R.id.btnSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnAbout).setOnClickListener(v ->
                new AboutDialog().show(getSupportFragmentManager(), "about"));
        new ReportController(this, findViewById(R.id.reportPage));
        tabs = new MainTabs(findViewById(R.id.main));
        getOnBackPressedDispatcher().addCallback(this, tabs);
        if (savedInstanceState != null) {
            tabs.select(savedInstanceState.getInt(SELECTED_TAB, R.id.navTickets));
            if (savedInstanceState.getBoolean(REPORT_NAV_OPEN)) tabs.expandReportNavigation();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(SELECTED_TAB, tabs.selectedId());
        outState.putBoolean(REPORT_NAV_OPEN, tabs.isReportNavigationExpanded());
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            showLogin();
            return;
        }
        TextView welcome = findViewById(R.id.welcome);
        TextView email = findViewById(R.id.email);
        TextView role = findViewById(R.id.role);
        ImageView avatar = findViewById(R.id.profilePhoto);
        Glide.with(this).load(user.getPhotoUrl())
                .placeholder(R.drawable.profile_placeholder)
                .error(R.drawable.profile_placeholder)
                .circleCrop()
                .into(avatar);
        welcome.setText(user.getDisplayName() != null ? user.getDisplayName() : user.getEmail());
        email.setText(user.getEmail());
        // Display only. Backend authorization must independently enforce the claim.
        role.setText(null);
        user.getIdToken(false).addOnSuccessListener(this, token -> {
            if (user.equals(auth.getCurrentUser())) {
                role.setText(Boolean.TRUE.equals(token.getClaims().get("admin"))
                        ? R.string.auth_admin : R.string.auth_student);
            }
        });
    }

    private void signOut() {
        findViewById(R.id.btnLogout).setEnabled(false);
        auth.signOut();
        CredentialManager.create(this).clearCredentialStateAsync(new ClearCredentialStateRequest(),
                null, ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) {
                        showLogin();
                    }

                    @Override
                    public void onError(ClearCredentialException error) {
                        Toast.makeText(MainActivity.this, R.string.auth_clear_failed, Toast.LENGTH_SHORT).show();
                        showLogin();
                    }
                });
    }

    private void showLogin() {
        if (isFinishing() || isDestroyed()) return;
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
