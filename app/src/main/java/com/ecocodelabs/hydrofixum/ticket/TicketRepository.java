package com.ecocodelabs.hydrofixum.ticket;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/** All ticket reads, creates and lifecycle changes use the same collection and schema. */
public final class TicketRepository {
    /** Decimal KB limit. Valid JPEGs must be strictly smaller than 300,000 bytes. */
    public static final int MAX_PHOTO_BYTES = 300_000;
    private final FirebaseAuth auth;
    private final FirebaseFirestore database;

    public TicketRepository(FirebaseAuth auth) {
        this.auth = auth;
        // Use the same Firebase app for Authentication and Firestore. In production
        // the caller always supplies the SDK's default FirebaseAuth instance.
        database = FirebaseFirestore.getInstance(auth.getApp());
    }

    public String allocateId() {
        return database.collection(TicketFields.COLLECTION).document().getId();
    }

    public ListenerRegistration listenTickets(String uid, boolean admin, EventListener<QuerySnapshot> listener) {
        return scopedQuery(uid, admin).addSnapshotListener(MetadataChanges.INCLUDE, listener);
    }

    public Task<QuerySnapshot> changedTickets(String uid, boolean admin, Timestamp since) {
        Query scoped = scopedQuery(uid, admin);
        Task<QuerySnapshot> indexed = scoped.whereGreaterThanOrEqualTo("updatedAt", since).get(Source.SERVER);
        if (admin) return indexed;
        return indexed.continueWithTask(task -> {
            if (task.isSuccessful()) return Tasks.forResult(task.getResult());
            Exception error = task.getException();
            // During project setup an index can still be building. A personal query remains
            // authorised and the notification checkpoint ignores older ticket events.
            if (error instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                    && isCurrentUser(uid)) {
                return scoped.get(Source.SERVER);
            }
            return Tasks.forException(error == null ? new IllegalStateException("Ticket refresh cancelled.") : error);
        });
    }

    private Query scopedQuery(String uid, boolean admin) {
        Query query = database.collection(TicketFields.COLLECTION);
        if (!admin) query = query.whereEqualTo(TicketFields.REPORTER_UID, uid);
        return query;
    }

    public ListenerRegistration listenTicket(String id, EventListener<DocumentSnapshot> listener) {
        return document(id).addSnapshotListener(MetadataChanges.INCLUDE, listener);
    }

    public static Ticket readTicket(DocumentSnapshot document) {
        return document.toObject(Ticket.class);
    }

    /** Atomically creates both documents, or verifies an already committed identical retry. */
    public Task<String> submitReport(String id, Ticket draft, byte[] jpeg) {
        if (!isCurrentUser(draft.reporterUid)) {
            return Tasks.forException(new IllegalStateException("Sign in again to submit this report."));
        }
        if (!validPhoto(jpeg)) {
            return Tasks.forException(new IllegalArgumentException("JPEG photos must be smaller than 300 KB."));
        }
        DocumentReference document = document(id);
        DocumentReference photo = photoDocument(id);
        String path = TicketFields.photoPath(id);
        // Both documents are created by one atomic batch. Security rules forbid overwriting
        // either document, so competing submissions cannot create duplicates or orphans.
        return document.get(Source.SERVER).continueWithTask(check -> {
            if (!check.isSuccessful()) return Tasks.forException(check.getException());
            DocumentSnapshot existing = check.getResult();
            if (existing.exists()) {
                return confirmReport(existing, photo, draft, path, jpeg,
                        new IllegalStateException("Ticket ID is already in use."));
            }
            if (!isCurrentUser(draft.reporterUid)) {
                return Tasks.forException(new IllegalStateException("Account changed during submission."));
            }
            WriteBatch batch = database.batch();
            batch.set(document, TicketFields.newReport(draft, path));
            batch.set(photo, TicketFields.newPhoto(draft.reporterUid, jpeg));
            return batch.commit().continueWithTask(write -> {
                if (write.isSuccessful()) return Tasks.forResult(id);
                // Reconcile an uncertain acknowledgement or concurrent identical retry.
                Exception failure = write.getException();
                if (!isCurrentUser(draft.reporterUid)) return Tasks.forException(failure);
                return document.get(Source.SERVER).continueWithTask(read -> {
                    if (!read.isSuccessful()) return Tasks.forException(failure);
                    return confirmReport(read.getResult(), photo, draft, path, jpeg, failure);
                });
            });
        });
    }

