# Contributing to Grafeno

Thank you for your interest in contributing to **Grafeno**!

## Development Setup

1. Install **JDK 21** (Temurin / OpenJDK 21), **Android Studio** with **AGP 9.1.1+**, and **Android SDK Platform 36**.
2. Clone the repository and open the root folder in Android Studio (or build from CLI).
3. Secrets and optional local API keys are read from `.env` (gitignored) via the Secrets Gradle Plugin, falling back to `.env.example`. Do **not** commit personal API keys or keystore credentials.

## Building and Signing a Production APK

Install Android SDK Platform 36.1, Build-Tools 36.0.0, and Platform-Tools. Set `JAVA_HOME` to JDK 21 and `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) to your SDK directory, then audit the installation and run the test/debug build:

```bash
java -version
test -d "$ANDROID_HOME/platforms/android-36.1"
test -x "$ANDROID_HOME/build-tools/36.0.0/apksigner"
./gradlew --version
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Create the upload key outside the repository and back it up securely. The release configuration expects alias `upload`; never commit the keystore or its passwords:

```bash
keytool -genkeypair -v \
  -keystore "$HOME/.android/grafeno-upload-key.jks" \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Supply `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` as environment variables in the build shell, then build and verify the signed APK:

```bash
export KEYSTORE_PATH="$HOME/.android/grafeno-upload-key.jks"
./gradlew :app:assembleRelease
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose \
  app/build/outputs/apk/release/app-release.apk
```

## Quality & Architecture Guidelines

- **Kotlin & Jetpack Compose (Material 3)**: Keep UI declarative, adaptive (WindowSizeClass / `BoxWithConstraints`), and accessible (`contentDescription`, minimum `48dp` touch targets).
- **Performance**: Prefer hardware-accelerated transforms and avoid heavy per-frame allocations or unnecessary `CompositingStrategy.Offscreen` layers on dense scrolling lists.
- **Security & Privacy**:
  - Never log sensitive credentials, API keys, or private vault titles/URIs.
  - Validate untrusted external URLs through `UriSecurityValidator` (HTTPS-only, SSRF DNS checks) and file operations through confined helpers.
  - Preserve Google Play Creator / Android storage best practices (SAF + Photo Picker).
- **Internationalization**: Place all user-facing strings in `res/values/strings.xml` (Spanish default) and `res/values-en/strings.xml` (English).

## Verification Before Opening a Pull Request

Run unit and Robolectric tests plus a debug build locally:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Include unit/Robolectric coverage for any new parser, database migration, security validator, or state-management rule.
