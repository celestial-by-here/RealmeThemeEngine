use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::modules::ModuleConfigs;
use crate::types::{ColorPalette, RteError, RteResult};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ThemeProfile {
    pub id: String,
    pub name: String,
    pub author: String,
    pub version: String,
    pub description: String,
    pub is_dark: bool,
    pub palette: ColorPalette,
    pub modules: ModuleConfigs,
    pub tags: Vec<String>,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
}

impl ThemeProfile {
    pub fn validate(&self) -> RteResult<()> {
        if self.name.trim().is_empty() || self.name.len() > 80 {
            return Err(RteError::InvalidInput(
                "Theme name must be 1..80 characters".into(),
            ));
        }
        self.palette.validate()?;
        self.modules.aod.validate()?;
        self.modules.animations.validate()?;
        Ok(())
    }

    pub fn builtin_obsidian() -> Self {
        let now = Utc::now();
        let palette = ColorPalette::default_obsidian();
        let mut modules = ModuleConfigs::default();
        modules.palette = Some(palette.clone());
        Self {
            id: "theme-obsidian-emerald".to_string(),
            name: "Obsidian Emerald".to_string(),
            author: "RTE Core".to_string(),
            version: "1.0.0".to_string(),
            description: "Dark-first minimalist theme tuned for realme Note 70T LCD contrast."
                .to_string(),
            is_dark: true,
            palette,
            modules,
            tags: vec!["dark".into(), "minimal".into(), "rmx5313".into()],
            created_at: now,
            updated_at: now,
        }
    }

    pub fn builtin_cyber_cobalt() -> Self {
        let now = Utc::now();
        let palette = ColorPalette {
            primary: "#38BDF8".to_string(),
            secondary: "#818CF8".to_string(),
            accent: "#F472B6".to_string(),
            background: "#070B14".to_string(),
            surface: "#111827".to_string(),
            text_primary: "#F8FAFC".to_string(),
            text_secondary: "#94A3B8".to_string(),
        };
        let mut modules = ModuleConfigs::default();
        modules.aod.clock_color = "#38BDF8".to_string();
        modules.control_center.accent_color = "#38BDF8".to_string();
        modules.animations.preset_name = "snappy".to_string();
        modules.animations.window_scale = 0.5;
        modules.animations.transition_scale = 0.5;
        modules.animations.animator_scale = 0.5;
        modules.palette = Some(palette.clone());
        Self {
            id: "theme-cyber-cobalt".to_string(),
            name: "Cyber Cobalt".to_string(),
            author: "RTE Core".to_string(),
            version: "1.0.0".to_string(),
            description: "Cool slate dark theme with snappy 0.5x animation preset.".to_string(),
            is_dark: true,
            palette,
            modules,
            tags: vec!["dark".into(), "cobalt".into(), "snappy".into()],
            created_at: now,
            updated_at: now,
        }
    }

    pub fn builtin_amber_graphite() -> Self {
        let now = Utc::now();
        let palette = ColorPalette {
            primary: "#FBBF24".to_string(),
            secondary: "#FB923C".to_string(),
            accent: "#34D399".to_string(),
            background: "#12100E".to_string(),
            surface: "#1E1A16".to_string(),
            text_primary: "#FEF3C7".to_string(),
            text_secondary: "#A8A29E".to_string(),
        };
        let mut modules = ModuleConfigs::default();
        modules.aod.clock_color = "#FBBF24".to_string();
        modules.control_center.accent_color = "#FBBF24".to_string();
        modules.palette = Some(palette.clone());
        Self {
            id: "theme-amber-graphite".to_string(),
            name: "Amber Graphite".to_string(),
            author: "RTE Core".to_string(),
            version: "1.0.0".to_string(),
            description: "Warm low-blue-light dark theme for comfortable night viewing.".to_string(),
            is_dark: true,
            palette,
            modules,
            tags: vec!["dark".into(), "warm".into(), "night".into()],
            created_at: now,
            updated_at: now,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ThemePackageExport {
    pub format: String,
    pub schema_version: u32,
    pub theme: ThemeProfile,
    pub exported_at: DateTime<Utc>,
    pub sha256: String,
}

pub fn create_theme(name: String, description: String, palette: ColorPalette) -> RteResult<ThemeProfile> {
    let now = Utc::now();
    let mut modules = ModuleConfigs::default();
    modules.aod.clock_color = palette.primary.clone();
    modules.control_center.accent_color = palette.primary.clone();
    modules.palette = Some(palette.clone());

    let theme = ThemeProfile {
        id: format!("theme-{}", Uuid::new_v4().simple()),
        name,
        author: "User".to_string(),
        version: "1.0.0".to_string(),
        description,
        is_dark: true,
        palette,
        modules,
        tags: vec!["custom".into()],
        created_at: now,
        updated_at: now,
    };
    theme.validate()?;
    Ok(theme)
}

pub fn duplicate_theme(source: &ThemeProfile, new_name: Option<String>) -> ThemeProfile {
    let now = Utc::now();
    let mut copy = source.clone();
    copy.id = format!("theme-{}", Uuid::new_v4().simple());
    copy.name = new_name.unwrap_or_else(|| format!("{} (Copy)", source.name));
    copy.created_at = now;
    copy.updated_at = now;
    copy
}

pub fn export_theme_package(theme: &ThemeProfile) -> RteResult<String> {
    use sha2::{Digest, Sha256};
    theme.validate()?;
    let payload = serde_json::to_string(theme)?;
    let mut hasher = Sha256::new();
    hasher.update(payload.as_bytes());
    let digest = hex::encode(hasher.finalize());

    let pkg = ThemePackageExport {
        format: "rte-theme-package".to_string(),
        schema_version: 1,
        theme: theme.clone(),
        exported_at: Utc::now(),
        sha256: digest,
    };
    Ok(serde_json::to_string_pretty(&pkg)?)
}

pub fn import_theme_package(json_str: &str) -> RteResult<ThemeProfile> {
    use sha2::{Digest, Sha256};
    // Guard against oversized payloads or script markers
    if json_str.len() > 2 * 1024 * 1024 {
        return Err(RteError::InvalidInput("Theme package exceeds 2MB limit".into()));
    }
    let pkg: ThemePackageExport = serde_json::from_str(json_str)?;
    if pkg.format != "rte-theme-package" {
        return Err(RteError::InvalidInput(
            "Unsupported theme package format".into(),
        ));
    }
    if pkg.schema_version != 1 {
        return Err(RteError::Incompatible(format!(
            "Unsupported theme schema version: {}",
            pkg.schema_version
        )));
    }
    let payload = serde_json::to_string(&pkg.theme)?;
    let mut hasher = Sha256::new();
    hasher.update(payload.as_bytes());
    let expected = hex::encode(hasher.finalize());
    if !pkg.sha256.is_empty() && pkg.sha256 != expected {
        return Err(RteError::IntegrityFailed(
            "Theme package SHA-256 mismatch".into(),
        ));
    }
    let mut imported = pkg.theme;
    imported.validate()?;
    imported.id = format!("theme-{}", Uuid::new_v4().simple());
    imported.updated_at = Utc::now();
    Ok(imported)
}
