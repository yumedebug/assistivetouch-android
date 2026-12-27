# AssistiveTouch for Android

Ad-free, open-source floating assistive button for Android, functionally
equivalent to the iOS AssistiveTouch idea without copying Apple's
trademark, artwork, or assets. No ads, no tracking, no analytics,
no network access, and no third-party runtime dependencies
(framework APIs only, Kotlin).

## Features

- Floating orb button drawn over other apps (concentric rings, drawn from scratch)
  - Press squash, idle fade
  - Drag to move, snaps to the nearest screen edge
  - Semi-transparent, adjustable opacity (20-100%)
  - Adjustable size (40-80 dp)
  - Single tap / double tap / long press, each assignable to an action
- Menu (customizable items)
  - Opens by expanding from the orb and closes by shrinking back into it (fade + scale)
  - Home, Back, Recent apps
  - Notifications, Quick settings
  - Screenshot
  - Volume up / down
  - Lock screen, Power menu
  - Gestures submenu
- Custom gestures, executed at screen center via
  `AccessibilityService.dispatchGesture`
  - Tap, double tap, long press
  - Swipe up / down / left / right
  - Pinch in / pinch out (two-finger)
- Settings screen
  - Dark theme card UI, live orb preview, status chips, vector icons, no emoji
  - Opacity and size sliders
  - Tap / double tap / long press action assignment
  - Menu item customization (checkboxes)

## Permissions and why

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw the floating button and menu above other apps |
| Accessibility service (`BIND_ACCESSIBILITY_SERVICE`) | Perform Home / Back / Recents / notifications / quick settings / screenshot / lock / power global actions and dispatch custom gestures. `canRetrieveWindowContent=false`: it cannot read screen content |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the overlay alive while the button is shown |
| `POST_NOTIFICATIONS` | Show the foreground-service status notification on Android 13+ |
| `VIBRATE` | Short haptic feedback when an action fires |

There is deliberately **no `INTERNET` permission**. Settings are stored
only in local `SharedPreferences`.

## Build

Requirements: JDK 17, Android SDK platform 34, Gradle 8.9.

```bash
# If you have Gradle installed:
gradle assembleDebug

# APK output:
# app/build/outputs/apk/debug/app-debug.apk
```

To generate the Gradle wrapper locally (the wrapper jar is a binary and
is not committed):

```bash
gradle wrapper --gradle-version 8.9
./gradlew assembleDebug
```

CI: `.github/workflows/build.yml` builds a debug APK on every push and
uploads it as a workflow artifact.

## Install

1. Install the APK (Android 8.0 / API 26 or newer).
2. Open AssistiveTouch and tap **Allow display over other apps**, then
   allow it for this app.
3. Tap **Enable accessibility service**, find **AssistiveTouch** under
   Installed apps, and turn it on.
4. Tap **Start floating button**.

## Notes and limitations

- Screenshot and lock-screen global actions require Android 9 (API 28)+;
  on older versions they report as unavailable.
- Gestures run at the center of the screen.
- Some OEM skins restrict overlays or accessibility services; behavior
  can vary by device.
- Real-device behavior is not yet verified for every OEM/Android
  version combination.

## License

MIT. See [LICENSE](LICENSE).
