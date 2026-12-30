package com.ecocodelabs.hydrofixum.ticket;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.core.app.NotificationCompat;

import com.ecocodelabs.hydrofixum.R;
import com.google.firebase.FirebaseApp;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Displays local Android alerts from confirmed Firestore ticket events. */
public final class TicketNotifications {
    private static final String CHANNEL = "ticket_updates";
    private static final String TAG_PREFIX = "hydrofix-ticket-";
    private static final String DELIVERED_EVENTS = "hydrofix_ticket_notification_events";
    private TicketNotifications() {
    }

    public static final class Update {
        public final String id;
        public final TicketStatus status;
        public final boolean urgent;

        Update(String id, TicketStatus status, boolean urgent) {
            this.id = id;
            this.status = status;
            this.urgent = urgent;
        }
    }

    static boolean notificationsAllowed(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33
                || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED);
    }

    public static synchronized void publish(Context context, String uid, List<Update> updates) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    context.getString(R.string.tickets_notification_channel), NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(context.getString(R.string.tickets_notification_channel_desc));
            manager.createNotificationChannel(channel);
        }
        if (!notificationsAllowed(context) || updates.isEmpty()) return;
        String project = FirebaseApp.getInstance().getOptions().getProjectId();
        SharedPreferences delivered = context.getSharedPreferences(DELIVERED_EVENTS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        SharedPreferences.Editor expiry = delivered.edit();
        for (Map.Entry<String, ?> entry : delivered.getAll().entrySet()) {
            if (entry.getValue() instanceof Long && now - (Long) entry.getValue() > TimeUnit.DAYS.toMillis(7)) {
                expiry.remove(entry.getKey());
            }
        }
        expiry.apply();
        for (Update update : updates) {
            String prefix = project + "|" + uid + "|" + update.id + "|";
            String key = prefix + (update.urgent ? "URGENT" : update.status.name());
            if (delivered.contains(key)) continue;
            if (!update.urgent && update.status == TicketStatus.IN_PROGRESS && delivered.contains(prefix + "FIXED")) continue;
            Intent intent = TicketDetailActivity.intent(context, update.id);
            // Distinct intents for each ticket even when their integer hashes collide.
            intent.setData(android.net.Uri.fromParts("hydrofix-ticket", update.id, null));
            PendingIntent pending = PendingIntent.getActivity(context, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String title = update.urgent ? context.getString(R.string.tickets_notification_urgent)
                    : context.getString(R.string.tickets_notification_status, update.status.getDisplayName());
            manager.notify(TAG_PREFIX + update.id, update.urgent ? 1 : 0,
                    new NotificationCompat.Builder(context, CHANNEL)
                            .setSmallIcon(R.drawable.ic_water_drop)
                            .setContentTitle(title)
                            .setContentText(context.getString(R.string.tickets_notification_body))
                            .setContentIntent(pending)
                            .setAutoCancel(true)
                            .setPriority(update.urgent ? NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT)
                            .build());
            delivered.edit().putLong(key, now).apply();
        }
    }

    public static void dismiss(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        for (StatusBarNotification notification : manager.getActiveNotifications()) {
            if (notification.getTag() != null && notification.getTag().startsWith(TAG_PREFIX)) {
                manager.cancel(notification.getTag(), notification.getId());
            }
        }
    }
}
