# Build and first-launch checklist

## Build from Android Studio
1. Install Android Studio and JDK 17.
2. Install Android SDK Platform 34 and matching build tools.
3. Open the `android/` directory (not the ZIP root) as the project.
4. Allow Gradle sync to finish.
5. Select the `app` configuration and build a debug APK.
6. Install the generated APK on the handset.

## On the target handset
1. Open Vesper and set it as the default Home app when Android prompts.
2. Verify Home, Back and app drawer behavior.
3. Open Gallery and Files; these are Android-provided apps/pickers, not standalone Vesper apps.
4. Take a screenshot; verify `Pictures/Vesper`.
5. Start screen recording; approve Android's screen-capture consent dialog. Stop recording and verify `Movies/Vesper`. Android 9 stores the recording in Vesper's app-specific Movies directory.
6. Test notifications only after manually enabling Vesper notification access.
7. Open each required banking / UPI app and check its own login and security behavior. Vesper cannot guarantee transaction support or bypass device-integrity checks.
8. Reboot and repeat the launcher / app launch checks.

## Known limits
- Vesper is a launcher app, not a full operating system, ROM, kernel, or replacement firmware.
- System toggles that Android restricts open Android Settings instead of being changed silently.
- Full in-app Photos and Files applications, a Vesper AccessibilityService, and an antivirus-grade scanner are not included.
- APK compilation and physical-device testing were not possible in the current build environment; do not treat this source archive as a verified release APK.
