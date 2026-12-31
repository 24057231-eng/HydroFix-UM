package com.ecocodelabs.hydrofixum.ticket;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** A fault report stored as one Firestore document in the tickets collection. */
public class Ticket {
    @DocumentId
    public String id;

    // Reporter and fault information supplied by Modules 1 and 2.
    public String reporterUid;
    public String faculty;
    public String building;
    public String floor;
    public String description;
    // Firestore document path: ticketPhotos/{ticketId}.
    public String photoPath;

    // Classification and estimates supplied by Module 3.
    public String facilityType;
    public String severity;
    public Double confidence;
    public Double estimatedDailyLiters;
    public Double estimatedDailyLitersMin;
    public Double estimatedDailyLitersMax;
    public String estimationBasis;
    public String recommendedPriority;
    public String reasoning;
    public Boolean isValidLeakIssue;
    public Boolean needsManualReview;
    public Boolean isFallback;

    // Ticket lifecycle and timestamps managed by Module 4.
    public String status;
    public Timestamp createdAt;
    public Timestamp updatedAt;
    public Timestamp inProgressAt;
    public Timestamp fixedAt;
    public String maintenanceNote;

    public Ticket() {
        // Firestore requires a public no-argument constructor.
    }
}
