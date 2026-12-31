package com.ecocodelabs.hydrofixum.ticket;

import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.FieldValue;

import java.util.HashMap;
import java.util.Map;

/** The shared Firestore contract. Document IDs are assigned by the repository. */
final class TicketFields {
    static final String COLLECTION = "tickets";
    static final String PHOTO_COLLECTION = "ticketPhotos";
    static final String REPORTER_UID = "reporterUid";

    private TicketFields() {
    }

    static Map<String, Object> newReport(Ticket draft, String photoPath) {
        Map<String, Object> fields = reportDetails(draft, photoPath);
        fields.put("status", TicketStatus.PENDING.name());
        fields.put("createdAt", FieldValue.serverTimestamp());
        fields.put("updatedAt", FieldValue.serverTimestamp());
        fields.put("inProgressAt", null);
        fields.put("fixedAt", null);
        fields.put("maintenanceNote", "");
        return fields;
    }

    static Map<String, Object> reportDetails(Ticket draft, String photoPath) {
        Map<String, Object> fields = new HashMap<>();
        fields.put(REPORTER_UID, draft.reporterUid);
        fields.put("faculty", draft.faculty);
        fields.put("building", draft.building);
        fields.put("floor", draft.floor);
        fields.put("description", draft.description);
        fields.put("photoPath", photoPath);
        fields.put("facilityType", draft.facilityType);
        fields.put("severity", draft.severity);
        fields.put("confidence", draft.confidence);
        fields.put("estimatedDailyLiters", draft.estimatedDailyLiters);
        fields.put("estimatedDailyLitersMin", draft.estimatedDailyLitersMin);
        fields.put("estimatedDailyLitersMax", draft.estimatedDailyLitersMax);
        fields.put("estimationBasis", draft.estimationBasis);
        fields.put("recommendedPriority", draft.recommendedPriority);
        fields.put("reasoning", draft.reasoning);
        fields.put("isValidLeakIssue", draft.isValidLeakIssue);
        fields.put("needsManualReview", draft.needsManualReview);
        fields.put("isFallback", draft.isFallback);
        return fields;
    }

    static Map<String, Object> transition(TicketStatus previous, TicketStatus next, String note) {
        if (previous == null || !previous.canTransitionTo(next)) {
            throw new IllegalArgumentException("Invalid ticket status transition.");
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("status", next.name());
        fields.put("updatedAt", FieldValue.serverTimestamp());
        fields.put(next == TicketStatus.IN_PROGRESS ? "inProgressAt" : "fixedAt",
                FieldValue.serverTimestamp());
        fields.put("maintenanceNote", note == null ? "" : note.trim());
        return fields;
    }

    static Map<String, Object> newPhoto(String uid, byte[] jpeg) {
        Map<String, Object> photo = new HashMap<>();
        photo.put(REPORTER_UID, uid);
        photo.put("image", Blob.fromBytes(jpeg));
        photo.put("contentType", "image/jpeg");
        photo.put("createdAt", FieldValue.serverTimestamp());
        return photo;
    }

    static String photoPath(String ticketId) {
        return PHOTO_COLLECTION + "/" + ticketId;
    }
}
