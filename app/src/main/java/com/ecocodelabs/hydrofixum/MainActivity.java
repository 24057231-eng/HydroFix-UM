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
import com.ecocodelabs.hydrofixum.dashboard.DashboardView;
import com.ecocodelabs.hydrofixum.report.ReportController;
import com.ecocodelabs.hydrofixum.ticket.Ticket;
import com.ecocodelabs.hydrofixum.ticket.TicketDetailActivity;
import com.ecocodelabs.hydrofixum.ticket.TicketListController;
import com.ecocodelabs.hydrofixum.ticket.TicketNotifications;
import com.ecocodelabs.hydrofixum.ticket.TicketNotificationMonitor;
import com.ecocodelabs.hydrofixum.ticket.TicketNotificationWorker;
import com.ecocodelabs.hydrofixum.ticket.TicketRepository;
import com.ecocodelabs.hydrofixum.ticket.TicketStatus;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final String SELECTED_TAB = "selected_tab";
    private static final String REPORT_NAV_OPEN = "report_nav_open";
    private MainTabs tabs;
    private FirebaseAuth auth;
    private TicketRepository repository;
    private TicketListController tickets;
    private DashboardView dashboard;
    private ReportController report;
    private ListenerRegistration ticketListener;
    private int listenerGeneration;
    private final FirebaseAuth.AuthStateListener accountListener = state -> connectAccount(state.getCurrentUser());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        if (FirebaseApp.initializeApp(this) != null) {
            auth = FirebaseAuth.getInstance();
            repository = new TicketRepository(auth);
        }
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
        tabs = new MainTabs(findViewById(R.id.main));
        tickets = new TicketListController(findViewById(R.id.ticketsPage),
                ticket -> startActivity(TicketDetailActivity.intent(this, ticket.id)),
                () -> connectAccount(auth == null ? null : auth.getCurrentUser()));
        dashboard = findViewById(R.id.impactPage);
        report = new ReportController(this, findViewById(R.id.reportPage), auth, repository,
                () -> tabs.select(R.id.navTickets));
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
        if (auth == null) connectAccount(null);
        else auth.addAuthStateListener(accountListener);
    }

    @Override
    protected void onStop() {
        if (auth != null) auth.removeAuthStateListener(accountListener);
        stopTicketListener();
        report.onStop();
        super.onStop();
    }

    private void connectAccount(FirebaseUser user) {
        stopTicketListener();
        report.onAccount(user == null ? null : user.getUid());
        tickets.setAdmin(false);
        tickets.showMessage(R.string.tickets_loading, false);
        dashboard.showMessage(R.string.tickets_loading);
        if (user == null) {
            TicketNotificationWorker.cancel(this);
            TicketNotifications.dismiss(this);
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
        // The same verified claim determines the query and the profile label.
        role.setText(null);
        int generation = listenerGeneration;
        String uid = user.getUid();
        user.getIdToken(false).addOnCompleteListener(this, task -> {
            if (!isCurrentListener(generation, uid)) return;
            if (!task.isSuccessful()) {
                showTicketError(R.string.tickets_load_failed);
                return;
            }
            boolean admin = Boolean.TRUE.equals(task.getResult().getClaims().get("admin"));
            role.setText(admin ? R.string.auth_admin : R.string.auth_student);
            tickets.setAdmin(admin);
            TicketNotificationWorker.schedule(this, uid);
            ticketListener = repository.listenTickets(uid, admin, (snapshot, error) -> {
                if (!isCurrentListener(generation, uid)) return;
                if (error != null || snapshot == null) {
                    showTicketError(R.string.tickets_load_failed);
                    return;
                }
                if (snapshot.getMetadata().isFromCache() || snapshot.getMetadata().hasPendingWrites()) {
                    showTicketError(R.string.tickets_connection_wait);
                    return;
                }
                List<Ticket> confirmed = new ArrayList<>();
                int invalid = 0;
                for (DocumentSnapshot document : snapshot.getDocuments()) {
                    try {
                        Ticket ticket = TicketRepository.readTicket(document);
                        if (ticket == null || TicketStatus.fromCode(ticket.status) == null
                                || (!admin && !uid.equals(ticket.reporterUid))) invalid++;
                        else confirmed.add(ticket);
                    } catch (RuntimeException malformed) {
                        invalid++;
                    }
                }
                tickets.showTickets(confirmed, invalid);
                dashboard.showTickets(confirmed, admin, invalid);
                TicketNotificationMonitor.confirmed(this, uid, admin, confirmed);
            });
        });
    }

    private void showTicketError(int message) {
        tickets.showMessage(message, true);
        dashboard.showMessage(message);
    }

    private boolean isCurrentListener(int generation, String uid) {
        return generation == listenerGeneration && auth.getCurrentUser() != null
                && uid.equals(auth.getCurrentUser().getUid());
    }

    private void stopTicketListener() {
        listenerGeneration++;
        if (ticketListener != null) ticketListener.remove();
        ticketListener = null;
    }

    private void signOut() {
        findViewById(R.id.btnLogout).setEnabled(false);
        stopTicketListener();
        String uid = auth.getCurrentUser() == null ? null : auth.getCurrentUser().getUid();
        report.onAccount(null);
        tickets.showMessage(R.string.tickets_loading, false);
        dashboard.showMessage(R.string.tickets_loading);
        auth.signOut();
        TicketNotificationWorker.cancel(this);
        TicketNotificationMonitor.clear(this, uid);
        TicketNotifications.dismiss(this);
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
