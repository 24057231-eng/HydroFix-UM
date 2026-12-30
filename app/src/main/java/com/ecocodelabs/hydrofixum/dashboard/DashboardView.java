package com.ecocodelabs.hydrofixum.dashboard;

import android.content.res.ColorStateList;
import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.ScrollView;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.core.widget.TextViewCompat;

import com.ecocodelabs.hydrofixum.R;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class DashboardView extends ScrollView {
    private static final int MAX_RECENT_TICKETS = 5;
    private static final double MS_PER_HOUR = 60.0 * 60.0 * 1000.0;

    public DashboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();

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
            View row = LayoutInflater.from(getContext()).inflate(R.layout.item_ticket, ticketList, false);
            TextView tvFacility = row.findViewById(R.id.tvTicketFacility);
            TextView tvSeverity = row.findViewById(R.id.tvTicketSeverity);
            TextView tvStatus = row.findViewById(R.id.tvTicketStatus);

            tvFacility.setText(ticket.getFacility().getDisplayName());
            tvSeverity.setText(ticket.getSeverity().getDisplayName());

            switch (ticket.getSeverity()) {
                case MINOR_DRIP:
                    styleBadge(tvSeverity, R.color.status_pending, R.color.status_pending_bg, R.color.pending_text);
                    break;
                case MODERATE_LEAK:
                    styleBadge(tvSeverity, R.color.status_progress, R.color.status_progress_bg, R.color.progress_text);
                    break;
                case SEVERE_OR_BURST:
                    styleBadge(tvSeverity, R.color.status_urgent, R.color.status_urgent_bg, R.color.urgent_text);
                    break;
                default:
                    styleBadge(tvSeverity, R.color.text_secondary, R.color.bg_off_white, R.color.text_primary);
            }

            if (ticket.isFixed()) {
                double hours = (ticket.getFixedAtMs() - ticket.getReportedAtMs()) / MS_PER_HOUR;
                tvStatus.setText(getContext().getString(R.string.ticket_fixed, hours));
                styleBadge(tvStatus, R.color.status_fixed, R.color.status_fixed_bg, R.color.fixed_text);
            } else {
                tvStatus.setText(R.string.ticket_open);
                styleBadge(tvStatus, R.color.status_pending, R.color.status_pending_bg, R.color.pending_text);
            }
            ticketList.addView(row);
        }
    }

    private void styleBadge(TextView view, @ColorRes int accent,
                            @ColorRes int background, @ColorRes int foreground) {
        TextViewCompat.setCompoundDrawableTintList(view, ColorStateList.valueOf(getContext().getColor(accent)));
        view.setBackgroundTintList(ColorStateList.valueOf(getContext().getColor(background)));
        view.setTextColor(getContext().getColor(foreground));
    }
}
