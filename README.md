# Cleankets

> **Status:** v0.1.0 — experimental. Cleankets clears app caches by driving Android Settings through an Accessibility service. It targets Pixel / AOSP first. No root, no Shizuku, no direct file deletion.

## Table of contents

- [What it actually does](#what-it-actually-does)
- [What it does not do](#what-it-does-not-do)
- [How it works](#how-it-works)
- [Safety rules](#safety-rules)
- [Build and run it yourself](#build-and-run-it-yourself)
- [Project layout](#project-layout)
- [Play Store note](#play-store-note)
- [Known limitations](#known-limitations)
- [Command reference](#command-reference)

## What it actually does

1. Walks you through a three-step checklist: **Allow restricted settings**, enable the **cache assistant**, and grant **Usage access**. Steps 2–3 are observed automatically; step 1 is confirmed by you because Android exposes no API for it.
2. Scans cache sizes when you tap **Scan caches**; it never reads storage stats on startup. Apps with a confirmed 0-byte cache are omitted; unknown sizes stay visible as **Unknown**.
3. Shows one smooth list: status chips, scan totals that update as you select or deselect, and app rows with stable keys. The primary button and the Setup guide / Diagnostics links sit in a fixed footer, so they never move as the list grows.
4. For each selected app, opens `Settings → App info`, then follows either `Storage & cache → Clear cache` or `Clear data → dialog → Clear cache`. A dimmed accessibility overlay shows one stable line per app — `n / total`, the app label, and "Cleaning cache" — instead of flickering through phases when apps finish quickly; phase transitions are recorded in Diagnostics. If the Storage row is below the fold, Cleankets scrolls the real scrollable Settings area one step per changed tree and waits for the next event.
5. Verifies each attempt. **"Cleared and verified"** is reported only when Settings shows a disabled Clear cache control, the cache size drops, or Settings returns to App info after a cache screen. An unverified click is never a success.
6. Returns to Cleankets automatically when the batch ends or you press Stop; the overlay is removed at the same time. A finished batch also triggers one fresh Scan so a cleaned app no longer appears in the list. A local Diagnostics screen with a silent circular Copy button and a three-line settings menu are available. System Back follows the same return target as the top-left arrow; on Progress it stops the batch instead.

The launcher icon is the supplied SVG converted to a vector drawable, with its lavender background and purple mark intact. Cold starts use AndroidX Core SplashScreen with the same lavender `#F5E6FD` background and the purple mark alone on top, with no artificial delay. In Settings → About, **Version** stays on one row with the label on the left and the installed version on the right. Each Scan row reads checkbox → app icon → app name and package → cache size.

Android does not tell a third-party app how many bytes were freed, so no exact reclaimed number is claimed. Caches whose size cannot be read are labelled **Unknown**, never `0 B`.

Measured from this checkout: debug APK **18,888,601 B**, release APK **1,161,661 B**, release AAB **2,823,826 B** (R8 + resource shrinking enabled). The AAB is the number that matters for Play download size.

## What it does not do

- Does not delete another app's cache files directly.
- Does not press **Clear data**, **Clear all data**, **Force stop**, **Uninstall**, or **Disable**.
- Does not tap coordinates or send blind key events.
- Does not start a batch just because you enabled the service.
- Does not store, upload, or transmit screen content.
- Does not resume a batch after process death.

## How it works

`CleanupEngine` is a deterministic, user-started state machine covered by pure JVM unit tests. It advances only on real Settings events: no per-app sleep and no timer decides success. After moving to the next app it ignores content events until a real window change proves the new Settings screen is live, so a late event from the previous app can never click the wrong control. The same guard applies after pressing the Storage entry: a final CONTENT_CHANGED from App info can no longer be mistaken for "Storage has no scrollable area" before the Storage screen actually arrives. On vendors that keep the same activity, a visible cache/dialog control is accepted as proof instead of requiring WINDOW_STATE_CHANGED. When scrolling reaches the end and `ACTION_SCROLL_FORWARD` is refused, the engine gives the final tree one more event to prove the Storage row is visible before reporting failure; Diagnostics dumps that tree. Verification comes from a disabled Clear cache control, a measured cache-size drop, or a fresh App info frame whose fingerprint differs from both the pre-navigation frame and the frame where Clear cache was pressed — a stale transition can no longer be mistaken for completion. Every decision writes one local `verify <package>: baseline/after/disabled/kind -> reason` line to Diagnostics. The 120-second watchdog is an emergency brake that is reset for each app, so a slow earlier app cannot consume the last app's window; it cancels the batch and can never mark an app as cleaned.

`ControlMatcher` runs on an Android-free snapshot of the accessibility tree. It locates the cache control by a specific view id or a recognized label, then climbs to the nearest clickable ancestor — a plain `Storage & cache` TextView without a view id is enough on vendor Settings. When the same phrase appears more than once, every match is tried: a non-clickable header can no longer hide the real row behind it. Only nodes that advertise `ACTION_CLICK` are returned as enabled targets; a disabled match never climbs to an enabled parent, and any candidate whose subtree contains a destructive control is still rejected. A sibling `Clear data` button or a `Clear data` dialog title is allowed because it is navigation only, never deletion. Matching is phrase-based, uses both `text` and `contentDescription`, and covers English and Indonesian Settings. The service requests `flagReportViewIds`, without which Settings view ids can be missing.

Immediately before a press, `press()` re-reads a fresh tree, re-matches by identity if the child order changed, and `ClickGuard` verifies the live node: same control, enabled, clickable, `ACTION_CLICK` present, and not destructive. A clickable vendor row often has no id or text of its own — its name lives in a child TextView — so both the fresh snapshot and the live gate compare identity through descendant labels too. A destructive label appearing in that live subtree still rejects the click even when the id matches. A rejected click is logged with those facts in Diagnostics instead of being reported as a vague Settings failure. `NodeGuard` resolves the chosen path back to a live node; there are no coordinate taps or blind key events. When no row is visible it finds the node that actually exposes `ACTION_SCROLL_FORWARD` — never the window root, never a dialog — and scrolls once per changed tree fingerprint, bounded to six distinct attempts. Cache sizes come from `StorageStatsManager` behind Usage access; that read is explicit and read-only.

The progress overlay is added by the accessibility service as `TYPE_ACCESSIBILITY_OVERLAY`, not `SYSTEM_ALERT_WINDOW`, so no "draw over other apps" permission is requested. It is `FLAG_NOT_FOCUSABLE` and `FLAG_NOT_TOUCHABLE`: Settings remains the active window and the card cannot steal touches. It exists only while a batch you started is active and is removed on finish, stop, interrupt, watchdog, or service destruction.

## Safety rules

- The service only subscribes to system Settings handlers (`com.android.settings` plus known vendor helpers), so it never receives events from ordinary apps.
- `isAccessibilityTool` is deliberately **not** set. Cleankets is a cleaner, not an assistive technology.
- In-product disclosure and affirmative consent come before the Accessibility settings link.
- No fixed per-app delay drives the run. The device determines the pace; a missing control is reported as `UNKNOWN`, never as success.
- Destructive labels are rejected even when nested, and unknown outcomes can never be promoted to success.
- When the batch ends, Cleankets brings itself back to the foreground; the user is never left stranded in Settings.
- Settings and Cleankets itself are excluded from the target list.

## Build and run it yourself

Everything below runs from the project root in PowerShell. You need JDK 17 or
newer and an Android SDK (platform 37 + build-tools 36.0.0); Android Studio
installs both. `local.properties` with `sdk.dir` is created automatically by
Android Studio, or you can set the `ANDROID_HOME` / `JAVA_HOME` environment
variables for your terminal session.

```powershell
# Optional: only needed if the SDK and JDK are not found automatically
$env:ANDROID_HOME = "C:\Users\<you>\AppData\Local\Android\Sdk"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

# Run the JVM unit tests for the safety rules and state machine
.\gradlew.bat testDebugUnitTest

# Build a debug APK
.\gradlew.bat assembleDebug

# Install it on a connected device
.\gradlew.bat installDebug

# Build a release APK (signed when release.jks and its password are present)
.\gradlew.bat assembleRelease

# Build a release AAB (for Play Console) and see its size
.\gradlew.bat bundleRelease
Get-Item app\build\outputs\bundle\release\app-release.aab | Select-Object Length
```

Release builds are signed with `release.jks`, a local development keystore. Its
password is stored in `local.properties`, which is gitignored together with all
`*.jks` files. For a real Play release, replace this keystore with one you control
and back it up — an Android signing key cannot be changed after publication.
Debug builds, unit tests, and CI work on a fresh clone without the keystore; a
release build made without it is simply unsigned.

Open the folder in VS Code with:

```powershell
code .
```

Recommended extensions:

```powershell
code --install-extension JetBrains.kotlin-server
code --install-extension AndroidGradleTools.android-ide-extension
```

Uninstall the legacy Kotlin extension first if it is present:

```powershell
code --uninstall-extension JetBrains.kotlin
```

On the device:

1. Accept the in-app disclosure.
2. In the setup checklist, tap **Open app info**, then use the three-dot menu → **Allow restricted settings** and confirm with your lock screen. Return and tick "I allowed restricted settings".
3. Tap **Open Accessibility**, switch on **Cleankets cache assistant**, and return.
4. Tap **Open Usage access** and allow it so cache sizes can be read and verified.
5. When all three steps show a tick, tap **Continue**, then **Scan caches**, select apps, and start. Cleankets returns to itself when the batch ends.
6. The three-line button in the top-right corner opens Settings: permission status, Setup guide, Diagnostics, safety limits, privacy note, the reset button, and finally the installed version at the bottom. Diagnostics has Refresh, Clear, and a silent circular Copy button beside Clear.

## Project layout

```text
app/src/main/kotlin/com/cleankets/app/
├── MainActivity.kt
├── accessibility/
│   ├── CleanketsAccessibilityService.kt   // event entry point, auto-return to app
│   ├── AccessibilityNodeMapper.kt         // live tree -> immutable snapshot
│   ├── NodeGuard.kt                       // path resolution + diagnostics dump
│   ├── UiNode.kt                          // Android-free tree node
│   ├── ControlMatcher.kt                  // safe vs destructive matching + rematch
│   ├── ClickGuard.kt                      // live ACTION_CLICK / identity gate
│   ├── ScreenClassifier.kt                // decision-ready Settings snapshot
│   └── CleanupEngine.kt                   // event-driven, verified state machine
├── core/
│   ├── CleanOutcome.kt                    // honest result vocabulary
│   ├── CleanupController.kt               // UI ↔ service boundary
│   └── DebugLogger.kt                     // dependency-free trace ring
├── data/
│   ├── AppCacheInfo.kt                    // one app's cache size, unknown included
│   ├── CacheScanFilter.kt                 // known 0-byte caches omitted, unknown kept
│   ├── CacheScanner.kt                    // read-only StorageStatsManager lookup
│   ├── InstalledApp.kt
│   ├── InstalledAppRepository.kt          // launcher-intent app list
│   └── SettingsLabels.kt                  // English + Indonesian Settings labels
└── ui/
    ├── CleanketsApp.kt                    // screen router + BackHandler parity
│   ├── AppNavigation.kt                   // pure back-target mapping
    ├── CleanketsViewModel.kt
    ├── DisclosureScreen.kt
    ├── SetupScreen.kt                     // 3-step guided checklist
    ├── HomeScreen.kt                      // smooth list + fixed footer
    ├── ProgressScreen.kt
    ├── SummaryScreen.kt
    ├── LogScreen.kt                       // local-only diagnostics
    ├── SettingsScreen.kt                  // version, permissions, privacy, safety
    ├── AppTopBars.kt                      // three-line menu / back bars
    ├── Formatters.kt
    ├── OutcomeLabels.kt
    └── theme/Theme.kt                     // light violet #D6B4FC, black text

app/src/test/java/com/cleankets/app/accessibility/   // JVM safety + state-machine tests
```

## Play Store note

Google Play explicitly lists cleaners as ineligible for `isAccessibilityTool`. A non-tool app using the Accessibility API needs:

- prominent in-app disclosure plus affirmative consent, before opening Accessibility settings;
- a Play Console permission declaration;
- automation that is narrow, deterministic, and user-triggered.

Cleankets is built with those constraints from day one. Approval is still not guaranteed. Distribution is currently undecided.

## Known limitations

- Pixel / AOSP layouts are the primary target. Vendor Settings handlers are recognized and labels/content descriptions are normalized, but OEM skins still vary and may need per-vendor additions.
- Cache sizes require Usage access. Without it every size is shown as Unknown and those apps are excluded from totals, but they remain selectable so a read failure is never hidden as an empty cache. Confirmed 0-byte caches are omitted from the scan list.
- AOSP changed the cache control layout in Android 16; generic `action` ids are matched by label, but future changes can still break detection.
- The selected app list comes from launcher-intent visibility, so apps without a launcher activity are not offered.
- Verification is observational, not byte-exact: Android does not expose reclaimed bytes to third-party apps.

## Command reference

See [docs/COMMANDS.md](docs/COMMANDS.md) for every command used to create and build this project.

## License

[MIT](LICENSE) © 2026 Elregann
