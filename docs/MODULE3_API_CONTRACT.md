# Module 3 Technical Specification & Integration Contract

**Package:** `com.ecocodelabs.hydrofixum.ai`  
**Module:** Module 3 — AI Classification & Water-Loss Estimator (HydroFix-UM)  
**Target SDK / Language:** Java 11 compatible, `minSdk = 24`, zero third-party dependencies (native `HttpURLConnection`, `org.json`, `Bitmap`, `ExecutorService`, `Handler`).

---

## 1. Functional Requirements (Module 3)

* **FR-3.1 — Automated Leak Classification:** The system shall analyze an uploaded facility photograph using a multimodal vision API to classify the facility type (`TAP`, `PIPE`, `TOILET`, `WATER_DISPENSER`, `UNKNOWN`) and leak severity (`NO_LEAK`, `MINOR_DRIP`, `MODERATE_LEAK`, `SEVERE_OR_BURST`, `BROKEN_DISPENSER`, `UNKNOWN`), returning a confidence score (`0.0`–`1.0`) and a short visual explanation.
* **FR-3.2 — Explainable Water-Loss Estimation:** The system shall compute daily water loss (`min`, `nominal`, and `max` in `Liters/day`) from the classified facility type and severity using documented flow-rate formulas, and expose a duration multiplier helper (`calculateTotalLiters`) for cumulative dashboard metrics.
* **FR-3.3 — Graceful Fallback & Manual Review Flag:** The system shall flag predictions with confidence below `0.65`, unclear/non-facility images, or failed API requests (missing configuration, timeout, HTTP error, malformed JSON) with `needsManualReview = true` (and `isFallback = true` on technical failure), allowing users to override values manually without blocking report submission.

**NFR Candidate (Latency & Reliability):** Image analysis requests enforce an `8,000 ms` connect timeout and `15,000 ms` read timeout, guaranteeing either a validated classification or a structured fallback result without hanging or crashing the reporting flow.

---

## 2. AI Data Flow Architecture

```mermaid
flowchart TD
    A["Module 2 UI: Photo Bitmap + Optional FacilityType Hint"] --> B["GeminiLeakClassifierService.classifyAsync(...)"]
    B --> C["Background Thread: Resize max side <= 1024px, JPEG q=80, Base64"]
    C --> D{"API Key & Model ID Configured?"}
    D -- "No" --> F["LeakResponseValidator.buildFallbackResult(...)"]
    D -- "Yes" --> E["HTTPS POST to Gemini Vision API<br/>(8s connect / 15s read timeout)"]
    E -- "Timeout / HTTP Error / Bad JSON" --> F
    E -- "Valid JSON" --> G["LeakResponseValidator.buildValidatedResult(...)"]
    G --> H["Strip Code Fences, Clamp Confidence [0,1],<br/>Flag needsManualReview if conf < 0.65 or UNKNOWN"]
    H --> I["WaterLossEstimator.estimate(facilityType, severity)"]
    I --> J["Main Thread Callback: LeakAnalysisResult"]
    F --> J
    J --> K["Module 2 UI: Display Result & Manual Override"]
    J --> L["Module 4 DB: Persist Ticket AI Fields"]
    J --> M["Module 5 Dashboard: Aggregate Loss / Savings"]
```

### Architecture Trade-off: Cloud Vision API vs. On-Device TFLite
* **Cloud Multimodal API (Current Choice):** Requires no custom labeled UM dataset or model training within the short semester timeline, keeps APK size small, generalizes across varied lighting/angles, and produces human-readable visual reasoning. Trade-offs are network dependency, API quota limits, and credential protection (recommended future upgrade: route calls through a backend proxy such as Firebase Cloud Functions).
* **On-Device TFLite (Future Phase):** Enables offline inference and eliminates per-request cloud latency/cost, but requires collecting and labeling thousands of real UM fixture photos first.

---

## 3. Java Integration Contract

