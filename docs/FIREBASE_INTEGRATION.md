# Firebase integration (Spark plan)

[HydroFix UM](../README.md)

Module 4 uses the default Firebase Authentication and Cloud Firestore configuration supplied by the ignored `app/google-services.json`. All reports, photographs, tracking and notification checks work within one Firestore database on the Spark plan. Use the Firebase Console's Usage tab to monitor free-tier database reads, writes and stored bytes. See [Firestore usage and limits](https://firebase.google.com/docs/firestore/quotas).

## Set up the personal or shared project

1. Select the project you own or have permission to use. Personal development currently uses `hydrofix-um`; the team project is `hydrofix-75437`.
2. Register the Android package `com.ecocodelabs.hydrofixum`, enable Google sign-in under Authentication and register the debug SHA-1 if necessary.
3. Create the default Cloud Firestore Standard database. Download the Android configuration into `app/google-services.json`. That file and local Firebase aliases are excluded from Git.
4. Sync Gradle and rebuild. All Firebase service instances use the same default Firebase app. Switching projects later requires replacing the configuration and rebuilding after signing out of the previous project. The destination project also needs the rules and indexes below.

## Deploy the Firestore rules and indexes

The project includes [firestore.rules](../firestore.rules), [firestore.indexes.json](../firestore.indexes.json) and a project-independent [firebase.deploy.json](../firebase.deploy.json). Review and merge any existing project rules and indexes before publishing.

From PowerShell in the Android project root, derive the target from your local configuration.

```powershell
$config = Get-Content app/google-services.json -Raw | ConvertFrom-Json
$target = $config.project_info.project_id
Write-Output $target
npx.cmd --yes firebase-tools login
npx.cmd --yes firebase-tools projects:list
# After confirming the target project and reviewing the existing backend rules and indexes:
npx.cmd --yes firebase-tools deploy --config firebase.deploy.json --only firestore:rules,firestore:indexes --project $target
```

Use the Firebase CLI authorization link and code when prompted. The rules require an ordinary reporter's Firebase Auth UID to match the report owner. Maintenance uses the Boolean `admin` custom claim.

Alternatively, use the Firebase Console in your browser. Open Firestore Database → Rules in the intended project, review the existing rules, paste the contents of `firestore.rules` and publish. In Indexes → Composite, create a Collection-scope composite index for collection ID `tickets` with `reporterUid` (Ascending) and `updatedAt` (Ascending). Under Single field, add an exemption for collection group `ticketPhotos`, field `image`, disabling indexing for that binary field. Wait for the composite index to become enabled. The equivalent configuration is saved in `firestore.indexes.json`. Firebase CLI sign-in is only needed when using the terminal deployment method.

After the maintenance test account has signed in once, an authorised project owner with Google Cloud Application Default Credentials can grant or revoke the claim with the included trusted Admin SDK script. It preserves other custom claims.

```powershell
npm.cmd ci --prefix tests/firebase
node tests/firebase/set-maintenance-role.cjs $target ACCOUNT_EMAIL grant
```

Have the maintenance user sign out and sign in again to refresh the claim. A second ordinary account is used to verify student permissions. Keep administrative credentials outside the Android app and Git.

## Report flow and schema

[ReportController](../app/src/main/java/com/ecocodelabs/hydrofixum/report/ReportController.java) binds the existing Report tab and its two Submit button states. A reporter selects a photo, location, floor, facility and optional severity/notes. The notes fallback is a factual facility/location description.

[PhotoEncoder](../app/src/main/java/com/ecocodelabs/hydrofixum/report/PhotoEncoder.java) encodes the bitmap as JPEG on a background thread. It progressively lowers JPEG quality and reduces image dimensions while preserving aspect ratio until the encoded file is strictly smaller than 300,000 bytes. This conservative decimal limit is well below Firestore's 1 MiB maximum document size.

Two collections use the same allocated ticket document ID.

| Firestore location | Purpose |
| --- | --- |
| `tickets/{ticketId}` | Report metadata, classification, estimates and lifecycle. |
| `ticketPhotos/{ticketId}` | One compressed photograph containing its owner and binary JPEG. |

The original **24 ticket fields** remain the shared Module 1–5 contract.

| Source | Ticket fields |
| --- | --- |
| Authentication | `reporterUid` |
| Report | `faculty`, `building`, `floor`, `description`, `photoPath` |
| Module 3 | `facilityType`, `severity`, `confidence`, `estimatedDailyLiters`, `estimatedDailyLitersMin`, `estimatedDailyLitersMax`, `estimationBasis`, `recommendedPriority`, `reasoning`, `isValidLeakIssue`, `needsManualReview`, `isFallback` |
| Module 4 | `status`, `createdAt`, `updatedAt`, `inProgressAt`, `fixedAt`, `maintenanceNote` |

`photoPath` contains the exact document path `ticketPhotos/{ticketId}`. The photo document stores these four fields.

| Photo field | Type and value |
| --- | --- |
| `reporterUid` | String, same authenticated UID as the corresponding ticket |
| `image` | Firestore Blob, compressed JPEG below 300,000 bytes |
| `contentType` | String, `image/jpeg` |
| `createdAt` | Server timestamp, identical to the ticket's creation timestamp |

The photo document ID supplies the link to the ticket. The binary image is excluded from indexing. Ticket queries retrieve only metadata; the detail screen fetches the photo document on demand.

