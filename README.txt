SMART GEO-TAGGED LANDMARKS
CSE 489 - Mobile Application Development

**1. PROJECT OVERVIEW**

Smart Geo-Tagged Landmarks is an Android application developed using Kotlin and XML in Android Studio. It allows users to view, visit, add and manage landmarks using the REST API. Users can explore landmarks on a map, check their scores and view their visit history. The application also supports local caching and offline visit queuing.

**2. FEATURES IMPLEMENTED**

- Display landmarks with their names, images and scores.
- Display landmarks on an interactive map centered on Bangladesh.
- Use different marker colors based on landmark scores.
- Sort landmarks by score and filter by minimum score.
- Retrieve the current GPS location when visiting a landmark.
- Process visit requests in the background and display the returned distance.
- Display visit history with landmark name, time and distance.
- Add new landmarks with a title, coordinates and image.
- Automatically retrieve GPS coordinates when adding landmarks.
- Soft delete and restore landmarks.
- Cache landmark data and queue visits when offline.
- Display success and error messages.
- Provide four navigation tabs: Map, Landmarks, Activity and Add/View.

**3. API USAGE**

Retrofit is used to communicate with the provided REST API.

API URL:
[https://labs.anontech.info/cse489/exm3/api.php](https://labs.anontech.info/cse489/exm3/api.php)

API actions used:

- get_landmarks (GET): Retrieve landmark information.
- visit_landmark (POST): Submit a visit and receive a job ID.
- get_job_status (GET): Check visit status and retrieve distance.
- create_landmark (POST): Create a landmark using multipart form data.
- delete_landmark (POST): Soft delete a landmark.
- restore_landmark (POST): Restore a deleted landmark.

Each API request includes the assigned student key. The API key is configured locally using local.properties and BuildConfig. The existing backend has not been modified.

**4. OFFLINE STRATEGY**

Room Database is used to store landmark information, completed visit history, pending visits and locally tracked deleted landmarks.

When the internet connection is unavailable, the application displays previously cached landmark information. Visit requests are stored locally and queued for background processing.

WorkManager processes queued requests when internet connectivity becomes available. Server job IDs are saved locally so that unfinished jobs can be checked again after application restarts. Retry and backoff mechanisms handle temporary failures.

Once a visit is completed, its information is saved in Room, and the application attempts to refresh the landmark scores. Offline map availability depends on previously cached map tiles.

**5. ARCHITECTURE USED**

The application follows an MVVM and Repository-based architecture.

- UI Layer: Activities, Fragments, XML layouts and RecyclerView adapters.
- ViewModel Layer: Manages UI state and communicates with repositories.
- Repository Layer: Coordinates API requests and local database operations.
- API Layer: Uses Retrofit for backend communication.
- Database Layer: Uses Room for local data storage.
- Worker Layer: Uses WorkManager for background visit processing.

Technologies used:

- Android Studio
- Kotlin
- XML
- Retrofit
- Room Database
- WorkManager
- OpenStreetMap (osmdroid)
- Glide
- Fused Location Provider
- Kotlin Coroutines

**6. CHALLENGES FACED**

- Handling API connectivity problems during testing.
- Displaying map tiles and remote landmark images.
- Handling missing landmark information and image upload errors.
- Processing asynchronous server jobs without blocking the application.
- Maintaining cached data and visit history after application restarts.
- Handling delayed visit processing caused by WorkManager chaining and retries.

The scheduling policy and polling strategy were revised to address visit-processing delays. Final performance requires verification.

**7. HOW TO RUN**

1. Clone the GitHub repository.
2. Open the SmartGeoTaggedLandmarks project folder in Android Studio.
3. Configure the assigned API key in local.properties according to app/build.gradle.kts.
4. Sync the Gradle dependencies.
5. Build and run the application.
6. Allow location permission when requested.
7. Ensure the faculty API is reachable.

Minimum Android SDK: 24.
