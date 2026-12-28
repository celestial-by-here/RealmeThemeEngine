use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

use crate::types::{RteError, RteResult};

/// Declarative-only plugin manifest. Native code execution is strictly forbidden.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PluginManifest {
    pub id: String,
    pub name: String,
    pub version: String,
    pub author: String,
    pub description: String,
    pub min_engine_version: String,
    pub permissions: Vec<String>,
    pub dependencies: Vec<String>,
    pub provides_modules: Vec<String>,
    pub declarative_payload_json: String,
    pub sha256: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct InstalledPlugin {
    pub manifest: PluginManifest,
    pub enabled: bool,
    pub integrity_verified: bool,
    pub installed_at: DateTime<Utc>,
}

const ALLOWED_PLUGIN_PERMISSIONS: &[&str] = &[
    "read_theme",
    "write_palette",
    "provide_aod_preset",
    "provide_lock_preset",
    "provide_icon_map",
    "provide_wallpaper_profile",
    "provide_cc_tiles",
];

pub fn verify_and_prepare_plugin(manifest_json: &str) -> RteResult<InstalledPlugin> {
    if manifest_json.len() > 1024 * 1024 {
        return Err(RteError::InvalidInput("Plugin manifest too large (>1MB)".into()));
    }
    let manifest: PluginManifest = serde_json::from_str(manifest_json)?;
    if manifest.id.trim().is_empty()
        || !manifest
            .id
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '_' || c == '-')
    {
        return Err(RteError::InvalidInput("Invalid plugin id".into()));
    }
    if manifest.name.trim().is_empty() {
        return Err(RteError::InvalidInput("Plugin name cannot be empty".into()));
    }

    // Reject undeclared/dangerous permissions (no shell, no root, no native exec)
    for perm in &manifest.permissions {
        if !ALLOWED_PLUGIN_PERMISSIONS.contains(&perm.as_str()) {
            return Err(RteError::SecurityViolation(format!(
                "Plugin requests disallowed permission: {perm}"
            )));
        }
    }

    // Verify SHA-256 of declarative payload
    let mut hasher = Sha256::new();
    hasher.update(manifest.declarative_payload_json.as_bytes());
    let computed = hex::encode(hasher.finalize());
    if !manifest.sha256.is_empty() && manifest.sha256 != computed {
        return Err(RteError::IntegrityFailed(
            "Plugin payload SHA-256 checksum mismatch".into(),
        ));
    }

    // Ensure payload itself is valid JSON (declarative only)
    let _: serde_json::Value = serde_json::from_str(&manifest.declarative_payload_json)
        .map_err(|e| RteError::InvalidInput(format!("Plugin payload is not valid JSON: {e}")))?;

    Ok(InstalledPlugin {
        manifest,
        enabled: true,
        integrity_verified: true,
        installed_at: Utc::now(),
    })
}

pub fn builtin_sample_plugins() -> Vec<InstalledPlugin> {
    let payload_a = r##"{"aod_presets":[{"name":"Emerald Minimal","clock_style":"digital","clock_color":"#4ADE80"}]}"##;
    let payload_b = r#"{"cc_tiles":[{"id":"battery_saver","label":"Battery Info","group":"Utilities"}]}"#;

    let mut h1 = Sha256::new();
    h1.update(payload_a.as_bytes());
    let mut h2 = Sha256::new();
    h2.update(payload_b.as_bytes());

    vec![
        InstalledPlugin {
            manifest: PluginManifest {
                id: "com.rte.plugin.aod-minimal".into(),
                name: "Emerald AOD Presets".into(),
                version: "1.0.0".into(),
                author: "RTE Core".into(),
                description: "Adds curated low-brightness digital AOD layouts safe for LCD panels."
                    .into(),
                min_engine_version: "1.0.0".into(),
                permissions: vec!["provide_aod_preset".into()],
                dependencies: vec![],
                provides_modules: vec!["aod".into()],
                declarative_payload_json: payload_a.into(),
                sha256: hex::encode(h1.finalize()),
            },
            enabled: true,
            integrity_verified: true,
            installed_at: Utc::now(),
        },
        InstalledPlugin {
            manifest: PluginManifest {
                id: "com.rte.plugin.cc-utilities".into(),
                name: "Control Center Utility Tiles".into(),
                version: "1.0.0".into(),
                author: "RTE Core".into(),
                description: "Adds declarative utility tile presets for the standalone control panel."
                    .into(),
                min_engine_version: "1.0.0".into(),
                permissions: vec!["provide_cc_tiles".into()],
                dependencies: vec![],
                provides_modules: vec!["control_center".into()],
                declarative_payload_json: payload_b.into(),
                sha256: hex::encode(h2.finalize()),
            },
            enabled: false,
            integrity_verified: true,
            installed_at: Utc::now(),
        },
    ]
}
