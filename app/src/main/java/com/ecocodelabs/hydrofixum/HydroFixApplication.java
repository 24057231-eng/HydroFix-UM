package com.ecocodelabs.hydrofixum;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

public class HydroFixApplication extends Application {
    private static final String PREFERENCES = "appearance";
    private static final String THEME = "theme";

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(themeMode(this));
    }

    static int themeMode(Context context) {
        return context.getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                .getInt(THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    static void setThemeMode(Context context, int mode) {
        context.getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit().putInt(THEME, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }
}
