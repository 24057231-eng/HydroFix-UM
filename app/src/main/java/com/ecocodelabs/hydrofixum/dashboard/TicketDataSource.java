package com.ecocodelabs.hydrofixum.dashboard;

import java.util.List;

public interface TicketDataSource {
    List<TicketRecord> getTickets();
}