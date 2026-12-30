package com.ecocodelabs.hydrofixum.dashboard;

import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;

public class TicketRecord {
    private final FacilityType facility;
    private final LeakSeverity severity;
    private final double dailyLiters;
    private final long reportedAtMs;
    private final Long fixedAtMs; // null = not fixed yet

    public TicketRecord(FacilityType facility, LeakSeverity severity,
                        double dailyLiters, long reportedAtMs, Long fixedAtMs) {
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