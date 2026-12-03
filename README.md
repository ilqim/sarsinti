# Sarsıntı

**Sarsıntı** (Turkish for *tremor*) is an earthquake tracking and preparedness app for Android. It shows live earthquake data from AFAD (Turkey's Disaster and Emergency Management Authority), notifies you about quakes that match your own magnitude and distance rule, asks "Did you feel it?" to show how strongly each district felt a quake, and lets you see who in your family is safe and who needs help after an earthquake.

## Features

| | Feature | Details |
|---|---|---|
| 📋 | **Earthquake tracking** | Live AFAD data (M2.0+, last 7 days) in a list and on an OpenStreetMap map. Color-coded magnitudes, distance to your location, and a detail page with a small map and nearby quakes. Works offline from the last saved data. |
| 🔎 | **Filters** | Magnitude (M2+ / M3+ / M4+ / M5+), date (24 hours / 7 days), province (searchable) and distance to your location (50–500 km). |
| 📊 | **Statistics** | Hourly (24 hours) and daily (7 days) earthquake counts, magnitude distribution, the ten most active provinces and a summary of quakes near you. |
| 🔔 | **Personal alerts** | Notifications for quakes that match your rule (e.g. "M4+ within 100 km") or happen in provinces you follow. A background check runs about every 15 minutes (WorkManager). |
| 🙋 | **"Did you feel it?"** | Answer from the notification or the detail page: *I'm safe* (with a 1–5 intensity), *I need help* or *Didn't feel it*. A live summary shows how strongly each district felt the quake. Only province and district are shared, never exact coordinates. |
| 👨‍👩‍👧 | **Family circle** | Join with a 6-digit invite code (up to 10 people). A live board grouped by earthquake shows how each member answered. A help request stays on top, with a 112 button, until the person marks themselves safe. Answers are sent instantly; the current location is added when available. |
| 🆘 | **Help screen** | Large "Call 112" button (opens the dialer), request status, a loud whistle sound and AFAD's advice for people trapped under rubble. Also works for users who are not in a family circle. |
| 🎒 | **Emergency kit** | Checklist based on AFAD guidance, in two sections: *under rubble* and *after the quake*. Quantities scale with household size (water, food, blankets…), with expiry-date reminders, a 6-monthly check reminder and progress bars for essential and recommended items. |
| 📍 | **Assembly areas** | Nearest emergency assembly points around your home or current location, sorted by straight-line distance, with one-tap directions and a map layer. All ~700 assembly points mapped in OpenStreetMap for Turkey ship with the app, so it works offline; the Overpass API refreshes them in the background. Links to the official e-Devlet lookup. |
| 🏠 | **Home screen & widgets** | The quake that matters to you, the latest quake in Turkey, a last-24-hours summary and quick actions. Two home screen widgets (Jetpack Glance): the latest quake matching your rule, and your family circle's status. |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, Navigation Compose (type-safe routes); charts drawn with Compose
- **Architecture:** MVVM + Repository, manual dependency injection (`AppContainer`)
- **Networking:** Retrofit, OkHttp, Kotlinx Serialization
- **Local data:** Room (offline cache, KSP), DataStore (settings, location)
- **Location:** Android `LocationManager` (one-time, foreground only) + `Geocoder`; a bundled list of 81 provinces and 973 districts
- **Background work:** WorkManager
- **Widgets:** Jetpack Glance
- **Maps:** osmdroid (OpenStreetMap); assembly areas bundled from OpenStreetMap and refreshed via the Overpass API
- **Backend:** Firebase Authentication (anonymous), Cloud Firestore (security rules in `firestore.rules`), Firebase Cloud Messaging (token)
- **Build:** Android Gradle Plugin 9, Kotlin 2.3, Gradle version catalog

### Architecture

```
AFAD API ──────────────► Android app ◄──────► Firebase (Auth + Firestore)
Overpass API (assembly) ─┘                     felt reports, family circle

App:  UI (Compose) → ViewModel → Repository → Room / DataStore / Retrofit / Firebase
      WorkManager: earthquake check (~15 min), kit reminders (daily)
```

The earthquake list is offline-first: the repository fetches data from AFAD, writes it to Room, and every screen reads from Room. The app keeps the last 8 days of M2.0+ earthquakes (quakes below M2 are usually not felt), so filters, the map and the statistics work instantly and without internet. After the first load, each refresh only asks AFAD for the last few hours.

**Why 7 days, not 30?** AFAD's public event API (`apiv2`) only returns roughly the last 8 days; older ranges come back empty. AFAD's catalog service that serves older data requires a signed-in session, so the app uses the public API.

**Privacy:** Your location is stored only on the device, and alert rules are evaluated on the device. Felt reports store only province and district, never exact coordinates, and the summaries are computed on the device. A member's location is shared only within their own circle, and only when they answer an earthquake. A user's Firestore document holds only a display name and the notification token. Background location permission is not used.

## Build & Run

### Requirements

- Android Studio with **Android SDK Platform 37** installed (the project uses Android Gradle Plugin 9.2 and Gradle 9.4 through the included wrapper)
- JDK 17 or newer (the JDK bundled with Android Studio works)
- An Android device or emulator running **Android 8.0 (API 26)** or newer
- A free Firebase project (Spark plan is enough)

### 1. Clone and open

```
git clone https://github.com/ilqim/sarsinti.git
```

In Android Studio, choose **File → Open**, select the `sarsinti` folder and wait for the Gradle sync to finish.

### 2. Connect your own Firebase project

The Firebase configuration file is not part of the repository, so the app needs to be connected to your own Firebase project before it can be built:

1. In the [Firebase console](https://console.firebase.google.com), create a project and add an **Android app** with the package name `com.ilkimeren.sarsinti`.
2. Download `google-services.json` and put it in the `app/` folder (`app/google-services.json`).
3. **Authentication → Sign-in method:** enable **Anonymous**.
4. **Firestore Database:** create a database (production mode).
5. **Firestore Database → Rules:** replace the rules with the contents of [`firestore.rules`](firestore.rules) from this repository and click **Publish**.

Earthquake data (AFAD), map tiles and assembly areas (OpenStreetMap) do not need an account or an API key.

### 3. Run

Select a device or emulator and click **Run ▶** (`app` configuration), or install a debug build from the command line:

```
./gradlew installDebug
```

On Windows PowerShell use `.\gradlew installDebug`. Unit tests run with `./gradlew test`.

On first launch the app asks for your home location (optional) and for notification permission. Debug builds include **Settings → Developer tools**, which can create test earthquakes to try notifications and "Did you feel it?" without waiting for a real quake.

## Tests

Unit tests cover: AFAD response parsing (against a real sample response), UTC → Turkey time conversion, the refresh window, filters and distance, province search, geocoder name matching, map marker sizes, statistics, alert rules, emergency kit quantities and expiry reminders, display name rules, felt-report summary, eligibility and demo data, invite codes and the family circle board, assembly-area search and home-page summaries.

## Data Sources

- Earthquake data: [AFAD](https://deprem.afad.gov.tr) (event times are published in UTC; the app shows Turkey time, UTC+3)
- Map tiles and assembly areas: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors (assembly areas via the Overpass API)
- Official assembly area lookup (linked, not scraped): [e-Devlet](https://www.turkiye.gov.tr/afet-ve-acil-durum-yonetimi-acil-toplanma-alani-sorgulama)
- Province and district list: [turkiye-api](https://github.com/ubeydeozdmr/turkiye-api) (MIT license)

---

**Developer:** İlkim Eren