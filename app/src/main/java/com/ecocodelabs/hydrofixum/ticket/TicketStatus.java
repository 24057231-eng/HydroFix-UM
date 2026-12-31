package com.ecocodelabs.hydrofixum.ticket;

public enum TicketStatus {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    FIXED("Fixed");

    private final String displayName;

    TicketStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static TicketStatus fromCode(String code) {
        for (TicketStatus status : values()) {
            if (status.name().equals(code)) {
                return status;
            }
        }
        return null;
    }

    public boolean canTransitionTo(TicketStatus nextStatus) {
        return (this == PENDING && nextStatus == IN_PROGRESS)
                || (this == IN_PROGRESS && nextStatus == FIXED);
    }
}
