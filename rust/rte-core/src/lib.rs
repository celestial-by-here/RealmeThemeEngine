pub mod backup;
pub mod compat;
pub mod modules;
pub mod plugins;
pub mod shizuku_policy;
pub mod storage;
pub mod theme;
pub mod types;

use chrono::Utc;
use std::sync::Mutex;
use uuid::Uuid;

use backup::{BackupSnapshot, SettingSnapshot};
use compat::{evaluate_compatibility, CompatibilityReport, DeviceInfo};
use modules::ModuleConfigs;
use plugins::{verify_and_prepare_plugin, InstalledPlugin};
use shizuku_policy::{validate_shizuku_op, AllowedShizukuOp};
use storage::{build_dashboard, DashboardSnapshot, EngineState, StateStore};
use theme::{create_theme, duplicate_theme, export_theme_package, import_theme_package, ThemeProfile};
use types::{ColorPalette, OperationLog, RteError, RteResult};

/// Primary Realme Theme Engine instance owned in Rust.
pub struct RteEngine {
    store: StateStore,
    state: Mutex<EngineState>,
}

impl RteEngine {
    pub fn init(data_dir: &str) -> RteResult<Self> {
        let store = StateStore::new(data_dir)?;
        let state = store.load()?;
        Ok(Self {
            store,
            state: Mutex::new(state),
        })
    }

    fn log_op(state: &mut EngineState, module: &str, action: &str, success: bool, message: String) {
        state.operations_log.push(OperationLog {
            id: format!("op-{}", Uuid::new_v4().simple()),
            module: module.to_string(),
            action: action.to_string(),
            success,
            message,
            timestamp: Utc::now(),
        });
        if state.operations_log.len() > 200 {
            let drain_count = state.operations_log.len() - 200;
            state.operations_log.drain(0..drain_count);
        }
    }

    fn save_locked(&self, state: &EngineState) -> RteResult<()> {
        self.store.save(state)
    }

    fn active_theme_clone(state: &EngineState) -> ThemeProfile {
        state
            .themes
            .iter()
            .find(|t| t.id == state.active_theme_id)
            .cloned()
            .unwrap_or_else(ThemeProfile::builtin_obsidian)
    }

    fn push_auto_backup(state: &mut EngineState, label: &str) -> RteResult<()> {
        let theme = Self::active_theme_clone(state);
        let snap = BackupSnapshot::create(
            label,
            "auto_pre_change",
            &theme,
            &state.modules,
            Vec::new(),
        )?;
        state.backups.push(snap);
        if state.backups.len() > 30 {
            let drain = state.backups.len() - 30;
            state.backups.drain(0..drain);
        }
        Ok(())
    }

    pub fn get_dashboard(&self) -> RteResult<DashboardSnapshot> {
        let state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Ok(build_dashboard(&state))
    }