### 3.1 Classification Entry Point (`GeminiLeakClassifierService`)
```java
GeminiLeakClassifierService service = new GeminiLeakClassifierService(apiKey, modelId);
service.classifyAsync(bitmap, userHintFacility, result -> {
    // Runs on Android main thread; safe to update UI directly.
});
// Call in Activity/Fragment onDestroy():
service.shutdown();
```
* **Endpoint template:** `https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent`
* **Auth header:** `x-goog-api-key` passed at runtime (never hardcode API keys in source control)
* **Image preprocessing:** Aspect-preserving scale to max dimension `1024 px`, JPEG quality `80`, Base64 (`NO_WRAP`)
* **Generation config:** `temperature = 0.1`, `responseMimeType = "application/json"`

### 3.2 Cumulative Water Loss Helper (`WaterLossEstimator`)
```java
// For Module 5 Analytics Dashboard:
double totalLiters = WaterLossEstimator.calculateTotalLiters(dailyLiters, durationHours);
// Formula: roundOneDecimal(dailyLiters * (durationHours / 24.0))
// Returns 0.0 if dailyLiters <= 0 or durationHours <= 0.
```

### 3.3 Enums

| `FacilityType` | Display Name | Notes |
| :--- | :--- | :--- |
| `TAP` | Tap / Faucet | Fallback alias matches `FAUCET`, `SINK` |
| `PIPE` | Pipe / Valve | Fallback alias matches `VALVE` |
| `TOILET` | Toilet / Cistern | Fallback alias matches `FLUSH`, `CISTERN`, `RESTROOM` |
| `WATER_DISPENSER` | Water Dispenser / Cooler | Fallback alias matches `DISPENSER`, `COOLER` |
| `UNKNOWN` | Unknown Facility | Uses `TAP` flow baseline only if severity indicates an active leak |

| `LeakSeverity` | Display Name | Default Priority | `isActionableIssue()` |
| :--- | :--- | :--- | :--- |
| `NO_LEAK` | No Visible Leak | `NONE` | `false` |
| `MINOR_DRIP` | Minor Drip | `LOW` | `true` |
| `MODERATE_LEAK` | Moderate Leak / Steady Trickle | `MEDIUM` | `true` |
| `SEVERE_OR_BURST` | Severe Leak / Burst Pipe | `URGENT` | `true` |
| `BROKEN_DISPENSER` | Broken Dispenser (No Active Leak) | `MEDIUM` | `true` |
| `UNKNOWN` | Unclear / Needs Review | `LOW` | `false` |

### 3.4 Output Schema (`LeakAnalysisResult.toJsonString()`)

```json
{
  "facilityType": "PIPE",
  "severity": "SEVERE_OR_BURST",
  "confidence": 0.92,
  "estimatedDailyLiters": 1800.0,
  "estimatedDailyLitersMin": 720.0,
  "estimatedDailyLitersMax": 2880.0,
  "estimationBasis": "Ruptured pipe/valve 0.50-2.00 L/min x 1440 min/day",
  "recommendedPriority": "URGENT",
  "reasoning": "Water spraying steadily from a cracked pipe joint onto the corridor floor.",
  "isValidLeakIssue": true,
  "needsManualReview": false,
  "isFallback": false,
  "errorMessage": null,
  "latencyMs": 1100,
  "modelUsed": "gemini-vision-model"
}
```

### 3.5 Validation & Fallback Rules (`LeakResponseValidator`)
* Strips optional Markdown code fences (` ```json ... ``` `) before JSON parsing.
* Clamps `confidence` to `[0.0, 1.0]` (maps `NaN` or `Infinity` to `0.0`).
* Sets `isValidLeakIssue = modelSaysValidLeak && severity.isActionableIssue()`.
* Sets `needsManualReview = true` when `confidence < 0.65`, `severity == UNKNOWN`, or `facilityType == UNKNOWN`.
* If `facilityType` parses as `UNKNOWN`, falls back to the user-selected `userHintFacility` when provided.
* On null image, missing key/model ID, timeout, HTTP non-2xx, empty response, or parse failure, returns `isFallback = true`, `needsManualReview = true`, `isValidLeakIssue = false`, `severity = UNKNOWN`, `confidence = 0.0`, `estimatedDailyLiters = 0.0`, `recommendedPriority = "LOW"`, `modelUsed = "local-fallback"`, and populates `errorMessage`.

