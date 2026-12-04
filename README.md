# Policy Search AI (Android)

**Hospital Policy Evidence Retrieval** — a local, evidence-only Android application built with Kotlin and Jetpack Compose for nurses, doctors, pharmacists, and hospital staff to search across multiple uploaded hospital policy PDFs.

## Purpose & Core Principles

- **Evidence-Only Retrieval:** Answers come exclusively from the uploaded policy PDF documents.
- **No External AI or Network Calls:** The app has no internet permission and never sends policy documents to external APIs, LLMs, or cloud services.
- **Zero Fabrication:** Never invents policy instructions, medication doses, thresholds, contraindications, or procedures. If no supporting evidence is found, the app displays:
  > *"No supporting evidence was found in the uploaded policies. Please consult the original policy or the responsible department."*
- **Traceable Source & Original Evidence Page:** Every result shows the policy title, original PDF filename, exact 1-indexed page number, TF-IDF relevance score, verbatim supporting excerpt, and a button to view and save the rendered original PDF page PNG with an embedded traceability banner (`POLICY:`, `FILE:`, `PAGE:`).

## Features

- **Tablet-First Adaptive UI:** Two-pane side-by-side workspace on tablets (`>= 840dp`) and clean two-tab navigation on Android phones, styled in an accessible hospital navy, white, and light grey theme.
- **Multi-PDF Upload & Title Assignment:** Uses Android's zero-permission Storage Access Framework (`OpenMultipleDocuments`) to import multiple PDFs, assign custom policy titles, and handle duplicate filenames safely.
- **Graceful Error Reporting:** Flags empty files, password-protected PDFs, corrupt files, and scanned PDFs without extractable text layers.
- **Local TF-IDF Search Engine (`PolicyEngine`):** Indexes all uploaded PDFs page-by-page and ranks relevant pages using local TF-IDF cosine similarity.
- **Pinch-to-Zoom Evidence Viewer & PNG Export:** Displays the actual original PDF page rendered as an image with an embedded banner and lets staff export the PNG via `CreateDocument`.

## Current OCR Limitation

Text extraction requires PDFs with an embedded machine-readable text layer. Scanned, image-only PDFs without embedded text are flagged as **No Text • OCR Required** and cannot be searched until OCR is applied prior to upload.

## Privacy & Deployment Limitations

- All PDF parsing, indexing, searching, and evidence page rendering run strictly inside the local Android app runtime.
- No patient information, analytics, or tracking telemetry are collected.
- **Hospital Deployment Notice:** A standalone or unmanaged app installation is **not** secure by default for confidential hospital policies. Production clinical deployment requires device encryption, enterprise MDM/MAM controls, authentication, authorization, secure storage, and formal hospital IT/security approval.

## Architecture

- `app/src/main/java/com/example/engine/PolicyModels.kt` — Immutable domain models (`PolicyDocument`, `PolicyPageRecord`, `SearchResult`, `SearchOutcome`).
- `app/src/main/java/com/example/engine/PolicyEngine.kt` — Local PDF text extraction (`extractPolicyPdf`), TF-IDF search (`searchPolicies`), and PNG evidence rendering (`renderEvidencePage`).
- `app/src/main/java/com/example/ui/` — `PolicySearchViewModel.kt`, `PolicySearchScreen.kt`, `PolicyLibraryPanel.kt`, `EvidenceViewerDialog.kt`.
- `app/src/test/java/com/example/PolicyEngineTest.kt` & `ExampleRobolectricTest.kt` — Automated Robolectric unit and UI tests using programmatically generated PDFs.

## Building & Running Tests

Run unit and Robolectric tests locally via Gradle:

```bash
gradle :app:testDebugUnitTest
```

Build the debug APK:

```bash
gradle :app:assembleDebug
```
