========================================================================
CSE 489 Mobile Application Lab Exam v5: Smart Geo-Tagged Landmarks
========================================================================
Student ID / API Key: 23301403

1. PROJECT OVERVIEW
-------------------
Smart Geo-Tagged Landmarks is a native Android application built using Kotlin and Jetpack Compose.
The app allows users to explore geo-tagged landmarks across Bangladesh, view landmark details on an OpenStreetMap view, visit landmarks asynchronously with GPS location tracking, view visit activity history, create new landmarks with multipart image uploads, and inspect live network traffic via an in-app API Diagnostics screen. Full offline functionality is supported via Room persistence and WorkManager background synchronization.

2. FEATURES IMPLEMENTED
-----------------------
- Bottom Navigation: Exactly 4 tabs (Map, Landmarks, Activity, Add / View).
- API Diagnostics Screen: Reachable via the top bar analytics icon. Displays live network logs, request names, HTTP methods, masked API key URLs (`key=233***03`), HTTP status codes, raw response bodies, durations, network exceptions, pipeline data counts (GET landmarks), and OSM map tile request details.
- Landmarks Display: Displays title, full photograph, score badge, visit count, and average distance. Handles missing/string JSON types safely without crashing. Sorted descending by score with a minimum score filter slider.
- Map Screen: Renders OpenStreetMap tiles (osmdroid) centered around Bangladesh (~23.685, 90.356). Score-colored markers (Green >=75, Orange 50-74, Red <50). Selecting a marker animates the camera zoom and opens the landmark details bottom sheet.
- Visit Landmark Functionality: Obtains user GPS coordinates via FusedLocationProviderClient + LocationManager, posts visit request to `visit_landmark`, receives `job_id`, and polls `get_job_status` in background until completion. Displays distance in meters and km.
- Activity History: Displays recent visit records (landmark name, timestamp, distance, status) stored locally in Room DB.
- Add / View Screen: Form for landmark creation with title, lat/lon, Photo Picker image selection, interactive map pinpoint picker, auto GPS fetch, and optional image multipart/form-data upload. Landmarks management list for soft deletion and restoration.
- Offline Strategy: Room database acts as single source of truth. Offline visits are queued in `PendingVisitEntity` and synchronized automatically when network connectivity returns using `SyncPendingVisitsWorker`.

3. API USAGE & DIAGNOSTICS
--------------------------
Base URL: https://labs.anontech.info/cse489/exm3/api.php
API Key: 23301403
An OkHttp Interceptor (`apiKeyInterceptor`) automatically appends `key=23301403` to every outgoing network request URL, while `DiagnosticsInterceptor` captures request metrics and response bodies for in-app display.

Endpoints used:
- GET `?action=get_landmarks&key=23301403`
- POST `?action=visit_landmark&key=23301403` (JSON body)
- GET `?action=get_job_status&key=23301403&job_id={job_id}`
- POST `?action=create_landmark&key=23301403` (multipart/form-data)
- POST `?action=delete_landmark&key=23301403` (FormUrlEncoded)
- POST `?action=restore_landmark&key=23301403` (FormUrlEncoded)

4. OFFLINE STRATEGY
-------------------
- Local Caching: All fetched landmarks and completed visits are stored in Room database.
- Offline Queuing: When offline, visit requests are queued in `PendingVisitEntity` and recorded as "Queued Offline".
- Background Sync: `SyncPendingVisitsWorker` is enqueued with `NetworkType.CONNECTED` constraint to automatically drain the offline queue when internet returns.

5. ARCHITECTURE USED
--------------------
MVVM + Repository Pattern:
- `data/remote`: Retrofit client, API interface, DTOs, OkHttp interceptors with BODY logging.
- `data/diagnostics`: `ApiDiagnosticsManager` & `DiagnosticsInterceptor` for live in-app network logging.
- `data/local`: Room entities (`LandmarkEntity`, `VisitEntity`, `PendingVisitEntity`, `PendingJobEntity`), DAOs, `AppDatabase`.
- `data/repository`: `LandmarkRepository` managing local/remote synchronization.
- `worker`: `PollPendingJobWorker` & `SyncPendingVisitsWorker` for WorkManager.
- `ui`: Jetpack Compose screens (`MapScreen`, `LandmarksScreen`, `ActivityScreen`, `AddViewScreen`, `DiagnosticsScreen`), Material 3 scaffold, ViewModels.
- `utils`: `LocationHelper`, `NetworkMonitor`.
