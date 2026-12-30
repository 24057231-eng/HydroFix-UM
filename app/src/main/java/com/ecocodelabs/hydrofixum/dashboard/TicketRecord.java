package com.ecocodelabs.hydrofixum.dashboard;

import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.ecocodelabs.hydrofixum.ticket.Ticket;
import com.ecocodelabs.hydrofixum.ticket.TicketStatus;

public class TicketRecord {
    private final FacilityType facility;
    private final LeakSeverity severity;
    private final Double dailyLiters;
    private final long reportedAtMs;
    private final Long fixedAtMs; // null = not fixed yet

    public TicketRecord(FacilityType facility, LeakSeverity severity,
                        double dailyLiters, long reportedAtMs, Long fixedAtMs) {
        this(facility, severity, Double.valueOf(dailyLiters), reportedAtMs, fixedAtMs);
    }

    private TicketRecord(FacilityType facility, LeakSeverity severity,
                         Double dailyLiters, long reportedAtMs, Long fixedAtMs) {
        this.facility = facility;
        this.severity = severity;
        this.dailyLiters = dailyLiters;
        this.reportedAtMs = reportedAtMs;
        this.fixedAtMs = fixedAtMs;
    }

    public FacilityType getFacility() {
        return facility;
    }

    public LeakSeverity getSeverity() {
        return severity;
    }

    public double getDailyLiters() {
        return dailyLiters;
    }

    public boolean hasEstimate() {
        return dailyLiters != null && Double.isFinite(dailyLiters) && dailyLiters >= 0;
    }

    /** The shared ticket lifecycle supplies the report and repair dates. */
    public static TicketRecord fromTicket(Ticket ticket) {
        TicketStatus status = TicketStatus.fromCode(ticket.status);
        if (ticket.createdAt == null || status == null) return null;
        long reported = ticket.createdAt.toDate().getTime();
        Long fixed = ticket.fixedAt == null ? null : ticket.fixedAt.toDate().getTime();
        if ((status == TicketStatus.FIXED) != (fixed != null) || (fixed != null && fixed < reported)) {
            return null;
        }
        return new TicketRecord(FacilityType.fromCode(ticket.facilityType),
                LeakSeverity.fromCode(ticket.severity), ticket.estimatedDailyLiters, reported, fixed);
    }

    public long getReportedAtMs() {
        return reportedAtMs;
    }

    public Long getFixedAtMs() {
        return fixedAtMs;
    }

    public boolean isFixed() {
        return fixedAtMs != null;
    }
}
