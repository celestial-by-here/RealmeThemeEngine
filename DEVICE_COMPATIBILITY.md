# Device Compatibility — realme Note 70T (RMX5313)

> **Verification Notice:** This build was compiled, unit-tested, and package-verified in a Linux ARM64 cross-compilation environment without a physical `RMX5313` handset attached. Hardware- and firmware-specific behaviors must be verified directly on the physical device after installation.

## Target Profile
| Property | Target Spec / Probe |
|---|---|
| Manufacturer | `realme` |
| Model | `RMX5313` (realme Note 70T) |
| Android Target | Android 16 (`compileSdk = 36`, `targetSdk = 35`) |
| CPU Architecture | `arm64-v8a` |
| Display Panel | IPS LCD (non-OLED) — inferred via RMX5313 profile & runtime probe |
| Privilege Model | Standard Android APIs + Shizuku (`moe.shizuku.privileged.api`) |
| Root Required | **No** |

## Honest Hardware & Firmware Limitations
1. **Always-On Display (AOD):** Because `RMX5313` uses an LCD panel, true per-pixel hardware AOD is **not supported**. RTE classifies it as `HARDWARE_UNSUPPORTED` and never forces the LCD backlight permanently on. Instead, RTE offers a battery-aware **Simulated AOD Overlay** with an enforced `5–60s` auto-timeout.
2. **Lock Screen Authentication:** Android 16 and realme UI protect the secure keyguard. RTE never replaces, obscures, or interferes with PIN, pattern, password, or biometric unlock.
3. **System Font Partition Replacement:** Writing to `/system/fonts` is blocked without root. RTE provides local typography profiles, previews, and Shizuku-assisted `font_scale` adjustment.
4. **SystemUI Control Center Replacement:** Protected by Android security policy. RTE provides an **Independent Floating Control Center** overlay with real media volume control and direct system settings shortcuts.
5. **Global Launcher Icon Injection:** Restricted by realme UI launcher. RTE manages icon pack profiles/mappings (PNG, WebP, SVG) for export and compatible launchers.

## Compatibility Classification Legend
- `SUPPORTED` — Works using standard Android APIs and Rust engine.
- `SUPPORTED_WITH_SHIZUKU` — Works when Shizuku is installed, running, and authorized.
- `SUPPORTED_WITH_OVERLAY` — Works when `SYSTEM_ALERT_WINDOW` permission is granted.
- `SIMULATED` — Non-destructive simulation replacing unsupported hardware/firmware features.
- `FIRMWARE_RESTRICTED` — Blocked by Android/realme UI security without root.
- `HARDWARE_UNSUPPORTED` — Physically unsupported by device hardware (e.g., true AOD on LCD).
- `PERMISSION_REQUIRED` — Requires explicit user permission grant.
- `UNKNOWN` — Cannot be confirmed until probed on target hardware.
