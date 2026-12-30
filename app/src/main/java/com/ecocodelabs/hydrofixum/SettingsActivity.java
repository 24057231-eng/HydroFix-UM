package com.ecocodelabs.hydrofixum;

import android.Manifest;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class SettingsActivity extends AppCompatActivity {
    private final ActivityResultLauncher<String> cameraRequest =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> permissionResult(Manifest.permission.CAMERA, granted));
    private final ActivityResultLauncher<String> notificationRequest =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (Build.VERSION.SDK_INT >= 33) {
                            permissionResult(Manifest.permission.POST_NOTIFICATIONS, granted);
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.settingsScroll), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        findViewById(R.id.settingsBack).setOnClickListener(v -> finish());

        RadioGroup appearance = findViewById(R.id.appearance);
        int mode = HydroFixApplication.themeMode(this);
        appearance.check(mode == AppCompatDelegate.MODE_NIGHT_YES ? R.id.themeDark
                : mode == AppCompatDelegate.MODE_NIGHT_NO ? R.id.themeLight : R.id.themeSystem);
        appearance.setOnCheckedChangeListener((group, checked) -> {
            int selected = checked == R.id.themeDark ? AppCompatDelegate.MODE_NIGHT_YES
                    : checked == R.id.themeLight ? AppCompatDelegate.MODE_NIGHT_NO
                    : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            HydroFixApplication.setThemeMode(this, selected);
        });

        bindRow(R.id.cameraRow, R.drawable.ic_camera, R.string.camera, R.string.camera_purpose);
        bindRow(R.id.notificationRow, R.drawable.ic_notifications, R.string.notifications,
                R.string.notifications_purpose);
        findViewById(R.id.cameraRow).setOnClickListener(v ->
                managePermission(Manifest.permission.CAMERA, cameraRequest));
        findViewById(R.id.notificationRow).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33) {
                managePermission(Manifest.permission.POST_NOTIFICATIONS, notificationRequest);
            } else {
                openSystemSettings(true);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissions();
    }

    private void bindRow(int id, int icon, int title, int purpose) {
        View row = findViewById(id);
        ((ImageView) row.findViewById(R.id.permissionIcon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.permissionTitle)).setText(title);
        ((TextView) row.findViewById(R.id.permissionPurpose)).setText(purpose);
    }

    private void refreshPermissions() {
        showStatus(R.id.cameraRow, checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED);
        showStatus(R.id.notificationRow, getSystemService(NotificationManager.class)
                .areNotificationsEnabled());
    }

    private void showStatus(int id, boolean allowed) {
        TextView status = findViewById(id).findViewById(R.id.permissionStatus);
        status.setText(allowed ? R.string.allowed : R.string.not_allowed);
        status.setTextColor(getColor(allowed ? R.color.fixed_text : R.color.urgent_text));
    }

    private void managePermission(String permission, ActivityResultLauncher<String> launcher) {
        // Android reports no rationale both before the first prompt and after blocking requests.
        boolean deniedBefore = getPreferences(MODE_PRIVATE).getBoolean(permission, false);
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                || (deniedBefore && !shouldShowRequestPermissionRationale(permission))) {
            openSystemSettings(Build.VERSION.SDK_INT >= 33
                    && Manifest.permission.POST_NOTIFICATIONS.equals(permission));
        } else {
            launcher.launch(permission);
        }
    }

    private void permissionResult(String permission, boolean granted) {
        getPreferences(MODE_PRIVATE).edit().putBoolean(permission, !granted).apply();
        refreshPermissions();
    }

    private void openSystemSettings(boolean notifications) {
        if (notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                return;
            } catch (ActivityNotFoundException ignored) {
                // Some devices only provide the general app details page.
            }
        }
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, R.string.permission_settings_unavailable, Toast.LENGTH_LONG).show();
        }
    }
}
