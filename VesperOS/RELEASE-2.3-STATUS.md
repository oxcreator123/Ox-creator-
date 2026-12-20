# VesperOS 2.3 — device test candidate

## Added in 2.3
- User-consented screen recording through Android MediaProjection.
- Foreground media-projection service with persistent notification.
- Recording output published to Movies/Vesper on Android 10+; Android 9 uses the app-specific Movies directory.
- Control Center recording action with stop action.
- App-local status broadcast is not exported.
- Network status permission is explicitly ACCESS_NETWORK_STATE only; no INTERNET permission is requested.
- Version metadata: 2.3 / versionCode 6.

## Existing functionality
- WebView loads packaged assets only; non-local web requests are blocked.
- App drawer discovers launchable apps using package visibility queries.
- Gallery and Files delegate to Android apps / Storage Access Framework.
- Screenshot captures only the Vesper launcher window and saves under Pictures/Vesper.
- Notification access is opt-in through Android Settings.
- Banking / UPI apps launch through their normal Android launch intents.

## Still not complete / not verified
- This is an Android launcher, not a replacement Android OS or firmware.
- A full in-app Photos library and full in-app file manager are not implemented.
- A granular in-app permission dashboard is not implemented; Android App Info remains authoritative.
- Vesper does not provide its own AccessibilityService; Android accessibility settings remain available.
- Security scanner is heuristic and is not antivirus / Play Protect.
- Banking / UPI compatibility, OEM behavior, screen recording, screenshot and launcher role must be tested on the target handset.
- No APK build has been verified in this environment because Gradle / Android SDK are unavailable here.

## Target handset test checklist
1. Install debug APK on the target phone.
2. Set Vesper as default Home app, then test Home / Recents / Back.
3. Test gallery, SAF folder picker, Downloads, screenshot save.
4. Start screen recording and approve Android's screen-capture prompt; stop and verify Movies/Vesper.
5. Grant notification access only if desired; verify notifications and media.
6. Test each banking / UPI app launch and its own security checks; do not test transactions with real money during initial validation.
7. Test camera permission, torch, network status, rotation, battery, and app drawer after reboot.
8. Check Android Settings > Apps > Vesper > Permissions and battery settings.

## Android security boundaries
- Screen recording requires explicit Android user consent each session. Secure windows and protected content remain subject to Android capture restrictions.
- Vesper does not silently toggle restricted system settings, bypass banking protections, read SMS/call logs, or request QUERY_ALL_PACKAGES.
- Wi-Fi, Bluetooth, mobile data and airplane controls open Android's own settings rather than claiming unauthorized direct control.
