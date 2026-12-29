package com.ecocodelabs.hydrofixum.dashboard;

import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.ecocodelabs.hydrofixum.ai.WaterLossEstimator;

import java.util.ArrayList;
import java.util.List;

public class SampleTicketDataSource implements TicketDataSource {
    private static final long HOUR_MS = 60L * 60L * 1000L;

    @Override
    public List<TicketRecord> getTickets() {
        long now = System.currentTimeMillis();
        List<TicketRecord> tickets = new ArrayList<>();

        // Burst pipe: reported 72 h ago, fixed 12 h later
        tickets.add(makeTicket(FacilityType.PIPE, LeakSeverity.SEVERE_OR_BURST,
                now - 72 * HOUR_MS, now - 60 * HOUR_MS));

        // Leaking tap: reported 96 h ago, fixed 48 h later
        tickets.add(makeTicket(FacilityType.TAP, LeakSeverity.MODERATE_LEAK,
                now - 96 * HOUR_MS, now - 48 * HOUR_MS));

        // Toilet seepage: reported 24 h ago, not fixed
        tickets.add(makeTicket(FacilityType.TOILET, LeakSeverity.MINOR_DRIP,
                now - 24 * HOUR_MS, null));

        return tickets;
    }

    private TicketRecord makeTicket(FacilityType facility, LeakSeverity severity,
                                    long reportedAtMs, Long fixedAtMs) {
        double dailyLiters = WaterLossEstimator.estimate(facility, severity).getNominalDailyLiters();
        return new TicketRecord(facility, severity, dailyLiters, reportedAtMs, fixedAtMs);
    }
}