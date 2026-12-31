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

The original sample source remains available for calculator regression tests. The debug-only Tickets preview also renders its own five sample reports in the dashboard using the same mapping and calculation code.

## Live Firestore data

First review the [Firebase setup and ticket fields](FIREBASE_INTEGRATION.md). `MainActivity` starts the authorised `TicketRepository` query after authentication and removes the listener in `onStop()` and on sign-out. The confirmed snapshot is shared by Tickets and Impact, and previous account data is cleared when the query changes.

For a **personal dashboard**, use a query scoped to the signed-in reporter. The draft rules restrict ordinary users to their own tickets. This Java example assumes the Firestore SDK has been added and `user` is the authenticated Firebase user.

```java
Query ownTickets = FirebaseFirestore.getInstance()
        .collection("tickets")
        .whereEqualTo("reporterUid", user.getUid());
```

- `TicketRecord.fromTicket()` maps `facilityType`, `severity`, `estimatedDailyLiters`, `createdAt` and `fixedAt` using the shared data model. Unknown estimates remain nullable. Invalid lifecycle/date pairs are flagged.
- `DashboardView.showTickets()` calculates metrics using the full confirmed list and replaces the recent rows while retaining the heading. The recent list is limited to five. The existing seven-day repair baseline and formulas are preserved.
- The scope badge identifies the current account's reports or all authorised maintenance reports. Loading, empty, incomplete data and read errors have explicit UI states.

For **UM-wide impact**, use a trusted backend to compute a read-only summary, for example `analytics/campus`, from validated tickets. Publish totals, counts and repair time without names, photos or notes. Keep recent tickets scoped to the viewer. A personal query cannot produce campus-wide totals.
