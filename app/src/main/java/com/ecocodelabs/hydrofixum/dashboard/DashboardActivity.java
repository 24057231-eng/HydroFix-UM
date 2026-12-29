package com.ecocodelabs.hydrofixum.dashboard;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ecocodelabs.hydrofixum.R;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class DashboardActivity extends AppCompatActivity {
    private static final int MAX_RECENT_TICKETS = 5;
    private static final double MS_PER_HOUR = 60.0 * 60.0 * 1000.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        TicketDataSource source = new SampleTicketDataSource();
        List<TicketRecord> tickets = source.getTickets();
        showStats(DashboardCalculator.calculate(tickets));
        showRecentTickets(tickets);
    }

    private void showStats(DashboardStats stats) {
        TextView tvWaterSaved = findViewById(R.id.tvWaterSaved);
        TextView tvWaterLosing = findViewById(R.id.tvWaterLosing);
        TextView tvOpenCount = findViewById(R.id.tvOpenCount);
        TextView tvResolution = findViewById(R.id.tvResolution);
        TextView tvResolvedCount = findViewById(R.id.tvResolvedCount);
        TextView tvRepairTime = findViewById(R.id.tvRepairTime);
        ProgressBar pbResolution = findViewById(R.id.pbResolution);

        int total = stats.getFixedCount() + stats.getOpenCount();
        int percent = (int) Math.round(stats.getResolutionRate() * 100);

        tvWaterSaved.setText(String.format(Locale.US, "%,.0f L", stats.getSavedLiters()));
        tvWaterLosing.setText(String.format(Locale.US, "%,.1f", stats.getLosingLitersPerDay()));
        tvOpenCount.setText(stats.getOpenCount() == 1
                ? "1 open ticket"
                : stats.getOpenCount() + " open tickets");
        tvResolution.setText(String.format(Locale.US, "%d%%", percent));
        tvResolvedCount.setText(String.format(Locale.US, "%d of %d resolved",
                stats.getFixedCount(), total));
        tvRepairTime.setText(String.format(Locale.US, "%.1f h", stats.getMeanRepairHours()));
        pbResolution.setProgress(percent);
    }

    private void showRecentTickets(List<TicketRecord> tickets) {
        List<TicketRecord> newestFirst = new ArrayList<>(tickets);
        newestFirst.sort(Comparator.comparingLong(TicketRecord::getReportedAtMs).reversed());

        LinearLayout ticketList = findViewById(R.id.ticketList);
        int count = Math.min(newestFirst.size(), MAX_RECENT_TICKETS);

        for (int i = 0; i < count; i++) {
            TicketRecord ticket = newestFirst.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_ticket, ticketList, false);
            TextView tvFacility = row.findViewById(R.id.tvTicketFacility);
            TextView tvSeverity = row.findViewById(R.id.tvTicketSeverity);
            TextView tvStatus = row.findViewById(R.id.tvTicketStatus);

            tvFacility.setText(ticket.getFacility().getDisplayName());
            tvSeverity.setText(ticket.getSeverity().getDisplayName());

            if (ticket.isFixed()) {
                double hours = (ticket.getFixedAtMs() - ticket.getReportedAtMs()) / MS_PER_HOUR;
                tvStatus.setText(String.format(Locale.US, "Fixed in %.0f h", hours));
            } else {
                tvStatus.setText("Open");
                tvStatus.setTextColor(Color.parseColor("#B3261E"));
            }
            ticketList.addView(row);
        }
    }
}