package com.ecocodelabs.hydrofixum.report;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.widget.ImageView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.ScrollView;
import android.widget.Toast;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.FutureTarget;
import com.ecocodelabs.hydrofixum.R;
import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.ecocodelabs.hydrofixum.ticket.Ticket;
import com.ecocodelabs.hydrofixum.ticket.TicketDraft;
import com.ecocodelabs.hydrofixum.ticket.TicketRepository;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Binds the report tab once during the host activity's onCreate. */
public final class ReportController {
    // Views restore the notes and spinner selections. Keep the photo across theme changes too.
    public static class Photo extends ViewModel {
        private Uri galleryUri;
        private Bitmap cameraPreview;
        private String owner;
        private PendingReport pending;
        private Task<String> submission;
        private final ExecutorService encoder = Executors.newSingleThreadExecutor();

        @Override
        protected void onCleared() {
            encoder.shutdown();
        }
    }

    private static final LeakSeverity[] SEVERITIES = {LeakSeverity.UNKNOWN, LeakSeverity.MINOR_DRIP,
            LeakSeverity.MODERATE_LEAK, LeakSeverity.SEVERE_OR_BURST, LeakSeverity.BROKEN_DISPENSER,
            LeakSeverity.NO_LEAK};

    private static final class PendingReport {
        final String id;
        final Ticket draft;
        final Uri galleryUri;
        final Bitmap cameraPreview;
        byte[] jpeg;

        PendingReport(String id, Ticket draft, Uri galleryUri, Bitmap cameraPreview) {
            this.id = id;
            this.draft = draft;
            this.galleryUri = galleryUri;
            this.cameraPreview = cameraPreview;
        }
    }

    private final AppCompatActivity host;
    private final Photo photo;
    private final ImageView preview;
    private final View hint;
    private final Spinner location;
    private final Spinner floor;
    private final Spinner facility;
    private final Spinner severity;
    private final TextView notes;
    private final TextView submitState;
    private final View submit;
    private final View discard;
    private final View cameraButton;
    private final View galleryButton;
    private final FirebaseAuth auth;
    private final TicketRepository repository;
    private final Runnable onSaved;
    private boolean started;
    private Task<String> observed;
    private final ActivityResultLauncher<Void> takePhoto;