[TicketRepository](../app/src/main/java/com/ecocodelabs/hydrofixum/ticket/TicketRepository.java) creates the ticket and photo together in one atomic Firestore write batch. A new draft receives a stable ID; retrying it with identical report fields and JPEG bytes returns that ID if the batch already succeeded. A competing or uncertain write is reconciled against the two confirmed documents. The form resets only after server confirmation, and failed submissions retain their draft. Rules use `getAfter()` and `existsAfter()` to require the two matching documents in one atomic commit. A partially created or oversized report cannot be accepted by the rules.

Existing historical tickets remain trackable. A historic ticket without a matching `ticketPhotos` document displays the photo-unavailable state.

Module 3's final `LeakAnalysisResult` can be passed into `TicketDraft.create(...)` before submission. The form currently uses manual severity and the team's water-loss estimator. Unknown estimates stay null; manually corrected classifications recalculate the water-loss estimate.

## Tracking and maintenance

Students query `tickets` filtered by their `reporterUid`. Maintenance accounts with a verified Boolean `admin` claim query the authorised maintenance list. Only the owner and maintenance admins can retrieve an existing photo document. General photo listing and client photo modifications/deletions are denied.

Ticket cards open a live document listener for the detail view. The maintenance role performs transactional `PENDING` → `IN_PROGRESS` → `FIXED` transitions and can update the corresponding lifecycle timestamp and repair note. The original report fields are immutable.

The same confirmed query feeds the [Impact dashboard](IMPACT_DASHBOARD.md#live-firestore-data). Module 5's formulas and nullable estimated daily litres remain compatible.

## Notifications on Spark

Enable Android notifications in Profile → Settings. While the main screen is listening to Firestore, confirmed status changes and new urgent maintenance tickets trigger local Android notifications. A persisted server-timestamp checkpoint deduplicates events shared between the foreground listener and Android WorkManager.

When the app is in the background, WorkManager schedules a network-constrained check approximately every 30 minutes. The worker verifies the signed-in account and maintenance claim and queries tickets updated since its checkpoint. It reads metadata only. The composite index on `reporterUid` and `updatedAt` supports the efficient personal background query. While that index is missing or building, the worker falls back to the signed-in student's own ticket metadata and filters older events using the checkpoint. The index is recommended to minimise Spark reads, especially as the number of reports grows. Sign-out cancels scheduled checks and dismisses ticket notifications.

These are immediate foreground alerts and scheduled background alerts. Android controls periodic execution, so background delivery may be delayed. Genuine remote push from a trusted cloud sender is outside this Spark-only architecture. See [WorkManager periodic scheduling](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work).

## Test locally without cloud billing

Use the project's Gradle JDK. Firebase CLI 16 requires Java 25 for the Emulator Suite. Install the rules-test dependencies once.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
npm.cmd ci --prefix tests/firebase
$env:GCLOUD_PROJECT = 'demo-hydrofix-local'
npx.cmd --yes firebase-tools emulators:exec --config firebase.emulator.json --project $env:GCLOUD_PROJECT --only firestore 'npm.cmd --prefix tests/firebase test'
```

For the Android integration test, start an Android emulator, install the debug and Android-test APKs, and set `HYDROFIX_ADB` to the full path of the Android SDK's `platform-tools/adb.exe`. Set `HYDROFIX_DEVICE` if more than one device is connected.

```powershell
npx.cmd --yes firebase-tools emulators:exec --config firebase.emulator.json --project $env:GCLOUD_PROJECT --only auth,firestore 'node tests/firebase/run-android-integration.cjs'
```

The isolated runner creates synthetic student and maintenance accounts. It uses temporary ADB port forwards and named test Firebase apps, leaving the default development configuration intact. The Android tests exercise actual Firestore Blob submission, duplicate prevention, role permissions, status transitions, incremental queries and dashboard results.

## Live personal and shared testing

After publishing rules and indexes to the intended Spark project, sign into the normal app with the student account. Create a report using a real photograph, confirm that both matching-ID documents appear in Firestore, and open the detail photo. Sign in using a separate maintenance account and accept/fix the report. Verify real-time status, local notifications, background checks and dashboard changes. Repeat the configuration and permission checks when moving to the shared team project.

The optional `LiveSparkVerificationTest` performs read-only checks of a marked `SPARK-TEST` report from the signed-in app. With the two debug APKs installed and `adb` available, supply the test document ID and project ID from the current configuration:

```powershell
$target = (Get-Content app/google-services.json -Raw | ConvertFrom-Json).project_info.project_id
adb shell am instrument -w -r -e class com.ecocodelabs.hydrofixum.ticket.LiveSparkVerificationTest -e expectedProject $target -e liveTestTicketId TEST_TICKET_ID com.ecocodelabs.hydrofixum.test/androidx.test.runner.AndroidJUnitRunner
```

This verifies the two live documents, the actual Blob byte size, JPEG decoding, duplicate prevention and the background query. Append `-e verifyIndex true` before the instrumentation runner name to check the optimised composite index path after it is enabled.

## References

[Android Firebase configuration](https://firebase.google.com/docs/android/setup), [Firestore transactions](https://firebase.google.com/docs/firestore/manage-data/transactions), [Firestore Blob type](https://firebase.google.com/docs/reference/android/com/google/firebase/firestore/Blob), [query permissions](https://firebase.google.com/docs/firestore/security/rules-query), [custom claims](https://firebase.google.com/docs/auth/admin/custom-claims), [Firestore indexes](https://firebase.google.com/docs/firestore/query-data/indexing).
