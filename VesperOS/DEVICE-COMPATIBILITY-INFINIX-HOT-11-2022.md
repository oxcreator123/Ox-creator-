# VesperOS — Infinix Hot 11 2022 compatibility notes

This build is configured for the Infinix Hot 11 2022 (model X675) as an Android launcher app, not as replacement firmware.

## Device target
- Android 11 / XOS 10 Lite is the reported factory software for this model.
- 4 GB RAM and Unisoc T610: keep the launcher UI lightweight and avoid continuous heavy animations.
- 1080 × 2400 display: the UI should use responsive CSS sizing rather than fixed pixel dimensions.

## Existing Android project settings
- `minSdk 28`: Android 9 and newer; Android 11 meets this requirement.
- `targetSdk 34`, `compileSdk 34`.
- Java 17 / Kotlin JVM target 17.
- Portrait launcher activity with HOME and LAUNCHER intent filters.

## Build
The GitHub Actions workflow at `.github/workflows/build-apk.yml` builds a debug APK using Gradle 8.7 and Java 17. It uploads `app-debug.apk` as a workflow artifact.

## Important limitations
- This is an Android launcher application, not a replacement Android operating system.
- Actual install, default-launcher selection, screen recording, notification access, app discovery, and OEM behavior still need to be tested on the physical X675 handset.
- Android 11 supports the declared minimum SDK, but that does not guarantee every OEM-specific feature will behave identically.
- The debug APK is for personal testing. A release APK should be signed with a private signing key before distribution.
