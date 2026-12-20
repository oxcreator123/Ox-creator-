# Vesper OS 2.0 Launcher

Updated Android launcher project (Kotlin + locked-down local WebView UI) with iPhone 16 Pro–inspired styling.

## What Was Fixed & Added in 2.0
- **MainActivity.kt**: Keeps pending WebView camera `PermissionRequest` and grants it inside `onRequestPermissionsResult()`; API 33+ `registerReceiver` flag; unregisters `torchCallback` in `onDestroy()`; safe JS evaluation guards.
- **SecureStore.kt**: AES-256 `EncryptedSharedPreferences` backed by Android Keystore; encrypted data is not silently deleted if Keystore access fails.
- **Bridge.kt**: Added Android Photo Picker (`openGallery`), SAF File Manager (`openFileManager`), Downloads shortcut (`openDownloads`), expanded system panels (`storage`, `cast`, `date`, `locale`), real display/ABI device info, and safe banking/UPI app launching via standard `ACTION_MAIN` / `CATEGORY_LAUNCHER` intents.
- **AndroidManifest.xml / build.gradle**: Bumped to `versionCode 3`, `versionName '2.0'`, added `<queries>` for Photo Picker, SAF, dialer, SMS, browser, geo, and launcher apps. No VPN, no proxy, no SMS/call-log reading, no unrestricted storage access.

## Build Instructions
1. Open `VesperOS-2.0/android` in **Android Studio**.
2. Sync Gradle (`compileSdk 34`, `minSdk 28`, Java 17).
3. Run on a physical Android device or emulator.
4. Press Home and choose **Vesper OS > Always**.

## Permissions & Limitations
- **Camera**: Requested at runtime when opening the Camera app.
- **Notifications & Media**: Requires user to grant Notification Access in Android Settings.
- **Banking / UPI Apps**: Launched via original Android intents without modification or interception; actual UPI transaction compatibility must be tested on a physical device.
- **Security Scanner**: 15 static heuristic checks only — **not** an antivirus.
- **Screen Recording / Screenshot**: Android restricts silent screen recording/screenshots; use Android's system Quick Settings tiles or MediaProjection consent.


## VesperOS 2.2 development update

This update refines the iPhone-inspired launcher presentation (squircle app icons, Dynamic Island-inspired top element, glass dock and revised wallpaper) while retaining Android-native app launching and settings boundaries.

### Implemented in this update
- Native screenshot capture of the Vesper launcher window using Android PixelCopy.
- Saves screenshots to `Pictures/Vesper` through MediaStore (no broad storage permission).
- Added a Screenshot app entry in the launcher.
- File Manager now opens Android's Storage Access Framework folder picker.
- Gallery launch now prefers the installed Android gallery app before the system photo picker fallback.
- Android version metadata updated to 2.2 / versionCode 5.

### Still not complete / not verified
- Screen recording is not implemented. Android MediaProjection consent and a foreground recording service are still required.
- Full in-launcher Photos and File Manager experiences are not implemented; the launcher delegates to Android's system picker/apps.
- No privileged control of Wi-Fi, Bluetooth, mobile data or airplane mode; Android restricts these operations for ordinary apps.
- Security review remains heuristic and is not antivirus.
- Banking / UPI apps must be tested on the target handset; Vesper does not bypass their security checks.
- No successful APK build or physical-device test is claimed in this source archive.

### Build prerequisites
- Android Studio / Gradle 8.7-compatible environment
- JDK 17
- Android SDK Platform 34
- Android Gradle Plugin 8.6.1 and Kotlin Android plugin 2.0.21


## VesperOS 2.3 device test candidate
Open the `android` folder in Android Studio with JDK 17 and Android SDK Platform 34. Sync Gradle, build a debug APK, then install on the target handset. Screen recording requires Android's own capture consent prompt and displays an ongoing notification. See `RELEASE-2.3-STATUS.md` for limitations and the physical-device test checklist.

## Cloud APK build (Infinix Hot 11 2022)

A GitHub Actions workflow is included at `.github/workflows/build-apk.yml`. Push this project to a GitHub repository, open **Actions**, select **Build VesperOS APK**, and choose **Run workflow**. When it completes, download the `VesperOS-Android-APK` artifact. The project targets Android 9+ (`minSdk 28`), so the Infinix Hot 11 2022 running Android 11 meets the declared OS minimum. See `DEVICE-COMPATIBILITY-INFINIX-HOT-11-2022.md` for device notes and testing limitations.
