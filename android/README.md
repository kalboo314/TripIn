# TripIn for Android

A native Android port of the TripIn iOS app, written in Kotlin with Jetpack Compose.
It has the same screens, the same AI agent and ML features, and the same Firestore
data, so one account works on both platforms.

## Open in Android Studio

1. **File ▸ Open…** and select this `android/` folder (not the repo root).
2. Let Gradle sync. The JDK that ships with Android Studio is fine (the code targets Java 17).
3. Do the Firebase and API-key setup below, then run the `app` configuration on a device or an
   emulator **with Google Play services** (Maps, Firebase and ML Kit need them).

Toolchain: AGP 8.13, Gradle 8.14.3 (wrapper), Kotlin 2.2, compileSdk/targetSdk 36, minSdk 28 (Android 9).

## Setup

### 1. Firebase
1. In the Firebase console, open the TripIn project and **add an Android app** with package
   name `com.njxzu.tripin`.
2. Download `google-services.json` into `android/app/`. The file is git-ignored.
3. Email/password Auth and Firestore are already enabled for the iOS app, so nothing else is needed.
   The rules in [`../firestore.rules`](../firestore.rules) apply to both platforms.

Without `google-services.json` the app still builds and launches, but it shows a
"Firebase isn't configured" screen in place of the login screen.

### 2. API keys
Copy `local.properties.example` into `local.properties` (also git-ignored) and fill in:

| Key | Used for |
|---|---|
| `OPENWEATHER_API_KEY` | 5-day forecast (`/data/2.5/forecast`) |
| `GOOGLE_PLACES_API_KEY` | Places Text Search, Details, Photos, Autocomplete, and Distance Matrix |
| `DEEPSEEK_API_KEY` | `deepseek-chat` travel agent and multi-agent trip planner |
| `MAPS_API_KEY` | *(optional)* Maps SDK for Android. Defaults to the Places key |

The keys are compiled into `BuildConfig`. If the Maps key is missing, the map previews are hidden.
Make sure **Maps SDK for Android** is enabled on whichever Google key you use for maps.

## Building from the command line
```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # JVM unit tests
./gradlew lintDebug
```

## How the iOS pieces map to Android

| iOS | Android |
|---|---|
| SwiftUI + `ObservableObject` | Jetpack Compose + `ViewModel` with Compose state |
| `NavigationStack` / sheets | Navigation Compose (`ui/navigation/AppNavigation.kt`) |
| MapKit | Google Maps Compose |
| `CLLocationManager` + `CLGeocoder` | Fused Location Provider + `Geocoder` |
| EventKit | `CalendarContract` |
| `@AppStorage` | `SharedPreferences` (`PacePreferences`) |
| FirebaseFirestoreSwift `Codable` | Explicit maps in `FirestoreMappers`, using the same field names and types |
| `TravelRecommender.mlmodel` | Same model exported to JSON and evaluated in Kotlin (`core/ml/TabularModels.kt`) |
| `DurationEstimator.mlmodel` | Same model exported to JSON and evaluated in Kotlin |
| `SceneClassifier.mlmodel` | ML Kit image labeling with keyword mapping (see below) |

### ML models
Both tabular CoreML models (the 50-tree category recommender and the visit-duration GLM) are
exported by `tools/export_coreml_models.py` to `app/src/main/assets/ml/*.json`, then evaluated in
pure Kotlin. `ModelParityTest` checks the Kotlin results against ~2,000 predictions from an
independent evaluator of the original `.mlmodel` files (`tools/make_ml_fixtures.py`). Labels match
exactly, and probabilities and hours agree to 1e-6.

The iOS `SceneClassifier` is built on Apple's private VisionFeaturePrint extractor, which can't run on
Android. Photo scenes are classified with ML Kit's on-device image labeler instead, mapped to the
same categories (beach / nature / cultural / outdoor).

### Small behaviour differences
- On Home, the **Photo** shortcut opens the Photo Search flow (photo → scene → city → places).
- In Edit Trip, you reorder stops with up/down buttons instead of drag handles.
- In Photo Search, **Use Current Location** fills in your current city rather than opening Near Me.

## Project layout
```
app/src/main/java/com/njxzu/tripin/
├── config/         API keys from BuildConfig
├── core/
│   ├── agent/      DeepSeek agent loop, tool definitions, multi-agent planner
│   ├── calendar/   Add itinerary to the device calendar
│   ├── firebase/   Auth, Firestore, iOS-compatible mappers
│   ├── location/   Current city, travel-time estimates
│   ├── ml/         Recommender, duration estimator, scene classifier, travel pace
│   ├── network/    Weather, Places, Distance Matrix (OkHttp + kotlinx.serialization)
│   └── util/       Images, formatting, navigation hand-off
├── model/          Data models
├── viewmodel/      One ViewModel per screen
└── ui/             Theme, shared components, navigation, screens
```
