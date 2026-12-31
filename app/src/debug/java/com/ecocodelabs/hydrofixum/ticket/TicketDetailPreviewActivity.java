package com.ecocodelabs.hydrofixum.ticket;

/** The sample card uses the same detail layout without reading any Firebase project. */
public class TicketDetailPreviewActivity extends TicketDetailActivity {
    @Override
    protected void startTicketSubscription() {
        String id = getIntent().getStringExtra(EXTRA_TICKET_ID);
        for (Ticket ticket : MyTicketsPreviewActivity.createSampleTickets()) {
            if (ticket.id.equals(id)) {
                renderTicket(ticket, false);
                showPhotoUnavailable();
                return;
            }
        }
        finish();
    }
}
