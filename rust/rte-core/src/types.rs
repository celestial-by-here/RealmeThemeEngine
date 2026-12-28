use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum RteError {
    #[error("Invalid input: {0}")]
    InvalidInput(String),
    #[error("Not found: {0}")]
    NotFound(String),
    #[error("Security policy violation: {0}")]
    SecurityViolation(String),
    #[error("Compatibility restriction: {0}")]
    Incompatible(String),
    #[error("IO error: {0}")]
    Io(#[from] std::io::Error),
    #[error("Serialization error: {0}")]
    Serialization(#[from] serde_json::Error),
    #[error("Integrity check failed: {0}")]
    IntegrityFailed(String),
    #[error("Engine not initialized")]
    NotInitialized,
}

pub type RteResult<T> = Result<T, RteError>;

/// Standardized compatibility classification for every customization feature.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum FeatureStatus {
    Supported,
    SupportedWithShizuku,
    SupportedWithOverlay,
    Simulated,
    FirmwareRestricted,
    HardwareUnsupported,
    PermissionRequired,
    Unknown,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum ModuleId {
    Themes,
    Aod,
    LockScreen,
    Icons,
    Fonts,
    StatusBar,
    ControlCenter,
    Notifications,
    Animations,
    Wallpapers,
    Plugins,
    Backup,
}

impl ModuleId {
    pub fn display_name(&self) -> &'static str {
        match self {
            ModuleId::Themes => "Theme Studio",
            ModuleId::Aod => "AOD Studio",
            ModuleId::LockScreen => "Lock Screen Studio",
            ModuleId::Icons => "Icon Engine",
            ModuleId::Fonts => "Font Engine",
            ModuleId::StatusBar => "Status Bar Lab",
            ModuleId::ControlCenter => "Control Center Lab",
            ModuleId::Notifications => "Notification Studio",
            ModuleId::Animations => "Animation Studio",
            ModuleId::Wallpapers => "Wallpaper Engine",
            ModuleId::Plugins => "Plugin Manager",
            ModuleId::Backup => "Backup & Restore",
        }
    }

    pub fn all() -> &'static [ModuleId] {
        &[
            ModuleId::Themes,
            ModuleId::Aod,
            ModuleId::LockScreen,
            ModuleId::Icons,
            ModuleId::Fonts,
            ModuleId::StatusBar,
            ModuleId::ControlCenter,
            ModuleId::Notifications,
            ModuleId::Animations,
            ModuleId::Wallpapers,
            ModuleId::Plugins,
            ModuleId::Backup,
        ]
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ApiResponse<T> {
    pub ok: bool,
    pub data: Option<T>,
    pub error: Option<String>,
    pub timestamp: DateTime<Utc>,
}

impl<T> ApiResponse<T> {
    pub fn success(data: T) -> Self {
        Self {
            ok: true,
            data: Some(data),
            error: None,
            timestamp: Utc::now(),
        }
    }

    pub fn failure(err: impl ToString) -> Self {
        Self {
            ok: false,
            data: None,
            error: Some(err.to_string()),
            timestamp: Utc::now(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct OperationLog {
    pub id: String,
    pub module: String,
    pub action: String,
    pub success: bool,
    pub message: String,
    pub timestamp: DateTime<Utc>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ColorPalette {
    pub primary: String,
    pub secondary: String,
    pub accent: String,
    pub background: String,
    pub surface: String,
    pub text_primary: String,
    pub text_secondary: String,
}

impl ColorPalette {
    pub fn default_obsidian() -> Self {
        Self {
            primary: "#4ADE80".to_string(),
            secondary: "#22D3EE".to_string(),
            accent: "#A78BFA".to_string(),
            background: "#0B0F14".to_string(),
            surface: "#151B23".to_string(),
            text_primary: "#F0F6FC".to_string(),
            text_secondary: "#8B949E".to_string(),
        }
    }

    pub fn validate(&self) -> RteResult<()> {
        for (name, hex_val) in [
            ("primary", &self.primary),
            ("secondary", &self.secondary),
            ("accent", &self.accent),
            ("background", &self.background),
            ("surface", &self.surface),
            ("text_primary", &self.text_primary),
            ("text_secondary", &self.text_secondary),
        ] {
            if !is_valid_hex_color(hex_val) {
                return Err(RteError::InvalidInput(format!(
                    "Invalid hex color for {name}: {hex_val}"
                )));
            }
        }
        Ok(())
    }
}

pub fn is_valid_hex_color(s: &str) -> bool {
    let bytes = s.as_bytes();
    if bytes.is_empty() || bytes[0] != b'#' {
        return false;
    }
    let len = bytes.len() - 1;
    if len != 6 && len != 8 {
        return false;
    }
    bytes[1..].iter().all(|b| b.is_ascii_hexdigit())
}
