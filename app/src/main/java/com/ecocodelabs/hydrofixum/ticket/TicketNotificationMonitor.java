package com.ecocodelabs.hydrofixum.ticket;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Collections;
import java.util.List;

/** Persists a server-time cursor so background and foreground alerts share one baseline. */
public final class TicketNotificationMonitor {
    private static final String PREFERENCES = "hydrofix_ticket_notification_checkpoint";

    private TicketNotificationMonitor() {
    }

    public static synchronized void confirmed(Context context, String uid, boolean admin, List<Ticket> tickets) {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (current == null || !uid.equals(current.getUid())) return;
        SharedPreferences preferences = preferences(context);
        String key = accountKey(uid);
        TicketNotificationCheckpoint previous = read(preferences, key, admin);
        TicketNotificationCheckpoint.Observation observation = TicketNotificationCheckpoint.observe(previous, uid, admin, tickets);
        TicketNotifications.publish(context, uid, observation.updates);
        preferences.edit().putBoolean(key + "_admin", admin)
                .putLong(key + "_seconds", observation.checkpoint.through.getSeconds())
                .putInt(key + "_nanos", observation.checkpoint.through.getNanoseconds())
                .putStringSet(key + "_boundary", observation.checkpoint.boundary).apply();
    }

    static synchronized Timestamp cursor(Context context, String uid, boolean admin) {
        TicketNotificationCheckpoint checkpoint = read(preferences(context), accountKey(uid), admin);
        return checkpoint == null ? null : checkpoint.through;
    }

    public static synchronized void clear(Context context, String uid) {
        if (uid == null) return;
        String key = accountKey(uid);
        preferences(context).edit().remove(key + "_admin").remove(key + "_seconds")
                .remove(key + "_nanos").remove(key + "_boundary").apply();
    }

    private static TicketNotificationCheckpoint read(SharedPreferences preferences, String key, boolean admin) {
        if (!preferences.contains(key + "_seconds") || preferences.getBoolean(key + "_admin", false) != admin) return null;
        Timestamp through = new Timestamp(preferences.getLong(key + "_seconds", 0), preferences.getInt(key + "_nanos", 0));
        return new TicketNotificationCheckpoint(through, preferences.getStringSet(key + "_boundary", Collections.emptySet()));
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    private static String accountKey(String uid) {
        return FirebaseApp.getInstance().getOptions().getProjectId() + "|" + uid;
    }
}
