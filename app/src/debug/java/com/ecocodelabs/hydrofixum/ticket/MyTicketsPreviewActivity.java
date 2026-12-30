package com.ecocodelabs.hydrofixum.ticket;

import android.os.Bundle;
import android.content.Intent;
import android.widget.TextView;

import com.ecocodelabs.hydrofixum.R;
import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.ecocodelabs.hydrofixum.ai.WaterLossEstimator;
import com.google.firebase.Timestamp;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

/** Debug-only sample reports for viewing Module 4 without a Firebase connection. */
public class MyTicketsPreviewActivity extends MyTicketsActivity {
    private static final long MILLIS_PER_HOUR = 60L * 60L * 1000L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView subtitle = findViewById(R.id.ticketsSubtitle);
        subtitle.setText(R.string.tickets_preview_subtitle);
        showTickets(createSampleTickets());
    }

    @Override
    protected void openPreviewTicket(Ticket ticket) {
        startActivity(new Intent(this, TicketDetailPreviewActivity.class)
                .putExtra(TicketDetailActivity.EXTRA_TICKET_ID, ticket.id));
    }

    static List<Ticket> createSampleTickets() {
        return Arrays.asList(
                sampleTicket("sample-001", "FSKTM", "Block A", "Ground floor",
                        "Tap leaking continuously near the restroom.", FacilityType.TAP,
                        LeakSeverity.MINOR_DRIP, TicketStatus.PENDING, 2),
                sampleTicket("sample-002", "KK12", "Block B", "Level 2",
                        "Water dispenser is out of service.", FacilityType.WATER_DISPENSER,
                        LeakSeverity.BROKEN_DISPENSER, TicketStatus.IN_PROGRESS, 7),
                sampleTicket("sample-003", "Faculty of Engineering", "Block C", "Level 1",
                        "Water is spraying from a damaged pipe joint.", FacilityType.PIPE,
                        LeakSeverity.SEVERE_OR_BURST, TicketStatus.PENDING, 12),
                sampleTicket("sample-004", "KK5", "Block A", "Ground floor",
                        "Toilet cistern has a steady trickle.", FacilityType.TOILET,
                        LeakSeverity.MODERATE_LEAK, TicketStatus.FIXED, 30),
                sampleTicket("sample-005", "UM Main Library", "Main building", "Level 1",
                        "Washroom tap drips after being closed.", FacilityType.TAP,
                        LeakSeverity.MINOR_DRIP, TicketStatus.FIXED, 50)
        );
    }

    private static Ticket sampleTicket(String id, String faculty, String building, String floor,
                                String description, FacilityType facility, LeakSeverity severity,
                                TicketStatus status, long hoursAgo) {
        Ticket ticket = new Ticket();
        ticket.id = id;
        ticket.reporterUid = "sample-user";
        ticket.faculty = faculty;
        ticket.building = building;
        ticket.floor = floor;
        ticket.description = description;
        ticket.facilityType = facility.getCode();
        ticket.severity = severity.getCode();
        ticket.recommendedPriority = severity.getDefaultPriority();
        ticket.status = status.name();

        WaterLossEstimator.Estimate estimate = WaterLossEstimator.estimate(facility, severity);
        ticket.estimatedDailyLiters = estimate.getNominalDailyLiters();
        ticket.estimatedDailyLitersMin = estimate.getMinDailyLiters();
        ticket.estimatedDailyLitersMax = estimate.getMaxDailyLiters();
        ticket.estimationBasis = estimate.getFormulaBasis();

        long reportedAt = System.currentTimeMillis() - hoursAgo * MILLIS_PER_HOUR;
        ticket.createdAt = new Timestamp(new Date(reportedAt));
        ticket.updatedAt = ticket.createdAt;
        if (status == TicketStatus.IN_PROGRESS || status == TicketStatus.FIXED) {
            ticket.inProgressAt = new Timestamp(new Date(reportedAt + MILLIS_PER_HOUR));
            ticket.updatedAt = ticket.inProgressAt;
        }
        if (status == TicketStatus.FIXED) {
            ticket.fixedAt = new Timestamp(new Date(reportedAt + 4L * MILLIS_PER_HOUR));
            ticket.updatedAt = ticket.fixedAt;
        }
        return ticket;
    }
}