    private Task<String> confirmReport(DocumentSnapshot existing, DocumentReference photo, Ticket draft,
                                       String path, byte[] jpeg, Exception failure) {
        if (!isCurrentUser(draft.reporterUid) || !matchesReport(existing, draft, path)) {
            return Tasks.forException(failure);
        }
        return photo.get(Source.SERVER).continueWithTask(read -> {
            if (read.isSuccessful() && isCurrentUser(draft.reporterUid)
                    && matchesPhoto(read.getResult(), draft.reporterUid, jpeg)) {
                return Tasks.forResult(existing.getId());
            }
            return Tasks.forException(failure);
        });
    }

    private static boolean validPhoto(byte[] jpeg) {
        return jpeg != null && jpeg.length >= 4 && jpeg.length < MAX_PHOTO_BYTES
                && (jpeg[0] & 0xff) == 0xff && (jpeg[1] & 0xff) == 0xd8
                && (jpeg[jpeg.length - 2] & 0xff) == 0xff && (jpeg[jpeg.length - 1] & 0xff) == 0xd9;
    }

    private static boolean matchesPhoto(DocumentSnapshot photo, String uid, byte[] jpeg) {
        if (!photo.exists() || !uid.equals(photo.getString(TicketFields.REPORTER_UID))
                || !"image/jpeg".equals(photo.getString("contentType"))) return false;
        Blob image = photo.getBlob("image");
        return image != null && Arrays.equals(jpeg, image.toBytes());
    }

    private boolean matchesReport(DocumentSnapshot existing, Ticket draft, String path) {
        if (!existing.exists()) return false;
        for (Map.Entry<String, Object> field : TicketFields.reportDetails(draft, path).entrySet()) {
            Object expected = field.getValue();
            Object actual = existing.get(field.getKey());
            if (expected instanceof Number && actual instanceof Number) {
                if (Double.compare(((Number) expected).doubleValue(), ((Number) actual).doubleValue()) != 0) {
                    return false;
                }
            } else if (!Objects.equals(expected, actual)) {
                return false;
            }
        }
        return true;
    }

    public Task<byte[]> loadPhoto(Ticket ticket) {
        String path = TicketFields.photoPath(ticket.id);
        if (!path.equals(ticket.photoPath)) {
            return Tasks.forException(new IllegalArgumentException("Photo path unavailable."));
        }
        return photoDocument(ticket.id).get(Source.SERVER).continueWithTask(task -> {
            if (!task.isSuccessful()) return Tasks.forException(task.getException());
            DocumentSnapshot photo = task.getResult();
            if (!photo.exists() || !Objects.equals(ticket.reporterUid, photo.getString(TicketFields.REPORTER_UID))
                    || !"image/jpeg".equals(photo.getString("contentType"))) {
                return Tasks.forException(new IllegalStateException("Photo unavailable."));
            }
            Blob image = photo.getBlob("image");
            byte[] bytes = image == null ? null : image.toBytes();
            if (!validPhoto(bytes)) return Tasks.forException(new IllegalStateException("Invalid photo."));
            return Tasks.forResult(bytes);
        });
    }

    public Task<Void> updateStatus(String id, TicketStatus expected, TicketStatus next, String note) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return Tasks.forException(new IllegalStateException("Sign in again."));
        return user.getIdToken(false).continueWithTask(token -> {
            if (!token.isSuccessful()) return Tasks.forException(token.getException());
            if (!isCurrentUser(user.getUid()) || !Boolean.TRUE.equals(token.getResult().getClaims().get("admin"))) {
                return Tasks.forException(new IllegalStateException("Maintenance access is required."));
            }
            DocumentReference document = document(id);
            return database.runTransaction(transaction -> {
                if (!isCurrentUser(user.getUid())) throw new IllegalStateException("Account changed during update.");
                DocumentSnapshot snapshot = transaction.get(document);
                TicketStatus previous = TicketStatus.fromCode(snapshot.getString("status"));
                if (previous != expected || previous == null || !previous.canTransitionTo(next)) {
                    throw new IllegalStateException("Ticket status has changed. Refresh and try again.");
                }
                transaction.update(document, TicketFields.transition(previous, next, note));
                return null;
            });
        });
    }

    private DocumentReference document(String id) {
        return database.collection(TicketFields.COLLECTION).document(id);
    }

    private DocumentReference photoDocument(String id) {
        return database.collection(TicketFields.PHOTO_COLLECTION).document(id);
    }

    private boolean isCurrentUser(String uid) {
        FirebaseUser user = auth.getCurrentUser();
        return user != null && user.getUid().equals(uid);
    }
}
