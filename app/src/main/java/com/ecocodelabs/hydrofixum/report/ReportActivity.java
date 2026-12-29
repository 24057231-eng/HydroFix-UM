package com.ecocodelabs.hydrofixum.report;

import com.ecocodelabs.hydrofixum.R;
import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
public class ReportActivity extends AppCompatActivity {
    private ImageView ivFaultPreview;
    private TextView tvPhotoHint;
    private Spinner spinnerLocation, spinnerFloor, spinnerFacility;
    private TextInputEditText etDescription;
    private MaterialButton btnTakePhoto, btnChooseGallery, btnSubmitReport;

    // 用来标记用户是否已经上传或拍摄了照片
    private boolean hasPhoto = false;
    private Uri selectedImageUri = null;
    private Bitmap capturedBitmap = null;

    // 1. Photo Launcher (Return to Thumbnail)
    private final ActivityResultLauncher<Void> takePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null) {
                    capturedBitmap = bitmap;
                    selectedImageUri = null;
                    ivFaultPreview.setImageBitmap(bitmap);
                    tvPhotoHint.setVisibility(View.GONE);
                    hasPhoto = true;
                }
            });

    // 2. Camera Permission Requester
    private final ActivityResultLauncher<String> requestCameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    takePhotoLauncher.launch(null);
                } else {
                    Toast.makeText(this, "Camera permission is required to take photos.", Toast.LENGTH_SHORT).show();
                }
            });

    // 3. Album Picture Selector
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    capturedBitmap = null;
                    ivFaultPreview.setImageURI(uri);
                    tvPhotoHint.setVisibility(View.GONE);
                    hasPhoto = true;
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);

        // Maintain safe margin between the system status bar and the navigation bar
        View rootView = findViewById(R.id.reportScrollView);
        if (rootView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        initViews();
        setupListeners();
    }

    private void initViews() {
        ivFaultPreview = findViewById(R.id.ivFaultPreview);
        tvPhotoHint = findViewById(R.id.tvPhotoHint);
        spinnerLocation = findViewById(R.id.spinnerLocation);
        spinnerFloor = findViewById(R.id.spinnerFloor);
        spinnerFacility = findViewById(R.id.spinnerFacility);
        etDescription = findViewById(R.id.etDescription);
        btnTakePhoto = findViewById(R.id.btnTakePhoto);
        btnChooseGallery = findViewById(R.id.btnChooseGallery);
        btnSubmitReport = findViewById(R.id.btnSubmitReport);
    }

    private void setupListeners() {
        // Check camera permissions
        btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                takePhotoLauncher.launch(null);
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnChooseGallery.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnSubmitReport.setOnClickListener(v -> validateAndSubmit());
    }

    private void validateAndSubmit() {
        // Check if a photo has been taken or a picture has been selected
        if (!hasPhoto) {
            Toast.makeText(this, "Please take a photo or choose one from the gallery.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if the location has been selected
        if (spinnerLocation.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Please select a faculty or college.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if the floor selection has been made
        if (spinnerFloor.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Please select a floor level.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check whether the facility type has been selected
        if (spinnerFacility.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Please select a facility type.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Obtain all the data filled in by the user
        String location = spinnerLocation.getSelectedItem().toString();
        String floor = spinnerFloor.getSelectedItem().toString();
        String facility = spinnerFacility.getSelectedItem().toString();
        String description = etDescription.getText() != null
                ? etDescription.getText().toString().trim()
                : "";

        // TODO: upload all the data to the database here later
        String summary = "Report submitted!\n" + location + " • " + floor + " • " + facility;
        Toast.makeText(this, summary, Toast.LENGTH_LONG).show();

    }

    private void resetForm() {
        ivFaultPreview.setImageDrawable(null);
        tvPhotoHint.setVisibility(View.VISIBLE);
        hasPhoto = false;
        selectedImageUri = null;
        capturedBitmap = null;
        spinnerLocation.setSelection(0);
        spinnerFloor.setSelection(0);
        spinnerFacility.setSelection(0);
        if (etDescription.getText() != null) {
            etDescription.getText().clear();
        }
    }
}
