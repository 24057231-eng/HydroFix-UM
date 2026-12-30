package com.ecocodelabs.hydrofixum.dashboard;

import com.ecocodelabs.hydrofixum.ai.WaterLossEstimator;

import java.util.List;

public final class DashboardCalculator {
    // Assumption: without the app, a leak runs for 7 days before repair
    public static final double BASELINE_REPAIR_HOURS = 7 * 24.0;
    private static final double MS_PER_HOUR = 60.0 * 60.0 * 1000.0;

    private DashboardCalculator() {
    }

    public static DashboardStats calculate(List<TicketRecord> tickets) {
        int fixedCount = 0;
        int openCount = 0;
        double savedLiters = 0.0;
        double losingLitersPerDay = 0.0;
        double totalRepairHours = 0.0;

        for (TicketRecord ticket : tickets) {
            if (ticket.isFixed()) {
                double repairHours =
                        (ticket.getFixedAtMs() - ticket.getReportedAtMs()) / MS_PER_HOUR;
                double hoursSaved = BASELINE_REPAIR_HOURS - repairHours;

                fixedCount++;
                totalRepairHours += repairHours;
                if (ticket.hasEstimate()) {
                    savedLiters += WaterLossEstimator.calculateTotalLiters(ticket.getDailyLiters(), hoursSaved);
                }
            } else {
                openCount++;
                if (ticket.hasEstimate()) losingLitersPerDay += ticket.getDailyLiters();
            }
        }

        int total = fixedCount + openCount;
        double resolutionRate = total == 0 ? 0.0 : (double) fixedCount / total;
        double meanRepairHours = fixedCount == 0 ? 0.0 : totalRepairHours / fixedCount;

        return new DashboardStats(fixedCount, openCount, savedLiters,
                losingLitersPerDay, resolutionRate, meanRepairHours);
    }
}
