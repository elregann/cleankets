# Build and test commands

This file records the commands needed to reproduce a build without an AI
assistant. Everything runs from the project root in PowerShell unless noted.

## 1. Requirements

- **JDK 17 or newer.** Android Studio bundles one at `jbr`; any installed JDK 17+
  works.
- **Android SDK** with platform 37 and build-tools 36.0.0. Android Studio's SDK
  Manager installs these.
- The Gradle wrapper is committed, so you do not need a separate Gradle install.

Check what the terminal sees:

```powershell
java -version
Get-ChildItem Env:ANDROID_HOME,Env:ANDROID_SDK_ROOT,Env:JAVA_HOME -ErrorAction SilentlyContinue
```

## 2. Point Gradle at the SDK

Gradle reads the SDK path from `local.properties`, which is gitignored:

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```

Android Studio creates this file automatically. Alternatively set environment
variables for the current terminal session:

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

`local.properties` must be UTF-8 **without** a BOM. A leading BOM makes Gradle
read the key as `\uFEFFsdk.dir` and fail with "SDK location not found" even
though `sdk.dir` looks correct. Strip it without touching any signing values:

```powershell
$path = 'local.properties'
$bytes = [IO.File]::ReadAllBytes((Resolve-Path $path))
if ($bytes.Length -ge 3 -and $bytes[0] -eq 0xEF -and $bytes[1] -eq 0xBB -and $bytes[2] -eq 0xBF) {
  [IO.File]::WriteAllBytes((Resolve-Path $path), $bytes[3..($bytes.Length-1)])
}
```

## 3. Build, test, and install

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
.\gradlew.bat assembleRelease
.\gradlew.bat bundleRelease
```

`testDebugUnitTest` runs the JVM tests in `app/src/test`. They lock in the
no-destructive-tap and verified-success contracts, including that a disabled
Clear cache control never resolves to a clickable ancestor, that a Storage row
below the fold is reached by bounded scrolling, that a dialog is never scrolled,
and that an entry is pressed only once per app. They also cover the live click
gate (`ACTION_CLICK` + identity), known-zero cache filtering with unknown sizes
kept, system-Back return targets, stale content events from the previous app,
duplicate-tree scroll de-duplication, overlay status text, per-app
progress/phase updates, and vendor Settings rows without view ids.

Full check (currently 64 tests, 0 failures):

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease bundleRelease --console=plain
```

Outputs:

```text
app\build\outputs\apk\debug\app-debug.apk       (debug, signed with the auto debug key)
app\build\outputs\apk\release\app-release.apk   (release, signed when release.jks is present)
app\build\outputs\bundle\release\app-release.aab (Play upload)
```

A release build made without `release.jks` and its password is unsigned and
cannot be installed. Debug builds, unit tests, and CI do not need them.

Useful variants:

```powershell
.\gradlew.bat clean assembleDebug
.\gradlew.bat :app:dependencies --configuration releaseRuntimeClasspath
.\gradlew.bat --version
```

## 4. Release signing (optional)

To create a local development keystore:

```powershell
keytool -genkeypair -v `
  -keystore release.jks -alias cleankets -keyalg RSA -keysize 2048 -validity 10000 `
  -dname "CN=Cleankets Dev, OU=Development, O=Cleankets, L=Unknown, ST=Unknown, C=ID"
```

Add the password to `local.properties`:

```properties
release.keystore.file=release.jks
release.keystore.password=<store password>
release.key.alias=cleankets
release.key.password=<key password>
```

`local.properties` and `*.jks` are gitignored. `app/build.gradle.kts` reads them
at configuration time and only creates the release signing config when both the
file and password are present.

Verify the signed APK:

```powershell
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --verbose `
  "app\build\outputs\apk\release\app-release.apk"
```

This keystore is for local learning only. Replace it and back up the new key
before publishing: an Android signing key cannot be changed after release.

## 5. Inspect the device

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell dumpsys accessibility
& "$env:ANDROID_HOME\platform-tools\adb.exe" logcat -s Cleankets:D
```

`dumpsys accessibility` is the quickest way to confirm the service is actually
bound.

## 6. Open in VS Code

```powershell
code .
code --install-extension JetBrains.kotlin-server
code --install-extension AndroidGradleTools.android-ide-extension
code --uninstall-extension JetBrains.kotlin
```

The last command is only needed if the deprecated Kotlin extension is installed.
