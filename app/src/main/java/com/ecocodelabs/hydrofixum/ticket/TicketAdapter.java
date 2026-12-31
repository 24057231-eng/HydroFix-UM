package com.ecocodelabs.hydrofixum.ticket;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ecocodelabs.hydrofixum.R;
import com.ecocodelabs.hydrofixum.ai.FacilityType;
import com.ecocodelabs.hydrofixum.ai.LeakSeverity;
import com.google.android.material.chip.Chip;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class TicketAdapter extends RecyclerView.Adapter<TicketAdapter.TicketViewHolder> {
    private final List<Ticket> tickets = new ArrayList<>();
    private final Consumer<Ticket> onTicketClick;

    public TicketAdapter(Consumer<Ticket> onTicketClick) {
        this.onTicketClick = onTicketClick;
    }

    public void submitTickets(List<Ticket> updatedTickets) {
        tickets.clear();
        tickets.addAll(updatedTickets);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TicketViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View item = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tracking_ticket, parent, false);
        return new TicketViewHolder(item);
    }

    @Override
    public void onBindViewHolder(@NonNull TicketViewHolder holder, int position) {
        Ticket ticket = tickets.get(position);
        holder.bind(ticket);
        holder.itemView.setOnClickListener(onTicketClick == null ? null : view -> onTicketClick.accept(ticket));
        holder.itemView.setFocusable(onTicketClick != null);
    }

    @Override
    public int getItemCount() {
        return tickets.size();
    }

    static class TicketViewHolder extends RecyclerView.ViewHolder {
        private final TextView location;
        private final TextView issue;
        private final TextView description;
        private final TextView reportedAt;
        private final Chip status;
        private final Chip priority;

        TicketViewHolder(@NonNull View itemView) {
            super(itemView);
            location = itemView.findViewById(R.id.ticketLocation);
            issue = itemView.findViewById(R.id.ticketIssue);
            description = itemView.findViewById(R.id.ticketDescription);
            reportedAt = itemView.findViewById(R.id.ticketReportedAt);
            status = itemView.findViewById(R.id.ticketStatus);
            priority = itemView.findViewById(R.id.ticketPriority);
        }

        void bind(Ticket ticket) {
            Context context = itemView.getContext();
            List<String> locationParts = new ArrayList<>();
            for (String part : new String[]{ticket.faculty, ticket.building, ticket.floor}) {
                if (!TextUtils.isEmpty(part)) {
                    locationParts.add(part);
                }
            }
            location.setText(locationParts.isEmpty()
                    ? context.getString(R.string.tickets_unknown_location)
                    : TextUtils.join(" · ", locationParts));

            FacilityType facility = FacilityType.fromCode(ticket.facilityType);
            LeakSeverity severity = LeakSeverity.fromCode(ticket.severity);
            issue.setText(facility.getDisplayName() + " · " + severity.getDisplayName());
            description.setText(ticket.description);
            description.setVisibility(TextUtils.isEmpty(ticket.description) ? View.GONE : View.VISIBLE);

            if (ticket.createdAt == null) {
                reportedAt.setText(R.string.tickets_unknown_date);
            } else {
                String date = DateFormat.getDateInstance(DateFormat.MEDIUM)
                        .format(ticket.createdAt.toDate());
                reportedAt.setText(context.getString(R.string.tickets_reported_at, date));
            }

            bindStatus(TicketStatus.fromCode(ticket.status));
            priority.setVisibility("URGENT".equals(ticket.recommendedPriority)
                    ? View.VISIBLE : View.GONE);
        }

        private void bindStatus(TicketStatus ticketStatus) {
            int background = R.color.bg_off_white;
            int stroke = R.color.border_gray;
            int foreground = R.color.text_primary;

            if (ticketStatus == null) {
                status.setText(R.string.tickets_unknown_status);
            } else {
                status.setText(ticketStatus.getDisplayName());
                switch (ticketStatus) {
                    case PENDING:
                        background = R.color.status_pending_bg;
                        stroke = R.color.status_pending;
                        foreground = R.color.pending_text;
                        break;
                    case IN_PROGRESS:
                        background = R.color.status_progress_bg;
                        stroke = R.color.status_progress;
                        foreground = R.color.progress_text;
                        break;
                    case FIXED:
                        background = R.color.status_fixed_bg;
                        stroke = R.color.status_fixed;
                        foreground = R.color.fixed_text;
                        break;
                }
            }

            // A recycled card must have its colours reset for every ticket.
            status.setChipBackgroundColorResource(background);
            status.setChipStrokeColorResource(stroke);
            status.setTextColor(itemView.getContext().getColor(foreground));
        }
    }
}
