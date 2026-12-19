# Joybeat (Native Android Companion)

Production-ready Jetpack Compose (Material 3) companion app for:
- **Zebronics Zeb-Thunder** (Bluetooth over-ear headphone)
- **OnePlus Nord Buds 3r** (Bluetooth true wireless earbuds)
- **Makpower** (3.5mm wired earphones with custom vector artwork)

## Build locally or in GitHub Actions

Requirements: JDK 17, Android SDK 35, Gradle 8.9+.

```bash
# If gradle-wrapper.jar has not been generated yet:
gradle wrapper --gradle-version 8.9

# Build debug APK:
./gradlew assembleDebug
```

The included `.github/workflows/android-build.yml` automatically provisions JDK 17 and Gradle 8.9 and uploads `app/build/outputs/apk/debug/*.apk`.
