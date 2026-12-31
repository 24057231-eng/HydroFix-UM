package com.ecocodelabs.hydrofixum.ticket;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.Operation;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** Spark-compatible, best-effort background checks of changed ticket metadata. */
public class TicketNotificationWorker extends Worker {
    static final String WORK_NAME = "hydrofix_ticket_notifications";

    public TicketNotificationWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    public static Operation schedule(Context context, String uid) {
        if (!TicketNotifications.notificationsAllowed(context)) {
            return cancel(context);
        }
        String project = FirebaseApp.getInstance().getOptions().getProjectId();
        Data input = new Data.Builder().putString("uid", uid).putString("project", project).build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(TicketNotificationWorker.class, 30, TimeUnit.MINUTES)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(input).build();
        return WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request);
    }

    public static Operation cancel(Context context) {
        return WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        FirebaseApp app = FirebaseApp.initializeApp(context);
        if (app == null || !TicketNotifications.notificationsAllowed(context)
                || !String.valueOf(app.getOptions().getProjectId()).equals(getInputData().getString("project"))) return Result.success();
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        String uid = getInputData().getString("uid");
        if (user == null || !user.getUid().equals(uid)) return Result.success();
        try {
            boolean admin = Boolean.TRUE.equals(Tasks.await(user.getIdToken(false), 15, TimeUnit.SECONDS).getClaims().get("admin"));
            Timestamp since = TicketNotificationMonitor.cursor(context, uid, admin);
            // The initial foreground snapshot establishes a baseline without historical alerts.
            if (since == null) return Result.success();
            TicketRepository repository = new TicketRepository(auth);
            QuerySnapshot snapshot = Tasks.await(repository.changedTickets(uid, admin, since), 30, TimeUnit.SECONDS);
            List<Ticket> tickets = new ArrayList<>();
            for (DocumentSnapshot document : snapshot.getDocuments()) {
                try {
                    Ticket ticket = TicketRepository.readTicket(document);
                    if (ticket != null) tickets.add(ticket);
                } catch (RuntimeException malformed) {
                    // A historical malformed ticket should not prevent other alerts.
                }
            }
            if (!isStopped()) TicketNotificationMonitor.confirmed(context, uid, admin, tickets);
            return Result.success();
        } catch (ExecutionException failed) {
            Throwable cause = failed.getCause();
            if (cause instanceof FirebaseFirestoreException) {
                FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) cause).getCode();
                // Repeatedly querying with invalid permissions or a missing index would waste quota.
                if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED || code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) return Result.success();
            }
            return Result.retry();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Result.retry();
        } catch (Exception unavailable) {
            return Result.retry();
        }
    }
}
