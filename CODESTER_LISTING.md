# Codester Store Listing — SMARTPHONE AUDIT by RIDER

## Product title

SMARTPHONE AUDIT by RIDER — Native Android Diagnostics & Repair Shop Source Code

## Short description

A native Kotlin Android app for guided smartphone diagnostics, inspection reports, session comparison, and offline repair-shop management.

## Full description

SMARTPHONE AUDIT by RIDER is a customizable native Android source-code project built with Kotlin, Jetpack Compose, and Material 3. It helps users perform guided device checks, save inspection history, create a shareable Device Passport PDF, compare recorded inspection sessions, and manage local repair-shop records.

The app is designed for offline-first use. Its explanations are deterministic and based on recorded diagnostic evidence; core workflows do not require a cloud account, paid API key, or generative AI service.

Use the project as a foundation for a smartphone diagnostic, refurbishing, or repair-service application. The project includes English, Hindi, and Marathi UI resources and a Gradle Wrapper for reproducible setup.

## Feature list

- Guided smartphone hardware inspection workflows
- Sequential RIDER Test Assistant with pause, resume, skip, retry, and saved progress
- Battery charge and internal storage readings where Android exposes them
- Runtime sensor and connectivity availability checks
- Guided camera, microphone, speaker, earpiece, flashlight, touch, multi-touch, display-colour, volume-button, and charging checks where supported
- Explicit PASS, FAIL, SKIPPED, UNAVAILABLE, and INCONCLUSIVE outcomes
- Local inspection history linked to device records
- Device Passport PDF generation and QR report reference
- Before/after inspection session comparison
- Offline repair-shop customer and device management
- Service jobs, technician notes, and customer acknowledgement records
- Local backup export, merge, and restore
- English, Hindi, and Marathi resource files
- R8 minification and resource shrinking for release builds

## Technical details

- Platform: Native Android
- Language: Kotlin
- UI: Jetpack Compose, Material 3
- Local database: Room
- Preferences: DataStore
- Camera: CameraX
- QR: ZXing
- Minimum Android version: Android 7.0 (API 24)
- Compile SDK / Target SDK: 36
- JDK: 17
- Gradle: 8.13 via included Gradle Wrapper
- Core workflows: Offline-first

## Package contents

- Complete Android Studio project source
- Gradle Wrapper scripts and wrapper JAR
- English buyer README and developer documentation
- Store listing description and feature list
- Keystore properties example (no signing credentials or private keystore included)

## Build requirements

Android Studio, JDK 17, Android SDK 36, and internet access for the first Gradle dependency download. Build with `./gradlew :app:assembleDebug` or `./gradlew :app:assembleRelease`.

## Diagnostic disclaimer

Hardware and Android API support varies by device. Some checks require user observation or may be unavailable. Results describe only the checks performed and are not a manufacturer certification or guarantee of future device condition.

## Customization

Change app identity and SDK settings in `app/build.gradle.kts`, UI translations in the Android string resource folders, and launcher artwork in the drawable/mipmap resources. Configure your own release keystore before producing a signed release.

## Keywords

Android source code, Kotlin, Jetpack Compose, smartphone diagnostics, hardware testing, repair shop, device inspection, PDF report, offline Android app
