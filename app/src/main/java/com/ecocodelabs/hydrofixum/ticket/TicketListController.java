package com.ecocodelabs.hydrofixum.ticket;

import android.view.View;
import android.widget.TextView;

import androidx.annotation.StringRes;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ecocodelabs.hydrofixum.R;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Binds Module 4 to the existing Tickets tab for both live and debug data. */
public final class TicketListController {
    private final View root;
    private final List<Ticket> allTickets = new ArrayList<>();
    private final TicketAdapter adapter;
    private final RecyclerView ticketList;
    private final View emptyState;
    private final TextView openCount;
    private final TextView fixedCount;
    private final ChipGroup filters;
    private final View messagePanel;
    private final TextView message;
    private final View retry;
    private final TextView notice;
    private boolean ready;

    public TicketListController(View root, Consumer<Ticket> onTicketClick, Runnable onRetry) {
        this.root = root;
        ticketList = root.findViewById(R.id.ticketsList);
        emptyState = root.findViewById(R.id.ticketsEmptyState);
        openCount = root.findViewById(R.id.ticketsOpenCount);
        fixedCount = root.findViewById(R.id.ticketsFixedCount);
        filters = root.findViewById(R.id.ticketsFilterGroup);
        messagePanel = root.findViewById(R.id.ticketsMessagePanel);
        message = root.findViewById(R.id.ticketsMessage);
        retry = root.findViewById(R.id.ticketsRetry);
        notice = root.findViewById(R.id.ticketsDataNotice);
        adapter = new TicketAdapter(onTicketClick);
        ticketList.setLayoutManager(new LinearLayoutManager(root.getContext()));
        ticketList.setAdapter(adapter);
        retry.setOnClickListener(view -> onRetry.run());
        filters.setOnCheckedStateChangeListener((group, checkedIds) -> applyFilter());
        showMessage(R.string.tickets_loading, false);
    }

    public void setAdmin(boolean admin) {
        TextView title = root.findViewById(R.id.ticketsTitle);
        TextView subtitle = root.findViewById(R.id.ticketsSubtitle);
        title.setText(admin ? R.string.tickets_admin_title : R.string.tickets_title);
        subtitle.setText(admin ? R.string.tickets_admin_subtitle : R.string.tickets_subtitle);
        if (!admin && filters.getCheckedChipId() == R.id.ticketsFilterUrgent) {
            filters.check(R.id.ticketsFilterAll);
        }
        root.findViewById(R.id.ticketsFilterUrgent).setVisibility(admin ? View.VISIBLE : View.GONE);
    }

    public void showMessage(@StringRes int text, boolean canRetry) {
        ready = false;
        allTickets.clear();
        openCount.setText(R.string.tickets_no_value);
        fixedCount.setText(R.string.tickets_no_value);
        notice.setVisibility(View.GONE);
        message.setText(text);
        messagePanel.setVisibility(View.VISIBLE);
        retry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        applyFilter();
    }

    public void showTickets(List<Ticket> tickets, int invalidCount) {
        ready = true;
        allTickets.clear();
        allTickets.addAll(tickets);
        allTickets.sort(Comparator.comparing((Ticket ticket) -> ticket.createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        int open = 0;
        int fixed = 0;
        for (Ticket ticket : allTickets) {
            TicketStatus status = TicketStatus.fromCode(ticket.status);
            if (status == TicketStatus.FIXED) fixed++;
            else if (status == TicketStatus.PENDING || status == TicketStatus.IN_PROGRESS) open++;
        }
        openCount.setText(root.getContext().getString(R.string.tickets_count_value, open));
        fixedCount.setText(root.getContext().getString(R.string.tickets_count_value, fixed));
        notice.setText(R.string.tickets_invalid_records);
        notice.setVisibility(invalidCount == 0 ? View.GONE : View.VISIBLE);
        messagePanel.setVisibility(View.GONE);
        applyFilter();
    }

    private void applyFilter() {
        int checked = filters.getCheckedChipId();
        TicketStatus status = null;
        if (checked == R.id.ticketsFilterPending) status = TicketStatus.PENDING;
        else if (checked == R.id.ticketsFilterProgress) status = TicketStatus.IN_PROGRESS;
        else if (checked == R.id.ticketsFilterFixed) status = TicketStatus.FIXED;

        List<Ticket> visible = new ArrayList<>();
        for (Ticket ticket : allTickets) {
            TicketStatus current = TicketStatus.fromCode(ticket.status);
            if (checked == R.id.ticketsFilterUrgent) {
                if ("URGENT".equals(ticket.recommendedPriority) && current != TicketStatus.FIXED) visible.add(ticket);
            } else if (status == null || status == current) {
                visible.add(ticket);
            }
        }
        adapter.submitTickets(visible);
        emptyState.setVisibility(ready && visible.isEmpty() ? View.VISIBLE : View.GONE);
        ticketList.setVisibility(ready && !visible.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
