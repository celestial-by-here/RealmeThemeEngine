use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use uuid::Uuid;

use crate::modules::ModuleConfigs;
use crate::theme::ThemeProfile;
use crate::types::{RteError, RteResult};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BackupSnapshot {
    pub id: String,
    pub label: String,
    pub reason: String, // "manual", "auto_pre_change"
    pub active_theme_id: String,
    pub theme_snapshot: ThemeProfile,
    pub modules_snapshot: ModuleConfigs,
    pub system_settings_snapshot: Vec<SettingSnapshot>,
    pub sha256: String,
    pub created_at: DateTime<Utc>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SettingSnapshot {
    pub namespace: String,
    pub key: String,
    pub value: Option<String>,
}

impl BackupSnapshot {
    pub fn create(
        label: impl Into<String>,
        reason: impl Into<String>,
        theme: &ThemeProfile,
        modules: &ModuleConfigs,
        settings: Vec<SettingSnapshot>,
    ) -> RteResult<Self> {
        let mut snap = Self {
            id: format!("bkp-{}", Uuid::new_v4().simple()),
            label: label.into(),
            reason: reason.into(),
            active_theme_id: theme.id.clone(),
            theme_snapshot: theme.clone(),
            modules_snapshot: modules.clone(),
            system_settings_snapshot: settings,
            sha256: String::new(),
            created_at: Utc::now(),
        };
        snap.sha256 = snap.compute_checksum()?;
        Ok(snap)
    }

    pub fn compute_checksum(&self) -> RteResult<String> {
        let mut clone = self.clone();
        clone.sha256 = String::new();
        let bytes = serde_json::to_vec(&clone)?;
        let mut hasher = Sha256::new();
        hasher.update(bytes);
        Ok(hex::encode(hasher.finalize()))
    }

    pub fn verify(&self) -> RteResult<()> {
        let expected = self.compute_checksum()?;
        if self.sha256 != expected {
            return Err(RteError::IntegrityFailed(format!(
                "Backup {} checksum mismatch",
                self.id
            )));
        }
        Ok(())
    }
}