    public ReportController(AppCompatActivity host, ScrollView page, FirebaseAuth auth,
                            TicketRepository repository, Runnable onSaved) {
        this.host = host;
        this.auth = auth;
        this.repository = repository;
        this.onSaved = onSaved;
        photo = new ViewModelProvider(host).get(Photo.class);
        preview = page.findViewById(R.id.ivFaultPreview);
        hint = page.findViewById(R.id.tvPhotoHint);
        location = page.findViewById(R.id.spinnerLocation);
        floor = page.findViewById(R.id.spinnerFloor);
        facility = page.findViewById(R.id.spinnerFacility);
        severity = page.findViewById(R.id.spinnerReportSeverity);
        notes = page.findViewById(R.id.etDescription);
        submitState = page.findViewById(R.id.reportSubmitState);
        submit = host.findViewById(R.id.btnSubmitReport);
        discard = page.findViewById(R.id.reportDiscardPending);
        cameraButton = page.findViewById(R.id.btnTakePhoto);
        galleryButton = page.findViewById(R.id.btnChooseGallery);
        String[] severityLabels = new String[SEVERITIES.length];
        for (int i = 0; i < SEVERITIES.length; i++) severityLabels[i] = SEVERITIES[i].getDisplayName();
        ArrayAdapter<String> severityAdapter = new ArrayAdapter<>(host,
                android.R.layout.simple_spinner_item, severityLabels);
        severityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        severity.setAdapter(severityAdapter);

        takePhoto = host.registerForActivityResult(new ActivityResultContracts.TakePicturePreview(),
                bitmap -> {
                    if (bitmap != null) {
                        photo.cameraPreview = bitmap;
                        photo.galleryUri = null;
                        showPhoto();
                    }
                });
        ActivityResultLauncher<String> permission = host.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) openCamera();
                    else Toast.makeText(host, R.string.report_camera_denied, Toast.LENGTH_SHORT).show();
                });
        ActivityResultLauncher<String> gallery = host.registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri != null) {
                        photo.galleryUri = uri;
                        photo.cameraPreview = null;
                        showPhoto();
                    }
                });

        cameraButton.setOnClickListener(v -> {
            if (host.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                permission.launch(Manifest.permission.CAMERA);
            }
        });
        galleryButton.setOnClickListener(v -> gallery.launch("image/*"));
        submit.setOnClickListener(v -> validateAndSubmit());
        discard.setOnClickListener(v -> new MaterialAlertDialogBuilder(host)
                .setMessage(R.string.report_discard_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.report_discard_draft, (dialog, which) -> discardAttempt())
                .show());
        // Keep the full multiline notes field above the keyboard as the viewport shrinks.
        page.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (b - t < oldB - oldT && notes.hasFocus()) {
                page.post(() -> page.scrollTo(0, page.getChildAt(0).getHeight()));
            }
        });
        showPhoto();
        updateControls();
    }

    /** Reattaches to a submission kept across configuration changes and clears other accounts' drafts. */
    public void onAccount(String uid) {
        started = true;
        if (photo.owner != null && !Objects.equals(photo.owner, uid)) resetForm();
        photo.owner = uid;
        updateControls();
        observeSubmission();
    }

    public void onStop() {
        started = false;
        observed = null;
    }

    private void openCamera() {
        try {
            takePhoto.launch(null);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(host, R.string.report_camera_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void showPhoto() {
        if (photo.cameraPreview == null && photo.galleryUri == null) {
            Glide.with(host).clear(preview);
            hint.setVisibility(View.VISIBLE);
            return;
        }
        hint.setVisibility(View.GONE);
        Glide.with(host).load(photo.cameraPreview != null ? photo.cameraPreview : photo.galleryUri)
                .into(preview);
    }

    static int validationError(boolean hasPhoto, int location, int floor, int facility) {
        if (!hasPhoto) return R.string.report_photo_required;
        if (location <= 0) return R.string.report_location_required;
        if (floor <= 0) return R.string.report_floor_required;
        if (facility <= 0) return R.string.report_facility_required;
        return 0;
    }

    private void validateAndSubmit() {
        if (photo.submission != null) return;
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null || repository == null || !user.getUid().equals(photo.owner)) {
            Toast.makeText(host, R.string.report_sign_in_required, Toast.LENGTH_SHORT).show();
            return;
        }
        if (photo.pending != null) {
            submitPending();
            return;
        }
        int error = validationError(photo.cameraPreview != null || photo.galleryUri != null,
                location.getSelectedItemPosition(), floor.getSelectedItemPosition(),
                facility.getSelectedItemPosition());
        if (error != 0) {
            Toast.makeText(host, error, Toast.LENGTH_SHORT).show();
            return;
        }
        FacilityType selectedFacility = facilityForPosition(facility.getSelectedItemPosition());
        LeakSeverity selectedSeverity = SEVERITIES[severity.getSelectedItemPosition()];
        if (selectedSeverity == LeakSeverity.BROKEN_DISPENSER && selectedFacility != FacilityType.WATER_DISPENSER) {
            Toast.makeText(host, R.string.report_wrong_severity, Toast.LENGTH_SHORT).show();
            return;
        }
        // Module 3 may supply a final LeakAnalysisResult here when its UI is integrated.
        Ticket draft = TicketDraft.create(user.getUid(), location.getSelectedItem().toString(),
                floor.getSelectedItem().toString(), notes.getText().toString(), selectedFacility,
                selectedSeverity, null);
        photo.pending = new PendingReport(repository.allocateId(), draft, photo.galleryUri, photo.cameraPreview);
        submitPending();
    }

    static FacilityType facilityForPosition(int position) {
        switch (position) {
            case 1: return FacilityType.WATER_DISPENSER;
            case 2: return FacilityType.TAP;
            case 3: return FacilityType.PIPE;
            case 4: return FacilityType.TOILET;
            default: return FacilityType.UNKNOWN;
        }
    }

    private void submitPending() {
        PendingReport pending = photo.pending;
        Context context = host.getApplicationContext();
        TicketRepository target = repository;
        Task<byte[]> encoded;
        if (pending.jpeg == null) {
            TaskCompletionSource<byte[]> encoding = new TaskCompletionSource<>();
            photo.encoder.execute(() -> {
                try {
                    encoding.setResult(encodePhoto(context, pending));
                } catch (Exception error) {
                    encoding.setException(error);
                }
            });
            encoded = encoding.getTask();
        } else {
            encoded = Tasks.forResult(pending.jpeg);
        }
        photo.submission = encoded.continueWithTask(task -> {
            if (!task.isSuccessful()) return Tasks.forException(task.getException());
            pending.jpeg = task.getResult();
            return target.submitReport(pending.id, pending.draft, pending.jpeg);
        });
        updateControls();
        observeSubmission();
    }

    private void observeSubmission() {
        Task<String> submission = photo.submission;
        if (!started || submission == null || observed == submission) return;
        observed = submission;
        submission.addOnCompleteListener(host, task -> {
            if (!started || photo.submission != submission) return;
            photo.submission = null;
            observed = null;
            if (task.isSuccessful()) {
                resetForm();
                Toast.makeText(host, R.string.report_saved, Toast.LENGTH_LONG).show();
                onSaved.run();
            } else {
                updateControls();
                Toast.makeText(host, R.string.report_save_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateControls() {
        boolean locked = photo.pending != null;
        boolean submitting = photo.submission != null;
        for (View field : new View[]{location, floor, facility, severity, notes, cameraButton, galleryButton}) {
            field.setEnabled(!locked);
        }
        submit.setEnabled(!submitting && repository != null && photo.owner != null);
        submitState.setVisibility(locked ? View.VISIBLE : View.GONE);
        submitState.setText(submitting ? R.string.report_uploading : R.string.report_retry_draft);
        discard.setVisibility(locked && !submitting ? View.VISIBLE : View.GONE);
    }

    private void discardAttempt() {
        PendingReport pending = photo.pending;
        if (pending == null || photo.submission != null) return;
        photo.pending = null;
        updateControls();
    }

    private void resetForm() {
        photo.pending = null;
        photo.submission = null;
        photo.galleryUri = null;
        photo.cameraPreview = null;
        location.setSelection(0);
        floor.setSelection(0);
        facility.setSelection(0);
        severity.setSelection(0);
        notes.setText(null);
        showPhoto();
        updateControls();
    }

    private static byte[] encodePhoto(Context context, PendingReport pending) throws Exception {
        FutureTarget<Bitmap> target = null;
        try {
            Bitmap bitmap = pending.cameraPreview;
            if (bitmap == null) {
                target = Glide.with(context).asBitmap().load(pending.galleryUri).submit(1600, 1600);
                bitmap = target.get();
            }
            return PhotoEncoder.compress(bitmap);
        } finally {
            if (target != null) Glide.with(context).clear(target);
        }
    }
}
