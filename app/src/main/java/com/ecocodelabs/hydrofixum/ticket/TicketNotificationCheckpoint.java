package com.ecocodelabs.hydrofixum.ticket;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shared notification cursor for full live snapshots and incremental background queries. */
final class TicketNotificationCheckpoint {
    final Timestamp through;
    final Set<String> boundary;

    TicketNotificationCheckpoint(Timestamp through, Set<String> boundary) {
        this.through = through;
        this.boundary = new HashSet<>(boundary);
    }

    static final class Observation {
        final TicketNotificationCheckpoint checkpoint;
        final List<TicketNotifications.Update> updates;

        Observation(TicketNotificationCheckpoint checkpoint, List<TicketNotifications.Update> updates) {
            this.checkpoint = checkpoint;
            this.updates = updates;
        }
    }

    private static final class Event {
        final TicketNotifications.Update update;
        final Timestamp time;

        Event(TicketNotifications.Update update, Timestamp time) {
            this.update = update;
            this.time = time;
        }

        String key() {
            return update.id + "|" + (update.urgent ? "URGENT" : update.status.name());
        }
    }

    static Observation observe(TicketNotificationCheckpoint previous, String uid, boolean admin, List<Ticket> tickets) {
        Timestamp latest = previous == null ? new Timestamp(0, 0) : previous.through;
        List<Event> events = new ArrayList<>();
        for (Ticket ticket : tickets) {
            TicketStatus status = TicketStatus.fromCode(ticket.status);
            if (ticket.id == null || status == null || ticket.updatedAt == null || (!admin && !uid.equals(ticket.reporterUid))) continue;
            if (ticket.updatedAt.compareTo(latest) > 0) latest = ticket.updatedAt;
            if (uid.equals(ticket.reporterUid) && status != TicketStatus.PENDING) {
                Timestamp time = status == TicketStatus.FIXED ? ticket.fixedAt : ticket.inProgressAt;
                if (time != null && time.compareTo(ticket.updatedAt) <= 0) {
                    events.add(new Event(new TicketNotifications.Update(ticket.id, status, false), time));
                }
            }
            if (admin && status != TicketStatus.FIXED && "URGENT".equals(ticket.recommendedPriority)
                    && ticket.createdAt != null && ticket.createdAt.compareTo(ticket.updatedAt) <= 0) {
                events.add(new Event(new TicketNotifications.Update(ticket.id, status, true), ticket.createdAt));
            }
        }

        List<TicketNotifications.Update> updates = new ArrayList<>();
        Set<String> boundary = previous != null && latest.equals(previous.through)
                ? new HashSet<>(previous.boundary) : new HashSet<>();
        for (Event event : events) {
            if (previous != null && (event.time.compareTo(previous.through) > 0
                    || (event.time.equals(previous.through) && !previous.boundary.contains(event.key())))) {
                updates.add(event.update);
            }
            if (event.time.equals(latest)) boundary.add(event.key());
        }
        return new Observation(new TicketNotificationCheckpoint(latest, boundary), updates);
    }
}
