# MetroGuide — Tehran Metro Journey Planner

MetroGuide is an offline-first Android application that helps passengers plan a journey across the Tehran Metro network and follow the route one station at a time. The interface is Persian-first and supports right-to-left layout.

> **Project status:** The application has been run successfully by its developer. The build and test commands below are provided for reproducibility; CI/test results should be added after they have been run from a clean environment.

## Features

- Search for metro stations in Persian and English.
- Select and swap origin and destination stations.
- Calculate routes over the bundled metro network using Dijkstra's algorithm.
- Display route segments, line changes, direction, station count, and transfer count.
- Follow an active journey with manual station-by-station confirmation.
- Pause, resume, restart, or finish a journey.
- Restore an active journey after the app is reopened.
- Optional Persian text-to-speech guidance when a Persian TTS voice is available on the device.
- Journey start and completion notifications, subject to Android notification permission.
- Work offline using the station data bundled in the app.

## Deliberate limitations

- **No GPS tracking:** station progress is confirmed manually by the passenger. The app does not request location permission.
- **No live service alerts:** the bundled network data is a static snapshot and is not updated from a live service.
- **No travel-time prediction:** the app does not invent journey durations; it presents station and transfer counts.
- **Network-data gaps:** some open stations are disconnected from the main graph in the upstream snapshot. See [DATA_SOURCE.md](DATA_SOURCE.md).

## Technology

- Kotlin
- Android SDK (compile/target SDK 34; minimum SDK 24)
- Android Gradle Plugin and Gradle Wrapper
- AndroidX libraries and Kotlin Coroutines
- JUnit 4 for local unit tests

## Project structure

```text
app/
  src/main/
    assets/stations.json       Bundled Tehran Metro station dataset
    java/com/metroguide/       Application source code
    res/                       Android resources
  src/test/                    JVM unit tests
gradle/wrapper/                Gradle Wrapper files
DATA_SOURCE.md                 Dataset provenance and known limitations
```

## Build and test

### Requirements

- JDK 17
- Android SDK with Android platform 34 and Build Tools 34.0.0
- Android Studio or another environment capable of invoking the Android Gradle build

The repository includes the Gradle Wrapper. On Windows PowerShell, run:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

On macOS/Linux, run:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Build output is intentionally excluded from version control.

## Data attribution

The bundled station data is based on the community-maintained [Tehran Metro dataset](https://github.com/mostafa-kheibary/tehran-metro-data). See [DATA_SOURCE.md](DATA_SOURCE.md) for attribution, the snapshot date recorded by this project, graph-building rules, and known gaps.

## License

No license has been assigned to the MetroGuide application source code yet. The upstream station dataset has its own license; see its source repository and the attribution details in [DATA_SOURCE.md](DATA_SOURCE.md).
