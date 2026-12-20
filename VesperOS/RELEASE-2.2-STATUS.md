# VesperOS 2.2 — honest completion status

## Changes in this release
- iPhone-inspired visual refinement: Dynamic Island-inspired top pill, squircle icons, glass dock, revised wallpaper and spacing.
- Native screenshot capture for the Vesper app window, saved to Pictures/Vesper using MediaStore.
- Screenshot launcher app entry.
- Android Storage Access Framework folder picker for Files.
- Installed Gallery app preferred before Photo Picker fallback.
- Version set to 2.2 (versionCode 5).

## Remaining work
- Screen recording: not implemented. Must use MediaProjection user consent and a foreground service.
- A full Photos app and a full in-app file manager are not implemented.
- Permission dashboard: partial; Android app details/settings are still the source of truth.
- Accessibility service: not implemented; Android accessibility settings are opened instead.
- Network status is read-only; Android owns network toggles.
- Security scanner is heuristic only, not antivirus.
- Banking / UPI compatibility is unverified and must be tested on physical devices.
- APK build and runtime tests have not been run in this environment.

## Security boundaries
- Screenshot feature captures only the Vesper window. It does not capture other apps or secure banking screens.
- The launcher does not request broad storage, SMS, call-log, or all-packages permissions.
- Android system consent and permission dialogs remain in control.
