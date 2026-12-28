# Phone AuditorR

**Know Your Phone. Trust Every Test.**

Phone AuditorR is a native Android application for guided smartphone checks, evidence-based inspection records, device history, PDF reporting, and repair-shop workflows.

## Key features

- Guided hardware checks: battery and storage readings, sensor availability, connectivity, camera, microphone, speaker/earpiece, flashlight, touch, multi-touch, volume controls, display colours, and charging checks where supported.
- RIDER Test Assistant with step-by-step offline checks, pause, resume, retry, skip, and saved progress.
- Clear PASS, FAIL, SKIPPED, UNAVAILABLE, and INCONCLUSIVE result states.
- Device Passport PDF reports and QR report references.
- Device-linked inspection history and before/after session comparison.
- Repair Shop Mode for local customers, devices, service jobs, technician notes, and linked reports.
- Local backup export, merge, and restore.
- Offline-first core workflows with no account, server, or paid API requirement.
- English, Hindi, and Marathi UI resources.

## Requirements

- Android Studio with Android SDK 36
- JDK 17
- Gradle 8.13 (included Gradle Wrapper)
- Android 7.0 (API 24) or newer

## Open and build

1. Download or clone this repository.
2. Open the project folder in Android Studio and sync Gradle.
3. Build a debug APK:

   ```bash
   ./gradlew :app:assembleDebug
   ```

4. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.

On Windows, use `gradlew.bat :app:assembleDebug`.

## Create a signed release

1. Copy `keystore.properties.example` to `keystore.properties` in the project root.
2. Create or select your own Android release keystore.
3. Set `storeFile`, `storePassword`, `keyAlias`, and `keyPassword` in `keystore.properties`.
4. Run `./gradlew :app:assembleRelease`.

The release build uses your keystore when `keystore.properties` is present. Without it, Gradle uses the built-in debug signing configuration as a temporary evaluation fallback, so the release APK is signed but does not have a private production signing identity. Configure your own keystore before distributing the app; do not use the CI fallback APK as the permanent marketplace signing identity. Never commit your keystore or real passwords.

## Customization

- App name and UI text: `app/src/main/res/values/strings.xml` and the `values-hi` / `values-mr` folders.
- Application ID and SDK levels: `app/build.gradle.kts`.
- Launcher artwork: `app/src/main/res/drawable/` and mipmap resources.
- Navigation: `app/src/main/java/com/rider/smartphoneaudit/app/navigation/`.
- Feature workflows: `app/src/main/java/com/rider/smartphoneaudit/feature/screens/`.

See [DOCUMENTATION.md](DOCUMENTATION.md) for architecture, permissions, build setup, and release preparation. See [CODESTER_LISTING.md](CODESTER_LISTING.md) for the Codester listing and [MARKETPLACE_LISTING.md](MARKETPLACE_LISTING.md) for SellAnyCode and Qxel listing copy.

## Diagnostic limitations

Results describe only checks actually performed on the current device. Hardware and Android API support vary by manufacturer and OS version. Guided checks depend on user observation; unavailable or skipped checks are not passes. The app does not certify every internal component or guarantee future device condition.

## Privacy

Inspection and repair-shop records are stored locally in the app database. Camera and microphone permissions are requested only for their related user-started checks. Exported reports and backup files may contain user-entered customer information; store and share them carefully.

## License and support

This source-code product is intended for customization by its purchaser. Review the license and support terms supplied with your marketplace purchase before redistribution. Use the seller's supplied support channel for project-specific questions.
