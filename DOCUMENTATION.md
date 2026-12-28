# Phone AuditorR — Developer Documentation

## 1. Product overview

Phone AuditorR is a Kotlin native Android application built with Jetpack Compose and Material 3. It combines guided device checks, local inspection records, PDF reports, inspection comparison, and repair-shop workflows.

The app is offline-first. Explanations are deterministic and rules-based; they are not generative AI and do not require an AI API key.

## 2. Technology stack

- Kotlin 2.0.21
- Android Gradle Plugin 8.9.1
- Gradle Wrapper 8.13
- Jetpack Compose and Material 3
- AndroidX Lifecycle ViewModel and StateFlow
- Room 2.6.1 for local persistence
- DataStore Preferences for settings
- CameraX 1.4.2
- ZXing Core 3.5.3 for QR generation
- R8 minification and resource shrinking
- JDK 17; compile/target SDK 36; min SDK 24

## 3. Project structure

| Path | Responsibility |
|---|---|
| `app/src/main/java/.../app/navigation/` | Navigation graph and screen registration |
| `app/src/main/java/.../core/data/` | Room database, repositories, and local backup |
| `app/src/main/java/.../core/domain/` | Diagnostic and result-classification rules |
| `app/src/main/java/.../feature/screens/` | Compose screens and user workflows |
| `DeviceDiagnosticsViewModel.kt` | Cached device telemetry and sensor monitoring state |
| `FeatureScreens.kt` | Dashboard, inspection, insights, and settings |
| `RiderTestAssistantScreen.kt` | Guided sequential diagnostic assistant |
| `RepairShopWorkflow.kt` | Customer, device, service-job, and technician workflows |
| `AdvancedWorkflowScreens.kt` | Passport, QR, PDF, and comparison presentation |
| `app/src/main/res/values/strings.xml` | Default English strings |
| `app/src/main/res/values-hi/strings.xml` | Hindi strings |
| `app/src/main/res/values-mr/strings.xml` | Marathi strings |

## 4. Main workflows

### Guided inspection

The inspection screen displays supported readings and guided checks. Result values remain distinct: PASS, FAIL, SKIPPED, UNAVAILABLE, and INCONCLUSIVE. Missing hardware or unsupported APIs are not treated as failures.

### RIDER Test Assistant

The assistant guides the user through one check at a time. It supports pause/resume, skip, retry, stop-and-save, and retrying failed checks. Results are stored against a device-linked inspection session.

### Device Passport and comparison

The Passport workflow creates a timestamped PDF from saved inspection evidence and can generate a QR reference. QR bitmap creation uses a background dispatcher; PDF and file work are dispatched away from the main thread. Comparison screens compare recorded sessions and do not claim that a repair caused a difference.

### Repair Shop Mode

Repair-shop records are local. Customer, device, inspection, service-job, and technician-note lists use lazy lists with stable item keys. Related entities are indexed for list presentation.

## 5. Device telemetry and performance

System-service access and device inventory are centralized in `DeviceDiagnosticsViewModel`. The ViewModel exposes StateFlow state for Compose to observe. Sensor monitoring is registered only while an active sensor test needs live readings and is stopped when monitoring ends or the ViewModel is cleared.

PDF generation and file operations use `Dispatchers.IO`; QR bitmap generation uses `Dispatchers.Default`. QR pixels are populated with `Bitmap.setPixels`. Release builds enable R8 minification and resource shrinking; Room and ViewModel keep rules are in `app/proguard-rules.pro`.

## 6. Localization

English is the default language. Hindi and Marathi resources are stored in their respective Android resource folders. Keep resource names and format placeholders (for example, `%1$s` and `%2$d`) identical across locales.

To add a string:
1. Add it to `values/strings.xml`.
2. Add the matching key to `values-hi/strings.xml`.
3. Add the matching key to `values-mr/strings.xml`.
4. Use `stringResource(R.string.key)` in Compose UI instead of embedding visible static text.

## 7. Permissions and privacy

Camera and microphone access is requested only when the corresponding guided test is started. Hardware checks may be unavailable on devices that do not expose the required component or API. Local backup files can contain customer contact details; users should store exported files securely. Review the manifest and runtime permission flows before changing permission behaviour.

## 8. Build instructions

### Environment

- Android Studio with Android SDK 36
- JDK 17
- Internet access on first build so Gradle Wrapper can download Gradle 8.13 and dependencies

### Build and test

```bash
./gradlew --version
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Windows users can replace `./gradlew` with `gradlew.bat`.

### Release signing

The repository does not include a private signing key. For a marketplace/distribution build, copy `keystore.properties.example` to `keystore.properties` and enter your own keystore path, store password, key alias, and key password. The app Gradle file applies this release signing configuration when the file exists.

If `keystore.properties` is absent (as in public CI), the release build automatically falls back to Gradle's debug signing key so the generated release APK is signed and can be installed for evaluation. A debug-signed APK is suitable for testing, not as a permanent update/signing identity for a published product. Buyers should configure their own private signing key before distributing their customized app.

Keep `keystore.properties`, `.jks`, and `.keystore` files private. They are excluded by `.gitignore`. Do not commit real credentials.

## 9. Continuous integration

GitHub Actions uses the checked-in Gradle Wrapper to run unit tests, assemble exactly two APKs (Debug and minified Release), verify the Release APK signature and package metadata, and start an API 35 x86_64 emulator with KVM acceleration. The emulator workflow installs, launches, checks the process for, and uninstalls both APK variants. CI then packages the Git-tracked source tree as a ZIP and uploads three artifacts: source ZIP, Debug APK, and minified Release APK. The Release APK uses a private release key only when a valid root-level `keystore.properties` is configured; otherwise it uses the temporary debug-signing fallback and is not a permanent marketplace signing identity. Emulator checks do not prove camera, microphone, sensor, torch, or other physical-device behaviour; verify those workflows on representative Android devices before distribution.

## 10. Marketplace packaging checklist

- Include the complete Android Studio source tree and Gradle Wrapper files.
- Include this documentation, the buyer-facing README, and `CODESTER_LISTING.md`.
- Include `keystore.properties.example`, but never include a real keystore or passwords.
- Keep all three localization resource files aligned.
- Build and inspect debug and release APKs before publishing.
- Confirm the application ID, app name, icon, screenshots, and store listing match the delivered source.
- Disclose diagnostic limitations and permission behaviour in the listing.

## 11. Troubleshooting

- **Gradle cannot start:** confirm JDK 17 is selected and the wrapper scripts are executable on macOS/Linux.
- **SDK not found:** install Android SDK Platform 36 and accept the required SDK licenses in Android Studio.
- **Release signing identity:** CI uses debug signing when no private key is configured. Configure a valid root-level `keystore.properties` file and your own keystore for a permanent distribution signing identity.
- **A hardware test is unavailable:** the device may not expose that component or API; this is an expected supported result, not necessarily an app defect.
- **A translated label is missing:** verify the key exists in all three locale files and that placeholders match.

## 12. Product limitations

The app reports observable results from checks it can actually perform. It cannot certify all hardware, infer unavailable battery-health values, guarantee future condition, or prove repair causation from before/after differences. User-guided checks depend on the user's observation.
