package com.ecocodelabs.hydrofixum.report;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.ecocodelabs.hydrofixum.R;

/** Binds the report tab once during the host activity's onCreate. */
public final class ReportController {
    // Views restore the notes and spinner selections. Keep the photo across theme changes too.
    public static class Photo extends ViewModel {
        private Uri galleryUri;
        private Bitmap cameraPreview;
    }

    private final AppCompatActivity host;
    private final Photo photo;
    private final ImageView preview;
    private final View hint;
    private final Spinner location;
    private final Spinner floor;
    private final Spinner facility;
    private final ActivityResultLauncher<Void> takePhoto;

    public ReportController(AppCompatActivity host, ScrollView page) {
        this.host = host;
        photo = new ViewModelProvider(host).get(Photo.class);
        preview = page.findViewById(R.id.ivFaultPreview);
        hint = page.findViewById(R.id.tvPhotoHint);
        location = page.findViewById(R.id.spinnerLocation);
        floor = page.findViewById(R.id.spinnerFloor);
        facility = page.findViewById(R.id.spinnerFacility);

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

        page.findViewById(R.id.btnTakePhoto).setOnClickListener(v -> {
            if (host.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                permission.launch(Manifest.permission.CAMERA);
            }
        });
        page.findViewById(R.id.btnChooseGallery).setOnClickListener(v -> gallery.launch("image/*"));
        host.findViewById(R.id.btnSubmitReport).setOnClickListener(v -> validateAndSubmit());
        // Keep the full multiline notes field above the keyboard as the viewport shrinks.
        View notes = page.findViewById(R.id.etDescription);
        page.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (b - t < oldB - oldT && notes.hasFocus()) {
                page.post(() -> page.scrollTo(0, page.getChildAt(0).getHeight()));
            }
        });
        showPhoto();
    }

    private void openCamera() {
        try {
            takePhoto.launch(null);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(host, R.string.report_camera_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void showPhoto() {
        if (photo.cameraPreview == null && photo.galleryUri == null) return;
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
        int error = validationError(photo.cameraPreview != null || photo.galleryUri != null,
                location.getSelectedItemPosition(), floor.getSelectedItemPosition(),
                facility.getSelectedItemPosition());
        if (error != 0) {
            Toast.makeText(host, error, Toast.LENGTH_SHORT).show();
            return;
        }
        // Module 2 currently previews the report without persisting it.
        String summary = host.getString(R.string.report_summary, location.getSelectedItem(),
                floor.getSelectedItem(), facility.getSelectedItem());
        Toast.makeText(host, summary, Toast.LENGTH_LONG).show();
    }
}