    pub fn update_device_info(&self, info: DeviceInfo) -> RteResult<CompatibilityReport> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let report = evaluate_compatibility(&info);
        state.device_info = info;
        Self::log_op(
            &mut state,
            "device",
            "probe",
            true,
            format!("Probed {}", report.target_profile),
        );
        self.save_locked(&state)?;
        Ok(report)
    }

    pub fn list_themes(&self) -> RteResult<Vec<ThemeProfile>> {
        let state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Ok(state.themes.clone())
    }

    pub fn create_new_theme(
        &self,
        name: String,
        description: String,
        palette: ColorPalette,
    ) -> RteResult<ThemeProfile> {
        let theme = create_theme(name, description, palette)?;
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        state.themes.push(theme.clone());
        Self::log_op(
            &mut state,
            "themes",
            "create",
            true,
            format!("Created theme '{}'", theme.name),
        );
        self.save_locked(&state)?;
        Ok(theme)
    }

    pub fn duplicate_existing_theme(&self, theme_id: &str) -> RteResult<ThemeProfile> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let src = state
            .themes
            .iter()
            .find(|t| t.id == theme_id)
            .ok_or_else(|| RteError::NotFound(format!("Theme {theme_id} not found")))?;
        let copy = duplicate_theme(src, None);
        state.themes.push(copy.clone());
        Self::log_op(
            &mut state,
            "themes",
            "duplicate",
            true,
            format!("Duplicated theme '{}'", copy.name),
        );
        self.save_locked(&state)?;
        Ok(copy)
    }

    pub fn delete_theme(&self, theme_id: &str) -> RteResult<()> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        if state.themes.len() <= 1 {
            return Err(RteError::InvalidInput(
                "Cannot delete the last remaining theme".into(),
            ));
        }
        if state.active_theme_id == theme_id {
            return Err(RteError::InvalidInput(
                "Cannot delete the currently active theme".into(),
            ));
        }
        let prev_len = state.themes.len();
        state.themes.retain(|t| t.id != theme_id);
        if state.themes.len() == prev_len {
            return Err(RteError::NotFound(format!("Theme {theme_id} not found")));
        }
        Self::log_op(
            &mut state,
            "themes",
            "delete",
            true,
            format!("Deleted theme {theme_id}"),
        );
        self.save_locked(&state)?;
        Ok(())
    }

    pub fn apply_theme(&self, theme_id: &str) -> RteResult<ThemeProfile> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let theme = state
            .themes
            .iter()
            .find(|t| t.id == theme_id)
            .cloned()
            .ok_or_else(|| RteError::NotFound(format!("Theme {theme_id} not found")))?;
        theme.validate()?;
        Self::push_auto_backup(&mut state, &format!("Before applying {}", theme.name))?;
        state.active_theme_id = theme.id.clone();
        state.modules = theme.modules.clone();
        Self::log_op(
            &mut state,
            "themes",
            "apply",
            true,
            format!("Applied theme '{}'", theme.name),
        );
        self.save_locked(&state)?;
        Ok(theme)
    }

    pub fn export_theme(&self, theme_id: &str) -> RteResult<String> {
        let state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let theme = state
            .themes
            .iter()
            .find(|t| t.id == theme_id)
            .ok_or_else(|| RteError::NotFound(format!("Theme {theme_id} not found")))?;
        export_theme_package(theme)
    }

    pub fn import_theme(&self, json_pkg: &str) -> RteResult<ThemeProfile> {
        let theme = import_theme_package(json_pkg)?;
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        state.themes.push(theme.clone());
        Self::log_op(
            &mut state,
            "themes",
            "import",
            true,
            format!("Imported theme '{}'", theme.name),
        );
        self.save_locked(&state)?;
        Ok(theme)
    }

    pub fn get_modules(&self) -> RteResult<ModuleConfigs> {
        let state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Ok(state.modules.clone())
    }

    pub fn update_modules(&self, updated: ModuleConfigs, label: &str) -> RteResult<ModuleConfigs> {
        updated.aod.validate()?;
        updated.animations.validate()?;
        if let Some(ref p) = updated.palette {
            p.validate()?;
        }
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Self::push_auto_backup(&mut state, &format!("Before updating {label}"))?;
        state.modules = updated.clone();
        let active_id = state.active_theme_id.clone();
        if let Some(t) = state.themes.iter_mut().find(|t| t.id == active_id) {
            t.modules = updated.clone();
            if let Some(ref p) = updated.palette {
                t.palette = p.clone();
            }
            t.updated_at = Utc::now();
        }
        // Keep active module list in sync
        let mut flags = vec!["themes".to_string(), "wallpapers".to_string(), "backup".to_string()];
        if updated.aod.enabled {
            flags.push("aod".to_string());
        }
        if updated.lock_screen.overlay_enabled {
            flags.push("lock_screen".to_string());
        }
        if updated.status_bar.overlay_simulation {
            flags.push("status_bar".to_string());
        }
        if updated.control_center.enabled {
            flags.push("control_center".to_string());
        }
        if updated.notifications.history_enabled {
            flags.push("notifications".to_string());
        }
        state.active_module_flags = flags;

        Self::log_op(
            &mut state,
            label,
            "apply",
            true,
            format!("Saved configuration for {label}"),
        );
        self.save_locked(&state)?;
        Ok(updated)
    }

    pub fn reset_module(&self, module: &str) -> RteResult<ModuleConfigs> {
        let defaults = ModuleConfigs::default();
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Self::push_auto_backup(&mut state, &format!("Before resetting {module}"))?;
        match module {
            "aod" => state.modules.aod = defaults.aod,
            "lock_screen" => state.modules.lock_screen = defaults.lock_screen,
            "icons" => state.modules.icons = defaults.icons,
            "fonts" => state.modules.fonts = defaults.fonts,
            "status_bar" => state.modules.status_bar = defaults.status_bar,
            "control_center" => state.modules.control_center = defaults.control_center,
            "notifications" => state.modules.notifications = defaults.notifications,
            "animations" => state.modules.animations = defaults.animations,
            "wallpapers" => state.modules.wallpapers = defaults.wallpapers,
            _ => {
                return Err(RteError::InvalidInput(format!(
                    "Unknown module: {module}"
                )))
            }
        }
        let result = state.modules.clone();
        Self::log_op(
            &mut state,
            module,
            "reset",
            true,
            format!("Reset {module} to safe defaults"),
        );
        self.save_locked(&state)?;
        Ok(result)
    }

    pub fn validate_shizuku_command(&self, op: AllowedShizukuOp) -> RteResult<Vec<String>> {
        validate_shizuku_op(&op)
    }

    pub fn record_operation(&self, module: &str, action: &str, success: bool, message: String) -> RteResult<()> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Self::log_op(&mut state, module, action, success, message);
        self.save_locked(&state)?;
        Ok(())
    }

    pub fn list_plugins(&self) -> RteResult<Vec<InstalledPlugin>> {
        let state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        Ok(state.plugins.clone())
    }

    pub fn install_plugin(&self, manifest_json: &str) -> RteResult<InstalledPlugin> {
        let plugin = verify_and_prepare_plugin(manifest_json)?;
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        state.plugins.retain(|p| p.manifest.id != plugin.manifest.id);
        state.plugins.push(plugin.clone());
        Self::log_op(
            &mut state,
            "plugins",
            "install",
            true,
            format!("Installed declarative plugin '{}'", plugin.manifest.name),
        );
        self.save_locked(&state)?;
        Ok(plugin)
    }

    pub fn toggle_plugin(&self, plugin_id: &str, enabled: bool) -> RteResult<InstalledPlugin> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let plugin = state
            .plugins
            .iter_mut()
            .find(|p| p.manifest.id == plugin_id)
            .ok_or_else(|| RteError::NotFound(format!("Plugin {plugin_id} not found")))?;
        plugin.enabled = enabled;
        let out = plugin.clone();
        Self::log_op(
            &mut state,
            "plugins",
            if enabled { "enable" } else { "disable" },
            true,
            format!(
                "{} plugin '{}'",
                if enabled { "Enabled" } else { "Disabled" },
                out.manifest.name
            ),
        );
        self.save_locked(&state)?;
        Ok(out)
    }

    pub fn uninstall_plugin(&self, plugin_id: &str) -> RteResult<()> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let prev = state.plugins.len();
        state.plugins.retain(|p| p.manifest.id != plugin_id);
        if state.plugins.len() == prev {
            return Err(RteError::NotFound(format!("Plugin {plugin_id} not found")));
        }
        Self::log_op(
            &mut state,
            "plugins",
            "uninstall",
            true,
            format!("Uninstalled plugin {plugin_id}"),
        );
        self.save_locked(&state)?;
        Ok(())
    }

    pub fn list_backups(&self) -> RteResult<Vec<BackupSnapshot>> {
        let state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let mut out = state.backups.clone();
        out.reverse();
        Ok(out)
    }

    pub fn create_manual_backup(
        &self,
        label: &str,
        settings: Vec<SettingSnapshot>,
    ) -> RteResult<BackupSnapshot> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let theme = Self::active_theme_clone(&state);
        let snap = BackupSnapshot::create(label, "manual", &theme, &state.modules, settings)?;
        state.backups.push(snap.clone());
        Self::log_op(
            &mut state,
            "backup",
            "create",
            true,
            format!("Created backup '{}'", snap.label),
        );
        self.save_locked(&state)?;
        Ok(snap)
    }

    pub fn restore_backup(&self, backup_id: &str) -> RteResult<BackupSnapshot> {
        let mut state = self.state.lock().map_err(|_| RteError::NotInitialized)?;
        let snap = state
            .backups
            .iter()
            .find(|b| b.id == backup_id)
            .cloned()
            .ok_or_else(|| RteError::NotFound(format!("Backup {backup_id} not found")))?;
        snap.verify()?;
        state.active_theme_id = snap.active_theme_id.clone();
        state.modules = snap.modules_snapshot.clone();
        Self::log_op(
            &mut state,
            "backup",
            "restore",
            true,
            format!("Restored backup '{}'", snap.label),
        );
        self.save_locked(&state)?;
        Ok(snap)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn full_engine_lifecycle_crud_export_backup_restore() {
        let dir = std::env::temp_dir().join(format!("rte-test-{}", Uuid::new_v4().simple()));
        let engine = RteEngine::init(dir.to_str().unwrap()).unwrap();

        // Dashboard loads
        let dash = engine.get_dashboard().unwrap();
        assert_eq!(dash.theme_count, 3);

        // Create & apply custom theme
        let created = engine
            .create_new_theme(
                "Emerald Test".into(),
                "Unit test theme".into(),
                ColorPalette::default_obsidian(),
            )
            .unwrap();
        let pkg = engine.export_theme(&created.id).unwrap();
        let imported = engine.import_theme(&pkg).unwrap();
        assert_eq!(imported.name, "Emerald Test");

        engine.apply_theme(&created.id).unwrap();
        assert!(engine.list_backups().unwrap().len() >= 1);

        // Manual backup & restore
        let bkp = engine.create_manual_backup("Test Save", vec![]).unwrap();
        let restored = engine.restore_backup(&bkp.id).unwrap();
        assert_eq!(restored.id, bkp.id);

        // Cleanup
        let _ = std::fs::remove_dir_all(dir);
    }
}
