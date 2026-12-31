package com.ecocodelabs.hydrofixum.ticket;

import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakAnalysisResult;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.ecocodelabs.hydrofixum.ai.WaterLossEstimator;

/** Bridges the final report choices and Module 3 analysis to the shared Ticket model. */
public final class TicketDraft {
    private TicketDraft() {
    }

    public static Ticket create(String uid, String faculty, String floor, String description,
                                FacilityType facility, LeakSeverity severity, LeakAnalysisResult analysis) {
        Ticket ticket = new Ticket();
        ticket.reporterUid = uid;
        ticket.faculty = faculty;
        ticket.floor = floor;
        ticket.description = description.trim();
        if (ticket.description.isEmpty()) {
            ticket.description = facility.getDisplayName() + " on " + floor;
        }
        ticket.facilityType = facility.getCode();
        ticket.severity = severity.getCode();
        boolean sameClassification = analysis != null
                && analysis.getFacilityType() == facility && analysis.getSeverity() == severity;
        boolean confirmedAnalysis = sameClassification && !analysis.isFallback();
        ticket.confidence = sameClassification ? analysis.getConfidence() : null;
        ticket.isFallback = analysis == null || analysis.isFallback();
        ticket.needsManualReview = !confirmedAnalysis || analysis.isNeedsManualReview();
        ticket.isValidLeakIssue = confirmedAnalysis ? analysis.isValidLeakIssue() : severity.isActionableIssue();
        ticket.recommendedPriority = confirmedAnalysis ? analysis.getRecommendedPriority() : severity.getDefaultPriority();
        ticket.reasoning = sameClassification ? analysis.getReasoning() : "Reporter-selected classification; maintenance review required.";
        if (severity != LeakSeverity.UNKNOWN && confirmedAnalysis) {
            ticket.estimatedDailyLiters = analysis.getEstimatedDailyLiters();
            ticket.estimatedDailyLitersMin = analysis.getEstimatedDailyLitersMin();
            ticket.estimatedDailyLitersMax = analysis.getEstimatedDailyLitersMax();
            ticket.estimationBasis = analysis.getEstimationBasis();
        } else if (severity != LeakSeverity.UNKNOWN) {
            WaterLossEstimator.Estimate estimate = WaterLossEstimator.estimate(facility, severity);
            ticket.estimatedDailyLiters = estimate.getNominalDailyLiters();
            ticket.estimatedDailyLitersMin = estimate.getMinDailyLiters();
            ticket.estimatedDailyLitersMax = estimate.getMaxDailyLiters();
            ticket.estimationBasis = estimate.getFormulaBasis();
        }
        return ticket;
    }
}
