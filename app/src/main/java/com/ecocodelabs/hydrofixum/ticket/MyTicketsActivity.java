package com.ecocodelabs.hydrofixum.ticket;

import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.ecocodelabs.hydrofixum.MainTabs;
import com.ecocodelabs.hydrofixum.R;
import com.ecocodelabs.hydrofixum.dashboard.DashboardView;

import java.util.List;

/** Layout host for the debug-only sample screen. Live tickets use MainActivity. */
public abstract class MyTicketsActivity extends AppCompatActivity {
    private TicketListController controller;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        MainTabs tabs = new MainTabs(findViewById(R.id.main));
        getOnBackPressedDispatcher().addCallback(this, tabs);
        controller = new TicketListController(findViewById(R.id.ticketsPage), this::openPreviewTicket, () -> {});
        ((TextView) findViewById(R.id.ticketsSubtitle)).setText(R.string.tickets_preview_subtitle);
        findViewById(R.id.btnSubmitReport).setEnabled(false);
        findViewById(R.id.btnLogout).setEnabled(false);
        ((TextView) findViewById(R.id.welcome)).setText(R.string.tickets_preview_label);
    }

    protected abstract void openPreviewTicket(Ticket ticket);

    protected final void showTickets(List<Ticket> tickets) {
        controller.showTickets(tickets, 0);
        DashboardView dashboard = findViewById(R.id.impactPage);
        dashboard.showSampleTickets(tickets);
    }
}
