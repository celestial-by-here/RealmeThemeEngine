# Feature Support Matrix — Realme Theme Engine v1.0.0

| Module | Feature | Classification | Notes / Fallback |
|---|---|---|---|
| **Theme Studio** | CRUD, duplicate, delete, profiles, palettes | `SUPPORTED` | Managed in Rust `rte-core` with atomic JSON storage |
| **Theme Studio** | Import/export packages with SHA-256 verification | `SUPPORTED` | Rejects malformed or tampered packages (>2 MB blocked) |
| **AOD Studio** | True hardware Always-On Display | `HARDWARE_UNSUPPORTED` | Blocked on LCD panels (RMX5313); never keeps backlight on |
| **AOD Studio** | Simulated AOD Overlay (digital/stacked/minimal) | `SIMULATED` / `PERMISSION_REQUIRED` | Enforces 5–60s auto-timeout; requires overlay permission |
| **Lock Screen Studio** | Native keyguard replacement | `FIRMWARE_RESTRICTED` | Secure auth (PIN/biometric) is never modified |
| **Lock Screen Studio** | Lock screen wallpaper & privacy presets | `SUPPORTED` / `SUPPORTED_WITH_SHIZUKU` | Uses `WallpaperManager.FLAG_LOCK` + optional Shizuku privacy key |
| **Icon Engine** | Icon pack profiles & PNG/WebP/SVG mapping | `SUPPORTED` | Local profile management in Rust |
| **Icon Engine** | Silent global realme UI launcher injection | `FIRMWARE_RESTRICTED` | Use compatible launcher or export |
| **Font Engine** | Font profiles, preview & `font_scale` | `SUPPORTED` / `SUPPORTED_WITH_SHIZUKU` | Shizuku applies allowlisted `system.font_scale` |
| **Font Engine** | `/system/fonts` replacement | `FIRMWARE_RESTRICTED` | Disallowed without root |
| **Status Bar Lab** | `clock_seconds` & `icon_blacklist` | `SUPPORTED_WITH_SHIZUKU` | Strict Rust allowlist prevents arbitrary keys |
| **Status Bar Lab** | Overlay simulation | `SUPPORTED_WITH_OVERLAY` | Requires `SYSTEM_ALERT_WINDOW` |
| **Control Center Lab** | Independent floating Control Center | `SUPPORTED_WITH_OVERLAY` | Real media volume slider + Wi-Fi/Display/Sound shortcuts |
| **Notification Studio** | Heads-up toggle & lock screen privacy | `SUPPORTED_WITH_SHIZUKU` | Allowlisted `heads_up_notifications_enabled` & privacy key |
| **Animation Studio** | Window/Transition/Animator scale tuning | `SUPPORTED_WITH_SHIZUKU` | Allowlisted `Settings.Global` keys validated `0.0–5.0` |
| **Wallpaper Engine** | Static Home/Lock/Both wallpapers | `SUPPORTED` | Official `WallpaperManager` API |
| **Wallpaper Engine** | Live wallpaper detection | `SUPPORTED` | Checked via `PackageManager.FEATURE_LIVE_WALLPAPER` |
| **Plugin Manager** | Declarative JSON plugins + SHA-256 integrity | `SUPPORTED` | Permission allowlist; zero arbitrary native code exec |
| **Backup & Restore** | Auto pre-change & manual snapshots + rollback | `SUPPORTED` | SHA-256 checksummed snapshots stored atomically |

## Physical Device Verification Status
- **Rust core & JNI cross-compilation**: Verified in build environment.
- **Physical RMX5313 runtime execution**: **Unverified** (no device attached during build).
