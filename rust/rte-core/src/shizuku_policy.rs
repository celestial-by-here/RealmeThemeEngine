use serde::{Deserialize, Serialize};
use crate::types::{RteError, RteResult};

/// Strict allowlist of Shizuku-mediated Android settings operations.
/// Never executes arbitrary shell commands or scripts from theme packages.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "op", rename_all = "snake_case")]
pub enum AllowedShizukuOp {
    /// Reads a setting from global/secure/system namespace.
    GetSetting { namespace: SettingNamespace, key: String },
    /// Writes a validated value to an allowlisted setting key.
    PutSetting {
        namespace: SettingNamespace,
        key: String,
        value: String,
    },
    /// Resets an allowlisted setting key to its default value.
    DeleteSetting { namespace: SettingNamespace, key: String },
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum SettingNamespace {
    Global,
    Secure,
    System,
}

impl SettingNamespace {
    pub fn as_str(&self) -> &'static str {
        match self {
            SettingNamespace::Global => "global",
            SettingNamespace::Secure => "secure",
            SettingNamespace::System => "system",
        }
    }
}

/// Validates a Shizuku operation against the strict security allowlist.
pub fn validate_shizuku_op(op: &AllowedShizukuOp) -> RteResult<Vec<String>> {
    match op {
        AllowedShizukuOp::GetSetting { namespace, key } => {
            validate_key_allowlist(*namespace, key)?;
            Ok(vec![
                "settings".to_string(),
                "get".to_string(),
                namespace.as_str().to_string(),
                key.clone(),
            ])
        }
        AllowedShizukuOp::PutSetting {
            namespace,
            key,
            value,
        } => {
            validate_key_allowlist(*namespace, key)?;
            validate_value(*namespace, key, value)?;
            Ok(vec![
                "settings".to_string(),
                "put".to_string(),
                namespace.as_str().to_string(),
                key.clone(),
                value.clone(),
            ])
        }
        AllowedShizukuOp::DeleteSetting { namespace, key } => {
            validate_key_allowlist(*namespace, key)?;
            Ok(vec![
                "settings".to_string(),
                "delete".to_string(),
                namespace.as_str().to_string(),
                key.clone(),
            ])
        }
    }
}

fn validate_key_allowlist(namespace: SettingNamespace, key: &str) -> RteResult<()> {
    let allowed = match namespace {
        SettingNamespace::Global => matches!(
            key,
            "window_animation_scale"
                | "transition_animation_scale"
                | "animator_duration_scale"
                | "heads_up_notifications_enabled"
        ),
        SettingNamespace::Secure => matches!(
            key,
            "icon_blacklist"
                | "clock_seconds"
                | "ui_night_mode"
                | "lock_screen_show_notifications"
                | "lock_screen_allow_private_notifications"
        ),
        SettingNamespace::System => matches!(
            key,
            "font_scale" | "screen_brightness_mode" | "screen_off_timeout"
        ),
    };

    if !allowed {
        return Err(RteError::SecurityViolation(format!(
            "Setting {}.{} is not in the RTE allowlist",
            namespace.as_str(),
            key
        )));
    }
    Ok(())
}

fn validate_value(namespace: SettingNamespace, key: &str, value: &str) -> RteResult<()> {
    if value.len() > 256 {
        return Err(RteError::InvalidInput("Setting value too long".into()));
    }
    if value
        .chars()
        .any(|c| matches!(c, ';' | '|' | '&' | '`' | '$' | '\n' | '\r' | '\0'))
    {
        return Err(RteError::SecurityViolation(
            "Setting value contains forbidden shell metacharacters".into(),
        ));
    }

    match (namespace, key) {
        (
            SettingNamespace::Global,
            "window_animation_scale" | "transition_animation_scale" | "animator_duration_scale",
        ) => {
            let v: f32 = value
                .parse()
                .map_err(|_| RteError::InvalidInput("Animation scale must be a float".into()))?;
            if !(0.0..=5.0).contains(&v) {
                return Err(RteError::InvalidInput(
                    "Animation scale must be between 0.0 and 5.0".into(),
                ));
            }
        }
        (SettingNamespace::Global, "heads_up_notifications_enabled")
        | (SettingNamespace::Secure, "clock_seconds")
        | (SettingNamespace::Secure, "lock_screen_show_notifications")
        | (SettingNamespace::Secure, "lock_screen_allow_private_notifications")
        | (SettingNamespace::System, "screen_brightness_mode") => {
            if value != "0" && value != "1" {
                return Err(RteError::InvalidInput("Value must be '0' or '1'".into()));
            }
        }
        (SettingNamespace::Secure, "ui_night_mode") => {
            if !matches!(value, "0" | "1" | "2") {
                return Err(RteError::InvalidInput(
                    "ui_night_mode must be '0', '1', or '2'".into(),
                ));
            }
        }
        (SettingNamespace::Secure, "icon_blacklist") => {
            // Only lowercase letters, digits, underscores, and commas
            if !value
                .chars()
                .all(|c| c.is_ascii_lowercase() || c.is_ascii_digit() || c == '_' || c == ',')
            {
                return Err(RteError::InvalidInput(
                    "icon_blacklist contains invalid characters".into(),
                ));
            }
        }
        (SettingNamespace::System, "font_scale") => {
            let v: f32 = value
                .parse()
                .map_err(|_| RteError::InvalidInput("font_scale must be a float".into()))?;
            if !(0.75..=1.5).contains(&v) {
                return Err(RteError::InvalidInput(
                    "font_scale must be between 0.75 and 1.5".into(),
                ));
            }
        }
        (SettingNamespace::System, "screen_off_timeout") => {
            let v: u64 = value
                .parse()
                .map_err(|_| RteError::InvalidInput("Timeout must be integer ms".into()))?;
            if !(15_000..=1_800_000).contains(&v) {
                return Err(RteError::InvalidInput(
                    "screen_off_timeout must be between 15000 and 1800000 ms".into(),
                ));
            }
        }
        _ => {}
    }

    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_unlisted_setting_key() {
        let op = AllowedShizukuOp::PutSetting {
            namespace: SettingNamespace::Global,
            key: "adb_enabled".into(),
            value: "0".into(),
        };
        assert!(validate_shizuku_op(&op).is_err());
    }

    #[test]
    fn rejects_shell_injection() {
        let op = AllowedShizukuOp::PutSetting {
            namespace: SettingNamespace::Secure,
            key: "icon_blacklist".into(),
            value: "alarm;rm -rf /".into(),
        };
        assert!(validate_shizuku_op(&op).is_err());
    }

    #[test]
    fn accepts_valid_animation_scale() {
        let op = AllowedShizukuOp::PutSetting {
            namespace: SettingNamespace::Global,
            key: "window_animation_scale".into(),
            value: "0.5".into(),
        };
        let args = validate_shizuku_op(&op).unwrap();
        assert_eq!(
            args,
            vec!["settings", "put", "global", "window_animation_scale", "0.5"]
        );
    }
}
