# Impact dashboard

[HydroFix UM](../README.md)

## Sample tickets and calculations

[SampleTicketDataSource](../app/src/main/java/com/ecocodelabs/hydrofixum/dashboard/SampleTicketDataSource.java) builds three records relative to the current time. Edit `getTickets()` to change demo scenarios. `makeTicket()` obtains the nominal litres per day from `WaterLossEstimator`.

| Facility | Severity | Reported | Repair duration |
| --- | --- | --- | --- |
| Pipe | Severe or burst | 72 hours ago | 12 hours |
| Tap | Moderate leak | 96 hours ago | 48 hours |
| Toilet | Minor drip | 24 hours ago | Still open |

[DashboardCalculator](../app/src/main/java/com/ecocodelabs/hydrofixum/dashboard/DashboardCalculator.java) uses a **seven-day assumed repair baseline**. Savings are estimates, not metered consumption.

| Metric | Calculation | Sample result |
| --- | --- | --- |
| Estimated water saved | Sum of `dailyLiters × max(0, 168 − repairHours) / 24` for fixed tickets | 12,060 L |
| Still being lost | Sum of daily estimates for open tickets | 93.6 L/day |
| Resolution rate | Fixed count divided by total count | 2 of 3, shown as 67% |
| Average repair time | Mean repair duration of fixed tickets | 30.0 h |

`DashboardView.onFinishInflate()` reads `TicketDataSource.getTickets()` once. It calculates metrics from the full list, then displays up to five records sorted by report time, newest first. [TicketRecord](../app/src/main/java/com/ecocodelabs/hydrofixum/dashboard/TicketRecord.java) treats a null `fixedAtMs` as open. The sample source never reads the Report form.

## Replace sample data with Firestore

First review the [Firebase setup and ticket fields](FIREBASE_INTEGRATION.md). The following steps describe the planned integration.

The current interface returns a synchronous list. Introduce a listener or callback instead of blocking the UI thread. Start listening after authentication in `MainActivity.onStart()` and remove the listener in `onStop()` and on sign-out. Clear previous account data when the user changes.

For a **personal dashboard**, use a query scoped to the signed-in reporter. The draft rules restrict ordinary users to their own tickets. This Java example assumes the Firestore SDK has been added and `user` is the authenticated Firebase user.

```java
Query ownTickets = FirebaseFirestore.getInstance()
        .collection("tickets")
        .whereEqualTo("reporterUid", user.getUid());
```

- Subscribe with `addSnapshotListener` and retain the returned `ListenerRegistration`. Map `facilityType` and `severity` with `FacilityType.fromCode()` and `LeakSeverity.fromCode()`. Convert Firestore timestamps with `toDate().getTime()`. Pass the estimate as a double to `TicketRecord`.
- Map `createdAt` to `reportedAtMs` and `fixedAt` to nullable `fixedAtMs`. Wait for pending server timestamps. Flag inconsistent status/date pairs, negative durations and missing estimates instead of inventing values.
- Replace the one-time sample initialization with a render method that calls `showStats(DashboardCalculator.calculate(records))` and `showRecentTickets(records)`. Clear previous ticket rows while preserving the heading. Limit only the recent list to five.
- Remove the Sample data badge for live results. Show loading, empty and error states separately. Never substitute sample numbers after a failed read.

For **UM-wide impact**, use a trusted backend to compute a read-only summary, for example `analytics/campus`, from validated tickets. Publish totals, counts and repair time without names, photos or notes. Keep recent tickets scoped to the viewer. A personal query cannot produce campus-wide totals.
