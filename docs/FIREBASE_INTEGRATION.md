# Firebase integration

[HydroFix UM](../README.md)

The following is an integration guide. The app includes Firebase Authentication but does not yet write reports or listen for Firestore tickets. The field names below follow the separate [Module 4 ticket model](https://github.com/tongyinhao/HydroFix-UM/blob/e243b872037114ea550d7f2e1b2118bbbacc48cb/app/src/main/java/com/ecocodelabs/hydrofixum/ticket/Ticket.java) and [draft rules](https://github.com/tongyinhao/HydroFix-UM/blob/e243b872037114ea550d7f2e1b2118bbbacc48cb/firestore.rules). Confirm the deployed rules before using live data.

## Current Report flow

[tab_report.xml](../app/src/main/res/layout/tab_report.xml) contains the form. [activity_main.xml](../app/src/main/res/layout/activity_main.xml) owns the floating `btnSubmitReport`. Both its pill and send-icon states call the same [ReportController](../app/src/main/java/com/ecocodelabs/hydrofixum/report/ReportController.java).

1. Take a photo or choose an image from the gallery. Only camera capture requests camera permission.
2. Select a location, floor and facility. Index zero in each array is a prompt. Edit `um_locations`, `floor_levels` and `facility_types` in `strings.xml` to update the options.
3. Add optional notes. Tap **Submit Report** to validate the photo and dropdowns in order. A valid draft displays a summary toast. The notes and image stay local.
4. Tap the circular menu to show all tabs. Tap Report again to expand Submit. Switching tabs retains the draft. Do not rely on it surviving process death.

`TakePicturePreview` returns a thumbnail. Gallery selection returns a device-local URI. For a production upload, capture to an app-owned file if full resolution is needed. Upload image bytes and store the resulting object path, never the device URI.

## Configure the backend

Use the existing project `hydrofix-75437`. Configure Cloud Firestore and, for photo uploads, Cloud Storage. Add the SDKs using the existing Firebase BoM. These Kotlin DSL lines go inside `dependencies` in [app/build.gradle.kts](../app/build.gradle.kts). The app code remains Java.

```kotlin
implementation("com.google.firebase:firebase-firestore")
implementation("com.google.firebase:firebase-storage")
```

Review and test Firestore and Storage rules before deploying. Restrict raw tickets and photos to their owner and authorized maintenance users. Enforce the Boolean `admin` custom claim on trusted infrastructure. Never embed service account credentials in the APK.

## Replace the Report summary with a write

After validation in `validateAndSubmit()`, obtain the current Firebase user and allocate a document ID in `tickets`. Use that ID for upload and write retries. A suggested Storage path is `reports/{uid}/{ticketId}/photo.jpg` for JPEG uploads.

| Firestore field | Source or initial value |
| --- | --- |
| `reporterUid` | Firebase Auth UID |
| `faculty`, `floor` | Selected location and floor. Use `building` only if collected |
| `facilityType` | Map dispenser, tap, pipe and toilet choices to `WATER_DISPENSER`, `TAP`, `PIPE` and `TOILET` |
| `description` | Trimmed notes. The draft rules require a nonempty string, so generate a factual fallback such as “Water dispenser on Level 2” when notes are blank |
| `photoPath` | Storage object path after a successful upload |
| `severity`, `estimatedDailyLiters` | Module 3 severity code and numeric estimate in litres/day. Keep unknown estimates distinct from zero |
| `status` | `PENDING`. Maintenance advances it to `IN_PROGRESS` and then `FIXED` |
| `createdAt`, `updatedAt` | `FieldValue.serverTimestamp()` on creation |
| `inProgressAt`, `fixedAt`, `maintenanceNote` | Initially null, null and an empty string |

The draft rules limit later client updates to maintenance fields. Supply analysis at creation or use a trusted backend for delayed enrichment. Disable both Submit states during upload and write. Only show success and reset the form after confirmation. Retain the draft on failure and handle orphaned uploads.

## Read tickets in Impact

Follow the [live dashboard guide](IMPACT_DASHBOARD.md#replace-sample-data-with-firestore) for account-scoped queries and campus totals.

## Integration checklist

Before switching to live data, test a denied camera request, a cancelled picker, each required field, upload failure and retry, duplicate taps, and changing accounts. Verify that students cannot read another reporter’s ticket. Check the dashboard with zero tickets, all tickets open and a repair taking longer than seven days.

## Firebase references

[Android setup](https://firebase.google.com/docs/android/setup), [upload files](https://firebase.google.com/docs/storage/android/upload-files), [write documents](https://firebase.google.com/docs/firestore/manage-data/add-data), [snapshot listeners](https://firebase.google.com/docs/firestore/query-data/listen) and [query permissions](https://firebase.google.com/docs/firestore/security/rules-query).
