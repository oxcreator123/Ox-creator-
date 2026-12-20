# VesperOS 2.1 repair notes

## Applied in this archive
- Added Gradle settings and root plugin declarations (AGP 8.6.1 / Kotlin 2.0.21).
- Kept Java/Kotlin target at Java 17 and pinned the app version to 2.1 / versionCode 4.
- Fixed the invalid Kotlin package-name regular-expression escape in `Bridge.kt`.
- Added `ACCESS_NETWORK_STATE` and a native, read-only `connectivity()` bridge method.
- Kept `INTERNET` permission absent: this project explicitly loads only packaged local WebView assets and blocks external hosts. Add INTERNET only alongside an intentionally designed and reviewed network feature.

## Still not implemented / not verified
- Screenshot capture and screen recording (must use user-visible Android capture consent / MediaProjection; no silent capture).
- A full in-launcher photo library, file manager, and downloads browser. Current methods hand off to Android system pickers/apps.
- Full permission dashboard; current code mainly opens Android settings and uses WebView permission APIs.
- Accessibility service integration. Vesper currently opens Android accessibility settings; it is not itself an accessibility service.
- Antivirus-grade malware detection. `Scanner` is heuristic metadata review only.
- Actual banking / UPI compatibility and device-specific behavior. Launching a bank app does not guarantee its integrity checks, payment flows, or biometric flows will work.
- Successful APK build and physical-device testing. A Gradle wrapper is not included; Android Studio can generate/use a compatible Gradle distribution.

## Important security note
`SecureStore` currently suppresses storage failures. Do not treat a successful `put()` return from the JS bridge as proof that data was durably encrypted; harden the API to report failures before storing security-critical data.
