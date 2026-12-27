# Fkt Phone AuditoR — Marketplace Listing

## Product title
Fkt Phone AuditoR — Native Android Smartphone Diagnostics & Repair Shop Source Code

## Short description
A Kotlin and Jetpack Compose Android source-code project for guided smartphone hardware checks, inspection history, PDF device reports, and offline repair-shop workflows.

## Product description
Fkt Phone AuditoR helps users run guided checks for supported phone components, save inspection sessions, compare recorded results, generate Device Passport PDF reports, and manage local repair-shop records. It is a native Android project built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore.

Core workflows are offline-first. The project does not require a cloud account, paid API, or AI API key. Diagnostic results clearly distinguish passed, failed, skipped, unavailable, and inconclusive checks. Hardware availability varies by device and Android version; the app does not claim manufacturer certification.

## Main features
- Guided smartphone hardware diagnostics
- Battery, storage, sensor, and connectivity readings where Android exposes them
- Camera, microphone, speaker, earpiece, flashlight, touch, multi-touch, display, volume-button, and charging checks where supported
- Guided audit flow with pause, resume, retry, skip, and saved progress
- Explicit PASS, FAIL, SKIPPED, UNAVAILABLE, and INCONCLUSIVE states
- Local inspection history and session comparison
- Device Passport PDF and QR report reference
- Offline repair-shop customers, devices, service jobs, and technician notes
- Local backup export, merge, and restore
- English, Hindi, and Marathi resources
- R8 minified release configuration

## Technical details
- Platform: Native Android
- Language: Kotlin
- UI: Jetpack Compose + Material 3
- Database: Room
- Preferences: DataStore
- Camera: CameraX
- QR generation: ZXing
- Minimum SDK: Android 7.0 / API 24
- Compile SDK / Target SDK: 36
- JDK: 17
- Gradle: 8.13 via included wrapper
- Network/API requirement: No paid API or cloud backend required for core workflows

## Included source package
- Complete Android Studio project
- Gradle Wrapper scripts and wrapper JAR
- README and developer documentation
- Codester listing copy and this marketplace listing document
- English, Hindi, and Marathi resources
- Example release-signing properties file (no private keystore or passwords)

## Build
Open the project in Android Studio with JDK 17 and Android SDK 36, or run:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Configure your own release keystore before distributing a signed APK. Never include signing credentials in the marketplace ZIP.

## Buyer customization
The buyer can change the launcher name and translated UI strings in the Android resource folders, application ID and SDK levels in `app/build.gradle.kts`, and launcher artwork in the drawable resources.

## Diagnostic disclaimer
The app reports only the checks and readings available on the current device. Some tests require user observation or may be unavailable on particular hardware. Results are not a manufacturer certification or guarantee of future device condition.

## Search keywords
Android source code, Kotlin app, Jetpack Compose, smartphone diagnostics, hardware test, phone inspection, repair shop app, PDF report, offline Android, Android Studio project
