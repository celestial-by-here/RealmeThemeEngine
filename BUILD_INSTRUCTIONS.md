# Build Instructions — Realme Theme Engine (RTE)

## Target Environment
- **Device**: realme Note 70T (`RMX5313`)
- **OS**: Android 16 (API 36) / realme UI
- **ABI**: `arm64-v8a` (`aarch64-linux-android`)
- **Core Language**: Rust (stable 1.100.0)
- **Android Layer**: Kotlin + Jetpack Compose + Official Shizuku SDK 13.1.5
- **Root Required**: No

## Prerequisites
1. **Rust Toolchain** with ARM64 Android target:
   ```bash
   rustup target add aarch64-linux-android
   cargo install cargo-ndk --locked
   ```
2. **Android SDK & NDK**:
   - `platforms;android-36`
   - `build-tools;35.0.0` (or compatible)
   - `ndk;27.2.12479018` (`ANDROID_NDK_HOME` pointing to this directory)
3. **Java 17/21** and **Gradle 8.8+**

## 1. Run Rust Core Unit Tests
```bash
cd rust
cargo test
```

## 2. Build ARM64 Native Library (`librte_engine.so`)
```bash
cd rust
export ANDROID_NDK_HOME=/opt/android-sdk/ndk/27.2.12479018
cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release -p rte-jni
```
Output: `app/src/main/jniLibs/arm64-v8a/librte_engine.so`

## 3. Build Release APK
```bash
cd ..
gradle assembleRelease --no-daemon
```
Output: `app/build/outputs/apk/release/app-release.apk` (also copied to `RealmeThemeEngine.apk` at project root).

## 4. Install on Device via ADB
```bash
adb install -r RealmeThemeEngine.apk
```

## 5. Shizuku Setup on Device
1. Install Shizuku (`moe.shizuku.privileged.api`) from Play Store or GitHub releases.
2. Start Shizuku via Wireless Debugging (no root required).
3. Open **Realme Theme Engine → Device → Authorize Shizuku**.

## Signing Note
The included release APK is signed with the standard Android debug keystore so it can be sideloaded immediately for testing. Replace `signingConfigs.getByName("debug")` in `app/build.gradle.kts` with your own release keystore before public distribution.
