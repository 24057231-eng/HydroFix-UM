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
