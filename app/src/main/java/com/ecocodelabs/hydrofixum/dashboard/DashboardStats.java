package com.ecocodelabs.hydrofixum.dashboard;

public class DashboardStats {
    private final int fixedCount;
    private final int openCount;
    private final double savedLiters;
    private final double losingLitersPerDay;
    private final double resolutionRate;
    private final double meanRepairHours;

    public DashboardStats(int fixedCount, int openCount, double savedLiters,
                          double losingLitersPerDay, double resolutionRate,
                          double meanRepairHours) {
        this.fixedCount = fixedCount;
        this.openCount = openCount;
        this.savedLiters = savedLiters;
        this.losingLitersPerDay = losingLitersPerDay;
        this.resolutionRate = resolutionRate;
        this.meanRepairHours = meanRepairHours;
    }

    public int getFixedCount() {
        return fixedCount;
    }

    public int getOpenCount() {
        return openCount;
    }

    public double getSavedLiters() {
        return savedLiters;
    }

    public double getLosingLitersPerDay() {
        return losingLitersPerDay;
    }

    public double getResolutionRate() {
        return resolutionRate;
    }

    public double getMeanRepairHours() {
        return meanRepairHours;
    }
}