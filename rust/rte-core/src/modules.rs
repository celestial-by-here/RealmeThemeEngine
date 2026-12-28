use serde::{Deserialize, Serialize};
use crate::types::{ColorPalette, RteError, RteResult};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AodConfig {
    pub enabled: bool,
    pub simulation_mode: bool,
    pub clock_style: String, // "digital", "analog", "minimal", "stacked"
    pub show_date: bool,
    pub show_battery: bool,
    pub show_notifications: bool,
    pub clock_color: String,
    pub font_family: String,
    pub vertical_position: f32, // 0.15 .. 0.85
    pub timeout_seconds: u32,   // Safety cap for LCD displays (5..60)
    pub brightness_percent: u8, // 5..40
}

impl Default for AodConfig {
    fn default() -> Self {
        Self {
            enabled: false,
            simulation_mode: true,
            clock_style: "digital".to_string(),
            show_date: true,
            show_battery: true,
            show_notifications: true,
            clock_color: "#4ADE80".to_string(),
            font_family: "sans-serif-light".to_string(),
            vertical_position: 0.32,
            timeout_seconds: 12,
            brightness_percent: 15,
        }
    }
}

impl AodConfig {
    pub fn validate(&self) -> RteResult<()> {
        if !(5..=60).contains(&self.timeout_seconds) {
            return Err(RteError::InvalidInput(
                "AOD timeout must be between 5 and 60 seconds to prevent LCD backlight drain"
                    .into(),
            ));
        }
        if !(5..=50).contains(&self.brightness_percent) {
            return Err(RteError::InvalidInput(
                "AOD brightness must be between 5% and 50%".into(),
            ));
        }
        if !(0.1..=0.85).contains(&self.vertical_position) {
            return Err(RteError::InvalidInput(
                "AOD clock vertical position must be between 0.1 and 0.85".into(),
            ));
        }
        Ok(())
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct LockScreenConfig {
    pub preset_name: String,
    pub clock_style: String, // "bold", "classic", "side", "minimal"
    pub date_format: String,
    pub show_weather_widget: bool,
    pub show_battery_widget: bool,
    pub notification_style: String, // "cards", "compact", "icons_only"
    pub hide_sensitive_content: bool,
    pub wallpaper_path: Option<String>,
    pub overlay_enabled: bool,
}

impl Default for LockScreenConfig {
    fn default() -> Self {
        Self {
            preset_name: "Obsidian Clean".to_string(),
            clock_style: "bold".to_string(),
            date_format: "EEE, MMM d".to_string(),
            show_weather_widget: false,
            show_battery_widget: true,
            notification_style: "compact".to_string(),
            hide_sensitive_content: true,
            wallpaper_path: None,
            overlay_enabled: false,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct IconConfig {
    pub pack_name: String,
    pub shape: String, // "squircle", "circle", "rounded_square", "teardrop"
    pub scale: f32,
    pub supported_formats: Vec<String>,
    pub adaptive_monochrome: bool,
    pub custom_mappings: Vec<IconMapping>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct IconMapping {
    pub package_name: String,
    pub icon_asset: String,
    pub format: String, // "png", "webp", "svg"
}

impl Default for IconConfig {
    fn default() -> Self {
        Self {
            pack_name: "RTE Adaptive Default".to_string(),
            shape: "squircle".to_string(),
            scale: 1.0,
            supported_formats: vec!["png".into(), "webp".into(), "svg".into()],
            adaptive_monochrome: false,
            custom_mappings: Vec::new(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FontConfig {
    pub active_font_name: String,
    pub font_file_path: Option<String>,
    pub font_format: String, // "ttf", "otf", "system"
    pub scale: f32,
    pub preview_text: String,
    pub installed_profiles: Vec<FontProfile>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FontProfile {
    pub name: String,
    pub format: String,
    pub file_path: String,
    pub scale: f32,
}

impl Default for FontConfig {
    fn default() -> Self {
        Self {
            active_font_name: "System Sans".to_string(),
            font_file_path: None,
            font_format: "system".to_string(),
            scale: 1.0,
            preview_text: "Realme Theme Engine — 09:41 AM".to_string(),
            installed_profiles: vec![
                FontProfile {
                    name: "System Sans".to_string(),
                    format: "system".to_string(),
                    file_path: "".to_string(),
                    scale: 1.0,
                },
                FontProfile {
                    name: "Compact Technical".to_string(),
                    format: "system".to_string(),
                    file_path: "".to_string(),
                    scale: 0.92,
                },
            ],
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct StatusBarConfig {
    pub clock_seconds: bool,
    pub clock_position: String, // "left", "center", "right"
    pub preset: String,         // "minimal", "default", "compact_dark"
    pub tint_color: String,
    pub hidden_icons: Vec<String>,
    pub overlay_simulation: bool,
}

impl Default for StatusBarConfig {
    fn default() -> Self {
        Self {
            clock_seconds: false,
            clock_position: "left".to_string(),
            preset: "minimal".to_string(),
            tint_color: "#0B0F14".to_string(),
            hidden_icons: Vec::new(),
            overlay_simulation: false,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ControlCenterTile {
    pub id: String,
    pub label: String,
    pub group: String,
    pub enabled: bool,
    pub action: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ControlCenterConfig {
    pub enabled: bool,
    pub background_blur_percent: u8,
    pub animation_preset: String,
    pub accent_color: String,
    pub tiles: Vec<ControlCenterTile>,
}

impl Default for ControlCenterConfig {
    fn default() -> Self {
        Self {
            enabled: true,
            background_blur_percent: 65,
            animation_preset: "smooth_slide".to_string(),
            accent_color: "#4ADE80".to_string(),
            tiles: vec![
                ControlCenterTile {
                    id: "wifi".into(),
                    label: "Wi-Fi".into(),
                    group: "Connectivity".into(),
                    enabled: true,
                    action: "panel_wifi".into(),
                },
                ControlCenterTile {
                    id: "bluetooth".into(),
                    label: "Bluetooth".into(),
                    group: "Connectivity".into(),
                    enabled: true,
                    action: "settings_bluetooth".into(),
                },
                ControlCenterTile {
                    id: "flashlight".into(),
                    label: "Flashlight".into(),
                    group: "Utilities".into(),
                    enabled: true,
                    action: "toggle_torch".into(),
                },
                ControlCenterTile {
                    id: "dark_mode".into(),
                    label: "Dark Mode".into(),
                    group: "Display".into(),
                    enabled: true,
                    action: "settings_display".into(),
                },
                ControlCenterTile {
                    id: "sound".into(),
                    label: "Sound".into(),
                    group: "Media".into(),
                    enabled: true,
                    action: "settings_sound".into(),
                },
                ControlCenterTile {
                    id: "rte_home".into(),
                    label: "RTE Studio".into(),
                    group: "Shortcuts".into(),
                    enabled: true,
                    action: "open_rte".into(),
                },
            ],
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct NotificationConfig {
    pub profile_name: String,
    pub appearance_style: String, // "modern_dark", "compact", "pill"
    pub heads_up_enabled: bool,
    pub grouping_enabled: bool,
    pub history_enabled: bool,
    pub privacy_mask_on_lock: bool,
    pub custom_sound_uri: Option<String>,
}

impl Default for NotificationConfig {
    fn default() -> Self {
        Self {
            profile_name: "Focused Dark".to_string(),
            appearance_style: "modern_dark".to_string(),
            heads_up_enabled: true,
            grouping_enabled: true,
            history_enabled: false,
            privacy_mask_on_lock: true,
            custom_sound_uri: None,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AnimationConfig {
    pub preset_name: String, // "snappy", "balanced", "cinematic", "minimal"
    pub window_scale: f32,
    pub transition_scale: f32,
    pub animator_scale: f32,
    pub motion_intensity: f32, // 0.0..1.0
    pub wallpaper_parallax: bool,
}

impl Default for AnimationConfig {
    fn default() -> Self {
        Self {
            preset_name: "balanced".to_string(),
            window_scale: 1.0,
            transition_scale: 1.0,
            animator_scale: 1.0,
            motion_intensity: 0.7,
            wallpaper_parallax: true,
        }
    }
}

impl AnimationConfig {
    pub fn validate(&self) -> RteResult<()> {
        for (name, val) in [
            ("window_scale", self.window_scale),
            ("transition_scale", self.transition_scale),
            ("animator_scale", self.animator_scale),
        ] {
            if !(0.0..=5.0).contains(&val) {
                return Err(RteError::InvalidInput(format!(
                    "{name} must be between 0.0 and 5.0"
                )));
            }
        }
        Ok(())
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct WallpaperConfig {
    pub active_home_path: Option<String>,
    pub active_lock_path: Option<String>,
    pub mode: String,      // "static", "live", "scheduled"
    pub crop_mode: String, // "center_crop", "fit", "parallax"
    pub schedule_enabled: bool,
    pub schedule_interval_minutes: u32,
    pub profile_name: String,
}

impl Default for WallpaperConfig {
    fn default() -> Self {
        Self {
            active_home_path: None,
            active_lock_path: None,
            mode: "static".to_string(),
            crop_mode: "center_crop".to_string(),
            schedule_enabled: false,
            schedule_interval_minutes: 60,
            profile_name: "Obsidian Horizon".to_string(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
pub struct ModuleConfigs {
    pub aod: AodConfig,
    pub lock_screen: LockScreenConfig,
    pub icons: IconConfig,
    pub fonts: FontConfig,
    pub status_bar: StatusBarConfig,
    pub control_center: ControlCenterConfig,
    pub notifications: NotificationConfig,
    pub animations: AnimationConfig,
    pub wallpapers: WallpaperConfig,
    pub palette: Option<ColorPalette>,
}
