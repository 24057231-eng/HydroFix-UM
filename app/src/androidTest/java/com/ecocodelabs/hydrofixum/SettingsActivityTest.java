package com.ecocodelabs.hydrofixum;

import android.Manifest;
import android.app.NotificationManager;
import android.content.pm.PackageManager;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class SettingsActivityTest {
    @Test
    public void settingsReflectStoredThemeAndAndroidPermissionsAfterRecreation() {
        try (ActivityScenario<SettingsActivity> scenario = ActivityScenario.launch(SettingsActivity.class)) {
            scenario.onActivity(this::checkSettings);
            scenario.recreate();
            scenario.onActivity(this::checkSettings);
        }
    }

    private void checkSettings(SettingsActivity activity) {
        RadioGroup theme = activity.findViewById(R.id.appearance);
        int mode = HydroFixApplication.themeMode(activity);
        int expected = mode == AppCompatDelegate.MODE_NIGHT_NO ? R.id.themeLight
                : mode == AppCompatDelegate.MODE_NIGHT_YES ? R.id.themeDark : R.id.themeSystem;
        assertEquals(expected, theme.getCheckedRadioButtonId());
        checkRow(activity, R.id.cameraRow, activity.checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED);
        checkRow(activity, R.id.notificationRow, activity.getSystemService(NotificationManager.class)
                .areNotificationsEnabled());
    }

    private void checkRow(SettingsActivity activity, int row, boolean allowed) {
        TextView status = activity.findViewById(row).findViewById(R.id.permissionStatus);
        assertEquals(activity.getString(allowed ? R.string.allowed : R.string.not_allowed),
                status.getText().toString());
    }
}
