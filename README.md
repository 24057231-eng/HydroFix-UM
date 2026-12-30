# HydroFix UM

Android app for reporting water leaks and faulty dispensers at Universiti Malaya. Built with Java, XML layouts and Material 3. The project supports SDG 6, Clean Water and Sanitation.

**Current status**

The app works with Firebase's Spark plan using Google sign-in and Cloud Firestore. Students submit fault reports with compressed JPEG photographs stored as Firestore Blobs, view live repair updates and explore impact metrics. Maintenance administrators can accept and complete repairs. Android local notifications use confirmed Firestore events and scheduled background checks. Configuration and integration testing are documented in the [Firebase integration guide](docs/FIREBASE_INTEGRATION.md).

## Test Google sign-in with the GitHub Actions APK

You can test Google sign-in without setting up Android Studio, downloading Firebase configuration or registering your own debug certificate.

1. Sign in to GitHub and open [Android CI](https://github.com/tongyinhao/HydroFix-UM/actions/workflows/android.yml).
2. Choose a successful **push** run on any branch you want to test. Only push runs restore the shared CI signing key. Pull request builds may fail Google sign-in.
3. Under **Artifacts**, download `HydroFix-UM-debug.apk`. Artifacts expire after seven days.
4. Install the APK on an Android device with Google Play services or a Google Play emulator. Open HydroFix UM, tap **Continue with Google** and select your UM account.

## Explore the app

| Tab | What works here |
| --- | --- |
| Tickets | Account-scoped live reports, status/urgency filters, repair timeline, photo and maintenance actions. |
| Report | Camera preview, gallery, location, manual severity and atomic Firestore ticket/photo submission with retry. JPEGs are compressed below 300 KB. |
| Impact | Estimated savings, still-losing water, resolution metrics and recent reports from the same live query. |
| Profile | Google account details, role, theme, permissions, About and sign-out. |

The AI classifier and estimator live in [Module 3](app/src/main/java/com/ecocodelabs/hydrofixum/ai). See the [Module 3 API contract](docs/MODULE3_API_CONTRACT.md) for integration details. The report form currently accepts manual severity and uses `TicketDraft` to map the final Module 3 result when the classifier is connected. Local notifications use confirmed ticket snapshots, with Android WorkManager providing best-effort background checks every 30 minutes.

## Developer documentation

| Guide | What it covers |
| --- | --- |
| [UI design system](docs/UI_DESIGN_SYSTEM.md) | Colors, themes, typography, dimensions and reusable XML components |
| [Module 3 API contract](docs/MODULE3_API_CONTRACT.md) | AI classification and water-loss estimation |
| [Firebase integration](docs/FIREBASE_INTEGRATION.md) | Spark configuration, Firestore photo Blobs, ticket schema, permissions, notifications and integration tests |
| [Impact dashboard](docs/IMPACT_DASHBOARD.md) | Sample calculations and live Firestore dashboard behavior |