---

## 4. Water-Loss Estimation Matrix (`WaterLossEstimator`)

Baseline constants: `1 standard water drop ≈ 0.05 mL`, `1 day = 1,440 minutes`, continuous 24-hour unmitigated loss until repaired. All outputs are rounded to 1 decimal place.

`NO_LEAK`, `UNKNOWN`, and `BROKEN_DISPENSER` (no active leak) always return `0.0 / 0.0 / 0.0 L/day`.

| Facility Type | Severity | Flow Assumption | Min (L/day) | Nominal (L/day) | Max (L/day) |
| :--- | :--- | :--- | :---: | :---: | :---: |
| `TAP` | `MINOR_DRIP` | 20–60 drops/min × 0.05 mL/drop × 1,440 min | 1.4 | 2.9 | 4.3 |
| `TAP` | `MODERATE_LEAK` | 0.02–0.08 L/min × 1,440 min | 28.8 | 72.0 | 115.2 |
| `TAP` | `SEVERE_OR_BURST` | 0.20–0.60 L/min × 1,440 min | 288.0 | 576.0 | 864.0 |
| `PIPE` | `MINOR_DRIP` | 15–50 drops/min × 0.05 mL/drop × 1,440 min | 1.1 | 2.3 | 3.6 |
| `PIPE` | `MODERATE_LEAK` | 0.05–0.20 L/min × 1,440 min | 72.0 | 180.0 | 288.0 |
| `PIPE` | `SEVERE_OR_BURST` | 0.50–2.00 L/min × 1,440 min | 720.0 | 1800.0 | 2880.0 |
| `TOILET` | `MINOR_DRIP` | 0.03–0.10 L/min × 1,440 min | 43.2 | 93.6 | 144.0 |
| `TOILET` | `MODERATE_LEAK` | 0.15–0.40 L/min × 1,440 min | 216.0 | 396.0 | 576.0 |
| `TOILET` | `SEVERE_OR_BURST` | 0.50–1.20 L/min × 1,440 min | 720.0 | 1224.0 | 1728.0 |
| `WATER_DISPENSER` | `MINOR_DRIP` | 15–45 drops/min × 0.05 mL/drop × 1,440 min | 1.1 | 2.2 | 3.2 |
| `WATER_DISPENSER` | `MODERATE_LEAK` | 0.02–0.08 L/min × 1,440 min | 28.8 | 72.0 | 115.2 |
| `WATER_DISPENSER` | `SEVERE_OR_BURST` | 0.15–0.50 L/min × 1,440 min | 216.0 | 468.0 | 720.0 |

*(For `FacilityType.UNKNOWN` with an active leak severity, the estimator conservatively reuses the `TAP` baseline.)*

---

## 5. Module Handoff Checklist

* **Module 2 (Fault Reporting UI):** Pass the selected/captured `Bitmap` and optional `FacilityType` hint into `classifyAsync(...)`; render editable dropdowns when `needsManualReview == true`.
* **Module 4 (Ticket DB & Notifications):** Persist `facilityType`, `severity`, `confidence`, `estimatedDailyLiters` (plus min/max), `recommendedPriority`, `reasoning`, `needsManualReview`, and `isFallback`. Trigger high-priority alerts if `recommendedPriority` is `URGENT`.
* **Module 5 (Analytics Dashboard):** Confirm whether "total water saved" sums `estimatedDailyLiters` directly or multiplies by open/resolved duration via `WaterLossEstimator.calculateTotalLiters(dailyLiters, durationHours)`.
* **Pre-submission Security Note:** Keep `<uses-permission android:name="android.permission.INTERNET" />` in `AndroidManifest.xml`, and set `AiTestActivity` `android:exported="false"` (or remove it) before final release.
