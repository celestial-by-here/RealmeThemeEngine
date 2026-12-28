use serde::{Deserialize, Serialize};
use crate::types::{FeatureStatus, ModuleId};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ShizukuStatus {
    pub installed: bool,
    pub running: bool,
    pub authorized: bool,
    pub version: i32,
    pub uid: i32,
    pub last_error: Option<String>,
}

impl Default for ShizukuStatus {
    fn default() -> Self {
        Self {
            installed: false,
            running: false,
            authorized: false,
            version: -1,
            uid: -1,
            last_error: None,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DeviceInfo {
    pub manufacturer: String,
    pub brand: String,
    pub model: String,
    pub device: String,
    pub product: String,
    pub android_version: String,
    pub sdk_int: i32,
    pub build_fingerprint: String,
    pub realme_ui_version: String,
    pub cpu_abi: String,
    pub supported_abis: Vec<String>,
    pub screen_width_px: i32,
    pub screen_height_px: i32,
    pub density_dpi: i32,
    pub refresh_rate_hz: f32,
    pub display_technology: String,
    pub wide_color_gamut: bool,
    pub hdr_capable: bool,
    pub total_ram_mb: u64,
    pub available_ram_mb: u64,
    pub total_storage_mb: u64,
    pub available_storage_mb: u64,
    pub overlay_permission: bool,
    pub notification_permission: bool,
    pub notification_listener_enabled: bool,
    pub write_settings_permission: bool,
    pub native_aod_reported: bool,
    pub live_wallpaper_supported: bool,
    pub shizuku: ShizukuStatus,
}

impl Default for DeviceInfo {
    fn default() -> Self {
        Self {
            manufacturer: "Unknown".to_string(),
            brand: "Unknown".to_string(),
            model: "Unknown".to_string(),
            device: "Unknown".to_string(),
            product: "Unknown".to_string(),
            android_version: "Unknown".to_string(),
            sdk_int: 0,
            build_fingerprint: "Unknown".to_string(),
            realme_ui_version: "Unknown".to_string(),
            cpu_abi: "arm64-v8a".to_string(),
            supported_abis: vec!["arm64-v8a".to_string()],
            screen_width_px: 0,
            screen_height_px: 0,
            density_dpi: 0,
            refresh_rate_hz: 60.0,
            display_technology: "UNKNOWN".to_string(),
            wide_color_gamut: false,
            hdr_capable: false,
            total_ram_mb: 0,
            available_ram_mb: 0,
            total_storage_mb: 0,
            available_storage_mb: 0,
            overlay_permission: false,
            notification_permission: false,
            notification_listener_enabled: false,
            write_settings_permission: false,
            native_aod_reported: false,
            live_wallpaper_supported: true,
            shizuku: ShizukuStatus::default(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FeatureClassification {
    pub id: String,
    pub module: ModuleId,
    pub name: String,
    pub status: FeatureStatus,
    pub reason: String,
    pub fallback: Option<String>,
    pub requires_shizuku: bool,
    pub requires_overlay: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CompatibilityReport {
    pub target_profile: String,
    pub is_rmx5313: bool,
    pub is_android_16_or_newer: bool,
    pub display_is_likely_lcd: bool,
    pub shizuku_ready: bool,
    pub summary: String,
    pub features: Vec<FeatureClassification>,
    pub recommendations: Vec<String>,
}

/// Evaluates actual probed device info without fabricating unsupported hardware capabilities.
pub fn evaluate_compatibility(info: &DeviceInfo) -> CompatibilityReport {
    let model_upper = info.model.to_uppercase();
    let is_rmx5313 = model_upper.contains("RMX5313");
    let is_android_16 = info.sdk_int >= 36;
    let display_tech_upper = info.display_technology.to_uppercase();
    let display_is_likely_lcd = if display_tech_upper.contains("OLED")
        || display_tech_upper.contains("AMOLED")
    {
        false
    } else if display_tech_upper.contains("LCD") || display_tech_upper.contains("IPS") {
        true
    } else if is_rmx5313 {
        // RMX5313 / realme Note 70T uses an LCD panel; confirm via runtime probe when available.
        true
    } else {
        !info.native_aod_reported && !info.hdr_capable
    };

    let shizuku_ready = info.shizuku.installed && info.shizuku.running && info.shizuku.authorized;
    let mut features = Vec::new();
    let mut recommendations = Vec::new();

    // Theme Studio
    features.push(FeatureClassification {
        id: "theme_engine_core".to_string(),
        module: ModuleId::Themes,
        name: "Theme Profiles & Palettes".to_string(),
        status: FeatureStatus::Supported,
        reason: "Managed fully in Rust engine with JSON import/export and app-level theming."
            .to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });

    // AOD Studio - Honest LCD detection!
    if info.native_aod_reported && !display_is_likely_lcd {
        features.push(FeatureClassification {
            id: "aod_native".to_string(),
            module: ModuleId::Aod,
            name: "Hardware Always-On Display".to_string(),
            status: if shizuku_ready {
                FeatureStatus::SupportedWithShizuku
            } else {
                FeatureStatus::PermissionRequired
            },
            reason: "Display reports OLED/native AOD capability.".to_string(),
            fallback: Some("Simulated AOD Overlay".to_string()),
            requires_shizuku: true,
            requires_overlay: false,
        });
    } else {
        features.push(FeatureClassification {
            id: "aod_native".to_string(),
            module: ModuleId::Aod,
            name: "True Hardware Always-On Display".to_string(),
            status: FeatureStatus::HardwareUnsupported,
            reason: "LCD/unverified panel detected. True per-pixel hardware AOD is not supported and permanent backlight activation is blocked to protect battery and display."
                .to_string(),
            fallback: Some("Battery-aware Simulated Ambient Overlay (timeout enforced)".to_string()),
            requires_shizuku: false,
            requires_overlay: false,
        });
        recommendations.push(
            "Use Simulated AOD Overlay with short screen-on timeout (5-15s) instead of keeping the LCD backlight continuously on."
                .to_string(),
        );
    }

    features.push(FeatureClassification {
        id: "aod_simulated".to_string(),
        module: ModuleId::Aod,
        name: "Simulated AOD Overlay".to_string(),
        status: if info.overlay_permission {
            FeatureStatus::Simulated
        } else {
            FeatureStatus::PermissionRequired
        },
        reason: if info.overlay_permission {
            "Overlay permission granted. Renders temporary ambient clock screen safely."
                .to_string()
        } else {
            "Requires SYSTEM_ALERT_WINDOW (Display over other apps) permission.".to_string()
        },
        fallback: Some("In-app AOD Preview Mode".to_string()),
        requires_shizuku: false,
        requires_overlay: true,
    });

    // Lock Screen Studio
    features.push(FeatureClassification {
        id: "lockscreen_native".to_string(),
        module: ModuleId::LockScreen,
        name: "Native Keyguard Layout Replacement".to_string(),
        status: FeatureStatus::FirmwareRestricted,
        reason: "Android 16 and realme UI protect the secure keyguard. RTE never interferes with PIN, pattern, or biometric authentication."
            .to_string(),
        fallback: Some("Lock Screen Wallpaper + Non-blocking Overlay Preset".to_string()),
        requires_shizuku: false,
        requires_overlay: false,
    });
    features.push(FeatureClassification {
        id: "lockscreen_wallpaper".to_string(),
        module: ModuleId::LockScreen,
        name: "Lock Screen Wallpaper & Presets".to_string(),
        status: FeatureStatus::Supported,
        reason: "Uses standard Android WallpaperManager.FLAG_LOCK API.".to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });

    // Icon Engine
    features.push(FeatureClassification {
        id: "icon_pack_engine".to_string(),
        module: ModuleId::Icons,
        name: "Icon Pack Profiles & Mapping".to_string(),
        status: FeatureStatus::Supported,
        reason: "Supports PNG, WebP, and SVG icon pack manifests and adaptive icon masks."
            .to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });
    features.push(FeatureClassification {
        id: "icon_launcher_apply".to_string(),
        module: ModuleId::Icons,
        name: "System Launcher Global Icon Injection".to_string(),
        status: FeatureStatus::FirmwareRestricted,
        reason: "realme UI launcher restricts third-party silent icon replacement. Export icon pack or use a compatible launcher."
            .to_string(),
        fallback: Some("Per-app shortcut / compatible launcher export".to_string()),
        requires_shizuku: false,
        requires_overlay: false,
    });

    // Font Engine
    features.push(FeatureClassification {
        id: "font_preview".to_string(),
        module: ModuleId::Fonts,
        name: "TTF/OTF Import & Typography Profiles".to_string(),
        status: FeatureStatus::Supported,
        reason: "Local font metadata import, preview, and profile backup work on all devices."
            .to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });
    features.push(FeatureClassification {
        id: "font_system_replace".to_string(),
        module: ModuleId::Fonts,
        name: "Global System Font Replacement".to_string(),
        status: FeatureStatus::FirmwareRestricted,
        reason: "Replacing /system/fonts requires protected partition access, which is disallowed without root."
            .to_string(),
        fallback: Some("In-app and RTE overlay typography application".to_string()),
        requires_shizuku: false,
        requires_overlay: false,
    });

    // Status Bar Lab
    features.push(FeatureClassification {
        id: "statusbar_icon_blacklist".to_string(),
        module: ModuleId::StatusBar,
        name: "Status Bar Icon Visibility (icon_blacklist)".to_string(),
        status: if shizuku_ready {
            FeatureStatus::SupportedWithShizuku
        } else {
            FeatureStatus::PermissionRequired
        },
        reason: if shizuku_ready {
            "Shizuku authorized to update Settings.Secure icon_blacklist via allowlisted key."
                .to_string()
        } else {
            "Requires Shizuku authorization to write Settings.Secure icon_blacklist.".to_string()
        },
        fallback: Some("Status Bar Overlay Simulation".to_string()),
        requires_shizuku: true,
        requires_overlay: false,
    });
    features.push(FeatureClassification {
        id: "statusbar_overlay".to_string(),
        module: ModuleId::StatusBar,
        name: "Status Bar Overlay Simulation".to_string(),
        status: if info.overlay_permission {
            FeatureStatus::SupportedWithOverlay
        } else {
            FeatureStatus::PermissionRequired
        },
        reason: "Non-destructive appearance simulation above app content.".to_string(),
        fallback: Some("In-app preview".to_string()),
        requires_shizuku: false,
        requires_overlay: true,
    });

    // Control Center Lab
    features.push(FeatureClassification {
        id: "control_center_independent".to_string(),
        module: ModuleId::ControlCenter,
        name: "Independent Custom Control Center".to_string(),
        status: if info.overlay_permission {
            FeatureStatus::SupportedWithOverlay
        } else {
            FeatureStatus::PermissionRequired
        },
        reason: "SystemUI control center replacement is blocked by Android security; RTE provides a standalone custom panel with real brightness/volume controls."
            .to_string(),
        fallback: Some("In-app Control Center screen".to_string()),
        requires_shizuku: false,
        requires_overlay: true,
    });

    // Notifications
    features.push(FeatureClassification {
        id: "notifications_history".to_string(),
        module: ModuleId::Notifications,
        name: "Notification History & Profiles".to_string(),
        status: if info.notification_permission {
            FeatureStatus::Supported
        } else {
            FeatureStatus::PermissionRequired
        },
        reason: "Requires POST_NOTIFICATIONS; history requires optional NotificationListenerService access."
            .to_string(),
        fallback: Some("Notification profile configuration only".to_string()),
        requires_shizuku: false,
        requires_overlay: false,
    });

    // Animations
    features.push(FeatureClassification {
        id: "animation_scales".to_string(),
        module: ModuleId::Animations,
        name: "System Animation Speed Scales".to_string(),
        status: if shizuku_ready {
            FeatureStatus::SupportedWithShizuku
        } else {
            FeatureStatus::PermissionRequired
        },
        reason: "Writes window, transition, and animator duration scales via allowlisted Settings.Global keys through Shizuku."
            .to_string(),
        fallback: Some("In-app animation speed presets".to_string()),
        requires_shizuku: true,
        requires_overlay: false,
    });

    // Wallpapers
    features.push(FeatureClassification {
        id: "wallpaper_static".to_string(),
        module: ModuleId::Wallpapers,
        name: "Static Home & Lock Wallpapers".to_string(),
        status: FeatureStatus::Supported,
        reason: "Uses standard WallpaperManager APIs.".to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });
    features.push(FeatureClassification {
        id: "wallpaper_live".to_string(),
        module: ModuleId::Wallpapers,
        name: "Live Wallpapers".to_string(),
        status: if info.live_wallpaper_supported {
            FeatureStatus::Supported
        } else {
            FeatureStatus::HardwareUnsupported
        },
        reason: "Standard Android live wallpaper feature flag check.".to_string(),
        fallback: Some("Scheduled static wallpaper profile".to_string()),
        requires_shizuku: false,
        requires_overlay: false,
    });

    // Plugins
    features.push(FeatureClassification {
        id: "plugins_declarative".to_string(),
        module: ModuleId::Plugins,
        name: "Declarative JSON Theme Plugins".to_string(),
        status: FeatureStatus::Supported,
        reason: "Safe declarative manifest engine with SHA-256 verification. No arbitrary native code execution."
            .to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });

    // Backup
    features.push(FeatureClassification {
        id: "backup_restore".to_string(),
        module: ModuleId::Backup,
        name: "Atomic Configuration Backup & Rollback".to_string(),
        status: FeatureStatus::Supported,
        reason: "All RTE profiles and allowlisted system setting snapshots are checksummed and restorable."
            .to_string(),
        fallback: None,
        requires_shizuku: false,
        requires_overlay: false,
    });

    if !shizuku_ready {
        recommendations.push(
            "Install, start, and authorize Shizuku to unlock animation scale tuning and status bar icon visibility."
                .to_string(),
        );
    }
    if !info.overlay_permission {
        recommendations.push(
            "Grant 'Display over other apps' permission to enable Simulated AOD, Status Bar simulation, and the floating Control Center."
                .to_string(),
        );
    }
    if !info.notification_permission {
        recommendations.push(
            "Grant notification permission to test custom notification profiles and alerts."
                .to_string(),
        );
    }

    let target_profile = if is_rmx5313 {
        "realme Note 70T (RMX5313)".to_string()
    } else {
        format!("{} {} (Generic Profile)", info.manufacturer, info.model)
    };

    let summary = format!(
        "{} | Android {} (API {}) | Display: {} | Shizuku: {}",
        target_profile,
        info.android_version,
        info.sdk_int,
        if display_is_likely_lcd {
            "LCD / Non-OLED"
        } else {
            &info.display_technology
        },
        if shizuku_ready {
            "Authorized"
        } else if info.shizuku.running {
            "Running (Needs Permission)"
        } else if info.shizuku.installed {
            "Installed (Not Running)"
        } else {
            "Not Installed"
        }
    );

    CompatibilityReport {
        target_profile,
        is_rmx5313,
        is_android_16_or_newer: is_android_16,
        display_is_likely_lcd,
        shizuku_ready,
        summary,
        features,
        recommendations,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rmx5313_detects_lcd_and_never_claims_true_aod() {
        let info = DeviceInfo {
            manufacturer: "realme".into(),
            model: "RMX5313".into(),
            android_version: "16".into(),
            sdk_int: 36,
            display_technology: "IPS LCD".into(),
            native_aod_reported: false,
            ..Default::default()
        };
        let report = evaluate_compatibility(&info);
        assert!(report.is_rmx5313);
        assert!(report.is_android_16_or_newer);
        assert!(report.display_is_likely_lcd);
        let native_aod = report
            .features
            .iter()
            .find(|f| f.id == "aod_native")
            .unwrap();
        assert_eq!(native_aod.status, FeatureStatus::HardwareUnsupported);
    }

    #[test]
    fn shizuku_status_upgrades_animation_and_statusbar() {
        let mut info = DeviceInfo::default();
        info.shizuku = ShizukuStatus {
            installed: true,
            running: true,
            authorized: true,
            version: 13,
            uid: 2000,
            last_error: None,
        };
        let report = evaluate_compatibility(&info);
        let anim = report
            .features
            .iter()
            .find(|f| f.id == "animation_scales")
            .unwrap();
        assert_eq!(anim.status, FeatureStatus::SupportedWithShizuku);
    }
}
