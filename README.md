# HydroFix UM

Android app for reporting water leaks and faulty dispensers at Universiti Malaya. Built by EcoCode Labs with Java, XML layouts and Material 3. The project supports SDG 6, Clean Water and Sanitation.

**Current status**

Google sign-in is live. Report validates a local draft and displays a summary. Impact uses three sample tickets. Submitting a report will **not** create a ticket or change the dashboard.

## Test Google sign-in with the GitHub Actions APK

You can test Google sign-in without setting up Android Studio, downloading Firebase configuration or registering your own debug certificate.

1. Sign in to GitHub and open [Android CI](https://github.com/tongyinhao/HydroFix-UM/actions/workflows/android.yml).
2. Choose a successful **push** run on any branch you want to test. Only push runs restore the shared CI signing key. Pull request builds may fail Google sign-in.
3. Under **Artifacts**, download `HydroFix-UM-debug.apk`. Artifacts expire after seven days.
4. Install the APK on an Android device with Google Play services or a Google Play emulator. Open HydroFix UM, tap **Continue with Google** and select your UM account.

## Explore the app

| Tab | What works here |
| --- | --- |
| Tickets | Placeholder for Module 4 tracking. |
| Report | Camera preview, gallery, location and fault details, local validation. |
| Impact | Sample metrics and recent tickets. |
| Profile | Google account details, role, theme, permissions, About and sign-out. |

The AI classifier and estimator live in [Module 3](app/src/main/java/com/ecocodelabs/hydrofixum/ai). See the [Module 3 API contract](docs/MODULE3_API_CONTRACT.md) for integration details. The AI test screen is separate from Report. Notification permission alone does not deliver ticket updates.

## Developer documentation

| Guide | What it covers |
| --- | --- |
| [UI design system](docs/UI_DESIGN_SYSTEM.md) | Colors, themes, typography, dimensions and reusable XML components |
| [Module 3 API contract](docs/MODULE3_API_CONTRACT.md) | AI classification and water-loss estimation |
| [Firebase integration](docs/FIREBASE_INTEGRATION.md) | Current Report behavior, photo uploads, proposed ticket fields and access rules |
| [Impact dashboard](docs/IMPACT_DASHBOARD.md) | Sample tickets, calculation formulas and moving to live Firestore data |
