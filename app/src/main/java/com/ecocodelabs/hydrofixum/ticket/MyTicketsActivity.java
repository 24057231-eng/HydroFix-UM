package com.ecocodelabs.hydrofixum.ticket;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ecocodelabs.hydrofixum.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Presents ticket data. The source of that data is supplied by the concrete Activity. */
public abstract class MyTicketsActivity extends AppCompatActivity {
    private final List<Ticket> allTickets = new ArrayList<>();
    private TicketAdapter adapter;
    private RecyclerView ticketList;
    private View emptyState;
    private TextView openCount;
    private TextView fixedCount;
    private ChipGroup filters;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_tickets);

        View root = findViewById(R.id.ticketsRoot);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);

        ticketList = findViewById(R.id.ticketsList);
        emptyState = findViewById(R.id.ticketsEmptyState);
        openCount = findViewById(R.id.ticketsOpenCount);
        fixedCount = findViewById(R.id.ticketsFixedCount);
        filters = findViewById(R.id.ticketsFilterGroup);

        adapter = new TicketAdapter();
        ticketList.setLayoutManager(new LinearLayoutManager(this));
        ticketList.setAdapter(adapter);
        filters.setOnCheckedStateChangeListener((group, checkedIds) -> applyFilter());

        BottomNavigationView navigation = findViewById(R.id.ticketsNavigation);
        navigation.setItemActiveIndicatorColor(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.primary_light)));
        navigation.setSelectedItemId(R.id.ticket_nav_home);
        navigation.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.ticket_nav_home) {
                return true;
            }
            Toast.makeText(this, R.string.tickets_nav_unavailable, Toast.LENGTH_SHORT).show();
            return false;
        });

        updateSummary();
        applyFilter();
    }

    protected final void showTickets(List<Ticket> tickets) {
        allTickets.clear();
        allTickets.addAll(tickets);
        allTickets.sort(Comparator.comparing((Ticket ticket) -> ticket.createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        updateSummary();
        applyFilter();
    }

    private void updateSummary() {
        int open = 0;
        int fixed = 0;
        for (Ticket ticket : allTickets) {
            TicketStatus state = TicketStatus.fromCode(ticket.status);
            if (state == TicketStatus.FIXED) {
                fixed++;
            } else if (state == TicketStatus.PENDING || state == TicketStatus.IN_PROGRESS) {
                open++;
            }
        }
        openCount.setText(getString(R.string.tickets_count_value, open));
        fixedCount.setText(getString(R.string.tickets_count_value, fixed));
    }

    private void applyFilter() {
        int selectedId = filters.getCheckedChipId();
        TicketStatus selectedStatus = null;

        if (selectedId == R.id.ticketsFilterPending) {
            selectedStatus = TicketStatus.PENDING;
        } else if (selectedId == R.id.ticketsFilterProgress) {
            selectedStatus = TicketStatus.IN_PROGRESS;
        } else if (selectedId == R.id.ticketsFilterFixed) {
            selectedStatus = TicketStatus.FIXED;
        }

        List<Ticket> visibleTickets = new ArrayList<>();
        for (Ticket ticket : allTickets) {
            if (selectedStatus == null || selectedStatus == TicketStatus.fromCode(ticket.status)) {
                visibleTickets.add(ticket);
            }
        }
        adapter.submitTickets(visibleTickets);

        boolean isEmpty = visibleTickets.isEmpty();
        emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        ticketList.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        ticketList.scrollToPosition(0);
    }
}
