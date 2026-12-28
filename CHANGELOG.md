# Changelog — Realme Theme Engine

## v1.0.1 — 2026-12-28
### Fixed
- **Startup crash on Android 11–16**: `DeviceProbe.probe()` previously called `context.display` and `wm.currentWindowMetrics` using the `Application` context inside `RteApplication.onCreate()`, which throws `UnsupportedOperationException: Tried to obtain display from a Context not associated with one`. Switched to `DisplayManager.getDisplay(Display.DEFAULT_DISPLAY)` and `maximumWindowMetrics` with safe fallbacks.
- Hardened `RteApplication.onCreate()` and `ShizukuManager.registerListeners()` with defensive exception handling.

## v1.0.0 — 2026-12-28
### Added
- **Rust Core Workspace (`rust/`)**:
  - `rte-core`: Full customization engine containing `compat`, `theme`, `modules`, `shizuku_policy`, `plugins`, `backup`, `storage`, and `types`.
  - `rte-jni`: Safe JNI bridge compiled to ARM64 `librte_engine.so` (`aarch64-linux-android`, LTO, size-optimized, stripped).
  - Unit tests covering RMX5313 LCD/AOD detection, Shizuku status upgrades, allowlist/shell-injection blocking, theme CRUD/export/import, and backup/restore lifecycle.
- **Android Kotlin Bridge (`app/`)**:
  - `RustEngine.kt`: Thin typed JNI wrapper returning structured JSON responses.
  - `DeviceProbe.kt`: Real Android API hardware, display, memory, storage, permission, and Shizuku probing.
  - `ShizukuManager.kt`: Official Shizuku SDK 13.1.5 integration with binder/permission listeners, Rust allowlist enforcement, and settings snapshot helper.
  - `AodOverlayService.kt`: LCD-safe simulated AOD overlay with enforced 5–60s auto-timeout.
  - `ControlCenterOverlayService.kt`: Independent floating control center with real media volume control and system shortcuts.
- **Jetpack Compose Dark-First UI**:
  - All 14 screens: Home, Themes, AOD, Lock Screen, Icons, Fonts, Status Bar, Control Center, Notifications, Animations, Wallpapers, Plugins, Device, and Settings.
  - Live dashboard synced from Rust state and device compatibility probe.
- **Documentation**:
  - `BUILD_INSTRUCTIONS.md`, `DEVICE_COMPATIBILITY.md`, `FEATURE_SUPPORT.md`, `CHANGELOG.md`.
