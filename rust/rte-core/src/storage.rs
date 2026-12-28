use chrono::Utc;
use serde::{Deserialize, Serialize};
use std::fs;
use std::path::{Path, PathBuf};
use uuid::Uuid;

use crate::backup::BackupSnapshot;
use crate::compat::{evaluate_compatibility, CompatibilityReport, DeviceInfo};
use crate::modules::ModuleConfigs;
use crate::plugins::{builtin_sample_plugins, InstalledPlugin};
use crate::theme::ThemeProfile;
use crate::types::{OperationLog, RteError, RteResult};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct EngineState {
    pub schema_version: u32,
    pub active_theme_id: String,
    pub themes: Vec<ThemeProfile>,
    pub modules: ModuleConfigs,
    pub plugins: Vec<InstalledPlugin>,
    pub backups: Vec<BackupSnapshot>,
    pub operations_log: Vec<OperationLog>,
    pub device_info: DeviceInfo,
    pub active_module_flags: Vec<String>,
}

impl Default for EngineState {
    fn default() -> Self {
        let obsidian = ThemeProfile::builtin_obsidian();
        let cobalt = ThemeProfile::builtin_cyber_cobalt();
        let amber = ThemeProfile::builtin_amber_graphite();
        let active_id = obsidian.id.clone();
        let modules = obsidian.modules.clone();
        Self {
            schema_version: 1,
            active_theme_id: active_id,
            themes: vec![obsidian, cobalt, amber],
            modules,
            plugins: builtin_sample_plugins(),
            backups: Vec::new(),
            operations_log: vec![OperationLog {
                id: format!("op-{}", Uuid::new_v4().simple()),
                module: "engine".into(),
                action: "init".into(),
                success: true,
                message: "Realme Theme Engine Rust core initialized".into(),
                timestamp: Utc::now(),
            }],
            device_info: DeviceInfo::default(),
            active_module_flags: vec!["themes".into(), "wallpapers".into(), "backup".into()],
        }
    }
}

pub struct StateStore {
    state_path: PathBuf,
}

impl StateStore {
    pub fn new(base_dir: impl AsRef<Path>) -> RteResult<Self> {
        let dir = base_dir.as_ref();
        fs::create_dir_all(dir)?;
        Ok(Self {
            state_path: dir.join("rte_state.json"),
        })
    }

    pub fn load(&self) -> RteResult<EngineState> {
        if !self.state_path.exists() {
            let state = EngineState::default();
            self.save(&state)?;
            return Ok(state);
        }
        let raw = fs::read_to_string(&self.state_path)?;
        let state: EngineState = serde_json::from_str(&raw)?;
        Ok(state)
    }

    /// Atomic write: writes to temp file in same directory then renames.
    pub fn save(&self, state: &EngineState) -> RteResult<()> {
        let parent = self
            .state_path
            .parent()
            .ok_or_else(|| RteError::InvalidInput("Invalid state path".into()))?;
        let tmp_path = parent.join(format!("rte_state.{}.tmp", Uuid::new_v4().simple()));
        let json = serde_json::to_string_pretty(state)?;
        fs::write(&tmp_path, json)?;
        fs::rename(&tmp_path, &self.state_path)?;
        Ok(())
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DashboardSnapshot {
    pub engine_version: String,
    pub active_theme: ThemeProfile,
    pub theme_count: usize,
    pub active_modules: Vec<String>,
    pub plugin_count: usize,
    pub enabled_plugin_count: usize,
    pub backup_count: usize,
    pub recent_operations: Vec<OperationLog>,
    pub compatibility: CompatibilityReport,
    pub shizuku_ready: bool,
}

pub fn build_dashboard(state: &EngineState) -> DashboardSnapshot {
    let active_theme = state
        .themes
        .iter()
        .find(|t| t.id == state.active_theme_id)
        .cloned()
        .unwrap_or_else(ThemeProfile::builtin_obsidian);
    let compatibility = evaluate_compatibility(&state.device_info);
    let recent_operations = state
        .operations_log
        .iter()
        .rev()
        .take(12)
        .cloned()
        .collect();
    DashboardSnapshot {
        engine_version: env!("CARGO_PKG_VERSION").to_string(),
        active_theme,
        theme_count: state.themes.len(),
        active_modules: state.active_module_flags.clone(),
        plugin_count: state.plugins.len(),
        enabled_plugin_count: state.plugins.iter().filter(|p| p.enabled).count(),
        backup_count: state.backups.len(),
        recent_operations,
        shizuku_ready: compatibility.shizuku_ready,
        compatibility,
    }
}
