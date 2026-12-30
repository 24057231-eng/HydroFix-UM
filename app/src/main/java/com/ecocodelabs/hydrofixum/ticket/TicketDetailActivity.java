package com.ecocodelabs.hydrofixum.ticket;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.ecocodelabs.hydrofixum.R;
import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;

/** Reads one authorized ticket and exposes maintenance-only lifecycle actions. */
public class TicketDetailActivity extends AppCompatActivity {
    public static final String EXTRA_TICKET_ID = "ticket_id";
    private FirebaseAuth auth;
    private TicketRepository repository;
    private ListenerRegistration listener;
    private boolean registered;
    private boolean admin;
    private boolean updating;
    private boolean updateAcknowledged;
    private TicketStatus expectedUpdate;
    private int generation;
    private Ticket current;
    private String photoPath;
    private TicketStatus previousStatus;
    private final FirebaseAuth.AuthStateListener accountListener = state -> subscribe(state.getCurrentUser());

    public static Intent intent(Context context, String id) {
        return new Intent(context, TicketDetailActivity.class).putExtra(EXTRA_TICKET_ID, id);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ticket_detail);
        View root = findViewById(R.id.trackingDetailRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard));
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
        findViewById(R.id.trackingDetailBack).setOnClickListener(view -> finish());
        findViewById(R.id.trackingDetailRetry).setOnClickListener(view -> startTicketSubscription());
        findViewById(R.id.trackingDetailAdvance).setOnClickListener(view -> advanceStatus());
    }

    @Override
    protected void onStart() {
        super.onStart();
        startTicketSubscription();
    }

    protected void startTicketSubscription() {
        if (FirebaseApp.initializeApp(this) == null) {
            showMessage(R.string.tickets_detail_missing, false);
            return;
        }
        auth = FirebaseAuth.getInstance();
        repository = new TicketRepository(auth);
        if (!registered) {
            auth.addAuthStateListener(accountListener);
            registered = true;
        } else {
            subscribe(auth.getCurrentUser());
        }
    }

    @Override
    protected void onStop() {
        if (registered) auth.removeAuthStateListener(accountListener);
        registered = false;
        stopListener();
        super.onStop();
    }

    private void subscribe(FirebaseUser user) {
        stopListener();
        admin = false;
        updating = false;
        updateAcknowledged = false;
        expectedUpdate = null;
        previousStatus = null;
        showMessage(R.string.tickets_loading, false);
        String id = getIntent().getStringExtra(EXTRA_TICKET_ID);
        if (user == null || TextUtils.isEmpty(id) || id.contains("/")) {
            showMessage(R.string.tickets_detail_missing, false);
            return;
        }
        String uid = user.getUid();
        int subscription = generation;
        user.getIdToken(false).addOnCompleteListener(this, task -> {
            if (!isCurrent(subscription, uid)) return;
            if (!task.isSuccessful()) {
                showMessage(R.string.tickets_load_failed, true);
                return;
            }
            admin = Boolean.TRUE.equals(task.getResult().getClaims().get("admin"));
            listener = repository.listenTicket(id, (snapshot, error) -> {
                if (!isCurrent(subscription, uid)) return;
                if (error != null || snapshot == null) {
                    showMessage(R.string.tickets_detail_missing, true);
                    return;
                }
                if (snapshot.getMetadata().isFromCache() || snapshot.getMetadata().hasPendingWrites()) {
                    showMessage(R.string.tickets_connection_wait, true);
                    return;
                }
                try {
                    Ticket ticket = TicketRepository.readTicket(snapshot);
                    if (ticket == null || (!admin && !uid.equals(ticket.reporterUid))) {
                        showMessage(R.string.tickets_detail_missing, false);
                        return;
                    }
                    renderTicket(ticket, admin);
                    loadPhoto(ticket, subscription, uid);
                } catch (RuntimeException invalid) {
                    showMessage(R.string.tickets_detail_missing, true);
                }
            });
        });
    }

    protected final void renderTicket(Ticket ticket, boolean canManage) {
        current = ticket;
        findViewById(R.id.trackingDetailContent).setVisibility(View.VISIBLE);
        findViewById(R.id.trackingDetailMessage).setVisibility(View.GONE);
        findViewById(R.id.trackingDetailRetry).setVisibility(View.GONE);
        text(R.id.trackingDetailId).setText(getString(R.string.tickets_detail_id, ticket.id));
        List<String> location = new ArrayList<>();
        for (String part : new String[]{ticket.faculty, ticket.building, ticket.floor}) {
            if (!TextUtils.isEmpty(part)) location.add(part);
        }
        text(R.id.trackingDetailLocation).setText(location.isEmpty()
                ? getString(R.string.tickets_unknown_location) : TextUtils.join(" · ", location));
        text(R.id.trackingDetailIssue).setText(FacilityType.fromCode(ticket.facilityType).getDisplayName()
                + " · " + LeakSeverity.fromCode(ticket.severity).getDisplayName());
        text(R.id.trackingDetailDescription).setText(ticket.description);
        TicketStatus status = TicketStatus.fromCode(ticket.status);
        // Keep the action disabled until both the write and its live snapshot are confirmed.
        if (updating && updateAcknowledged && status == expectedUpdate) {
            updating = false;
            expectedUpdate = null;
        }
        TextView badge = text(R.id.trackingDetailStatus);
        badge.setText(status == null ? getString(R.string.tickets_unknown_status) : status.getDisplayName());
        int background = R.color.bg_off_white;
        int foreground = R.color.text_primary;
        if (status == TicketStatus.PENDING) {
            background = R.color.status_pending_bg;
            foreground = R.color.pending_text;
        } else if (status == TicketStatus.IN_PROGRESS) {
            background = R.color.status_progress_bg;
            foreground = R.color.progress_text;
        } else if (status == TicketStatus.FIXED) {
            background = R.color.status_fixed_bg;
            foreground = R.color.fixed_text;
        }
        badge.setBackgroundTintList(ColorStateList.valueOf(getColor(background)));
        badge.setTextColor(getColor(foreground));
        text(R.id.trackingDetailPriority).setText(getString(R.string.tickets_detail_priority,
                ticket.recommendedPriority == null ? getString(R.string.tickets_unknown_status) : ticket.recommendedPriority));
        Double estimate = ticket.estimatedDailyLiters;
        String loss = estimate == null || !Double.isFinite(estimate) || estimate < 0
                ? getString(R.string.tickets_detail_loss_unknown) : getString(R.string.tickets_detail_loss_value, estimate);
        text(R.id.trackingDetailEstimate).setText(getString(R.string.tickets_detail_water_loss, loss));
        findViewById(R.id.trackingDetailReview).setVisibility(Boolean.TRUE.equals(ticket.needsManualReview) ? View.VISIBLE : View.GONE);
        text(R.id.trackingDetailReportedAt).setText(date(ticket.createdAt));
        text(R.id.trackingDetailProgressAt).setText(date(ticket.inProgressAt));
        text(R.id.trackingDetailFixedAt).setText(date(ticket.fixedAt));
        text(R.id.trackingDetailNote).setText(TextUtils.isEmpty(ticket.maintenanceNote)
                ? getString(R.string.tickets_detail_no_note) : ticket.maintenanceNote);
        boolean canAdvance = canManage && (status == TicketStatus.PENDING || status == TicketStatus.IN_PROGRESS);
        findViewById(R.id.trackingDetailActions).setVisibility(canAdvance ? View.VISIBLE : View.GONE);
        if (canAdvance) {
            TextView advance = text(R.id.trackingDetailAdvance);
            advance.setText(status == TicketStatus.PENDING ? R.string.tickets_detail_accept : R.string.tickets_detail_complete);
            advance.setEnabled(!updating);
            TextView note = text(R.id.trackingDetailEditNote);
            note.setEnabled(!updating);
            if (status != previousStatus) note.setText(ticket.maintenanceNote);
        }
        previousStatus = status;
    }

    private void advanceStatus() {
        if (!admin || current == null || updating) return;
        TicketStatus previous = TicketStatus.fromCode(current.status);
        if (previous != TicketStatus.PENDING && previous != TicketStatus.IN_PROGRESS) return;
        TicketStatus next = previous == TicketStatus.PENDING ? TicketStatus.IN_PROGRESS : TicketStatus.FIXED;
        String note = text(R.id.trackingDetailEditNote).getText().toString();
        updating = true;
        updateAcknowledged = false;
        expectedUpdate = next;
        findViewById(R.id.trackingDetailAdvance).setEnabled(false);
        findViewById(R.id.trackingDetailEditNote).setEnabled(false);
        int subscription = generation;
        repository.updateStatus(current.id, previous, next, note).addOnCompleteListener(this, task -> {
            if (subscription != generation) return;
            updateAcknowledged = task.isSuccessful();
            if (!updateAcknowledged) {
                updating = false;
                expectedUpdate = null;
            }
            if (current != null) renderTicket(current, admin);
            Toast.makeText(this, task.isSuccessful() ? R.string.tickets_detail_updated
                    : R.string.tickets_detail_update_failed, Toast.LENGTH_LONG).show();
        });
    }

    private void loadPhoto(Ticket ticket, int subscription, String uid) {
        if (TextUtils.isEmpty(ticket.photoPath)) {
            showPhotoUnavailable();
            return;
        }
        if (ticket.photoPath.equals(photoPath)) return;
        photoPath = ticket.photoPath;
        ImageView photo = findViewById(R.id.trackingDetailPhoto);
        photo.setVisibility(View.GONE);
        TextView message = text(R.id.trackingDetailPhotoMessage);
        message.setVisibility(View.VISIBLE);
        message.setText(R.string.tickets_detail_photo_loading);
        repository.loadPhoto(ticket).addOnCompleteListener(this, task -> {
            if (!isCurrent(subscription, uid) || current == null || !ticket.photoPath.equals(photoPath)) return;
            if (!task.isSuccessful()) {
                photoPath = null;
                showPhotoUnavailable();
                return;
            }
            photo.setVisibility(View.VISIBLE);
            message.setVisibility(View.GONE);
            Glide.with(this).load(task.getResult()).into(photo);
        });
    }

    protected final void showPhotoUnavailable() {
        findViewById(R.id.trackingDetailPhoto).setVisibility(View.GONE);
        TextView message = text(R.id.trackingDetailPhotoMessage);
        message.setText(R.string.tickets_detail_photo_unavailable);
        message.setVisibility(View.VISIBLE);
    }

    private void showMessage(int message, boolean retry) {
        current = null;
        photoPath = null;
        Glide.with(this).clear((ImageView) findViewById(R.id.trackingDetailPhoto));
        findViewById(R.id.trackingDetailContent).setVisibility(View.GONE);
        text(R.id.trackingDetailMessage).setText(message);
        findViewById(R.id.trackingDetailMessage).setVisibility(View.VISIBLE);
        findViewById(R.id.trackingDetailRetry).setVisibility(retry ? View.VISIBLE : View.GONE);
    }

    private boolean isCurrent(int subscription, String uid) {
        return subscription == generation && auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid());
    }

    private void stopListener() {
        generation++;
        if (listener != null) listener.remove();
        listener = null;
    }

    private TextView text(int id) {
        return findViewById(id);
    }

    private String date(Timestamp time) {
        return time == null ? getString(R.string.tickets_detail_not_yet)
                : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(time.toDate());
    }
}
