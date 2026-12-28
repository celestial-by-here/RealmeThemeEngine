use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use rte_core::backup::SettingSnapshot;
use rte_core::compat::DeviceInfo;
use rte_core::modules::ModuleConfigs;
use rte_core::shizuku_policy::AllowedShizukuOp;
use rte_core::types::{ApiResponse, ColorPalette};
use rte_core::RteEngine;
use serde::Serialize;
use std::sync::OnceLock;

static ENGINE: OnceLock<RteEngine> = OnceLock::new();

fn to_jstring<T: Serialize>(env: &mut JNIEnv, resp: ApiResponse<T>) -> jstring {
    let json = serde_json::to_string(&resp)
        .unwrap_or_else(|_| r#"{"ok":false,"error":"Serialization failure"}"#.to_string());
    env.new_string(json)
        .expect("Failed to create Java string")
        .into_raw()
}

fn read_string(env: &mut JNIEnv, s: &JString) -> Result<String, String> {
    env.get_string(s)
        .map(|js| js.into())
        .map_err(|e| format!("JNI string error: {e}"))
}

fn get_engine() -> Result<&'static RteEngine, String> {
    ENGINE
        .get()
        .ok_or_else(|| "Engine not initialized. Call nativeInit first.".to_string())
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
    data_dir: JString,
) -> jstring {
    let res = (|| -> Result<String, String> {
        let dir = read_string(&mut env, &data_dir)?;
        if ENGINE.get().is_none() {
            let engine = RteEngine::init(&dir).map_err(|e| e.to_string())?;
            let _ = ENGINE.set(engine);
        }
        Ok(env!("CARGO_PKG_VERSION").to_string())
    })();
    match res {
        Ok(v) => to_jstring(&mut env, ApiResponse::success(v)),
        Err(e) => to_jstring(&mut env, ApiResponse::<String>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeGetDashboard(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let res = get_engine().and_then(|e| e.get_dashboard().map_err(|er| er.to_string()));
    match res {
        Ok(d) => to_jstring(&mut env, ApiResponse::success(d)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeUpdateDeviceInfo(
    mut env: JNIEnv,
    _class: JClass,
    device_info_json: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let raw = read_string(&mut env, &device_info_json)?;
        let info: DeviceInfo = serde_json::from_str(&raw).map_err(|e| e.to_string())?;
        engine.update_device_info(info).map_err(|e| e.to_string())
    })();
    match res {
        Ok(report) => to_jstring(&mut env, ApiResponse::success(report)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeListThemes(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let res = get_engine().and_then(|e| e.list_themes().map_err(|er| er.to_string()));
    match res {
        Ok(themes) => to_jstring(&mut env, ApiResponse::success(themes)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeCreateTheme(
    mut env: JNIEnv,
    _class: JClass,
    name: JString,
    description: JString,
    palette_json: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let n = read_string(&mut env, &name)?;
        let d = read_string(&mut env, &description)?;
        let p_raw = read_string(&mut env, &palette_json)?;
        let palette: ColorPalette = serde_json::from_str(&p_raw).map_err(|e| e.to_string())?;
        engine
            .create_new_theme(n, d, palette)
            .map_err(|e| e.to_string())
    })();
    match res {
        Ok(t) => to_jstring(&mut env, ApiResponse::success(t)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeDuplicateTheme(
    mut env: JNIEnv,
    _class: JClass,
    theme_id: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &theme_id)?;
        engine.duplicate_existing_theme(&id).map_err(|e| e.to_string())
    })();
    match res {
        Ok(t) => to_jstring(&mut env, ApiResponse::success(t)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeDeleteTheme(
    mut env: JNIEnv,
    _class: JClass,
    theme_id: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &theme_id)?;
        engine.delete_theme(&id).map_err(|e| e.to_string())
    })();
    match res {
        Ok(()) => to_jstring(&mut env, ApiResponse::success(true)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeApplyTheme(
    mut env: JNIEnv,
    _class: JClass,
    theme_id: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &theme_id)?;
        engine.apply_theme(&id).map_err(|e| e.to_string())
    })();
    match res {
        Ok(t) => to_jstring(&mut env, ApiResponse::success(t)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeExportTheme(
    mut env: JNIEnv,
    _class: JClass,
    theme_id: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &theme_id)?;
        engine.export_theme(&id).map_err(|e| e.to_string())
    })();
    match res {
        Ok(pkg) => to_jstring(&mut env, ApiResponse::success(pkg)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeImportTheme(
    mut env: JNIEnv,
    _class: JClass,
    package_json: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let pkg = read_string(&mut env, &package_json)?;
        engine.import_theme(&pkg).map_err(|e| e.to_string())
    })();
    match res {
        Ok(t) => to_jstring(&mut env, ApiResponse::success(t)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeGetModules(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let res = get_engine().and_then(|e| e.get_modules().map_err(|er| er.to_string()));
    match res {
        Ok(m) => to_jstring(&mut env, ApiResponse::success(m)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeUpdateModules(
    mut env: JNIEnv,
    _class: JClass,
    modules_json: JString,
    label: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let raw = read_string(&mut env, &modules_json)?;
        let lbl = read_string(&mut env, &label)?;
        let cfg: ModuleConfigs = serde_json::from_str(&raw).map_err(|e| e.to_string())?;
        engine.update_modules(cfg, &lbl).map_err(|e| e.to_string())
    })();
    match res {
        Ok(m) => to_jstring(&mut env, ApiResponse::success(m)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeResetModule(
    mut env: JNIEnv,
    _class: JClass,
    module_name: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let m = read_string(&mut env, &module_name)?;
        engine.reset_module(&m).map_err(|e| e.to_string())
    })();
    match res {
        Ok(m) => to_jstring(&mut env, ApiResponse::success(m)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeValidateShizukuOp(
    mut env: JNIEnv,
    _class: JClass,
    op_json: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let raw = read_string(&mut env, &op_json)?;
        let op: AllowedShizukuOp = serde_json::from_str(&raw).map_err(|e| e.to_string())?;
        engine.validate_shizuku_command(op).map_err(|e| e.to_string())
    })();
    match res {
        Ok(args) => to_jstring(&mut env, ApiResponse::success(args)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeRecordOperation(
    mut env: JNIEnv,
    _class: JClass,
    module: JString,
    action: JString,
    success: jni::sys::jboolean,
    message: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let m = read_string(&mut env, &module)?;
        let a = read_string(&mut env, &action)?;
        let msg = read_string(&mut env, &message)?;
        engine
            .record_operation(&m, &a, success != 0, msg)
            .map_err(|e| e.to_string())
    })();
    match res {
        Ok(()) => to_jstring(&mut env, ApiResponse::success(true)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeListPlugins(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let res = get_engine().and_then(|e| e.list_plugins().map_err(|er| er.to_string()));
    match res {
        Ok(p) => to_jstring(&mut env, ApiResponse::success(p)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeInstallPlugin(
    mut env: JNIEnv,
    _class: JClass,
    manifest_json: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let raw = read_string(&mut env, &manifest_json)?;
        engine.install_plugin(&raw).map_err(|e| e.to_string())
    })();
    match res {
        Ok(p) => to_jstring(&mut env, ApiResponse::success(p)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeTogglePlugin(
    mut env: JNIEnv,
    _class: JClass,
    plugin_id: JString,
    enabled: jni::sys::jboolean,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &plugin_id)?;
        engine
            .toggle_plugin(&id, enabled != 0)
            .map_err(|e| e.to_string())
    })();
    match res {
        Ok(p) => to_jstring(&mut env, ApiResponse::success(p)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeUninstallPlugin(
    mut env: JNIEnv,
    _class: JClass,
    plugin_id: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &plugin_id)?;
        engine.uninstall_plugin(&id).map_err(|e| e.to_string())
    })();
    match res {
        Ok(()) => to_jstring(&mut env, ApiResponse::success(true)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeListBackups(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let res = get_engine().and_then(|e| e.list_backups().map_err(|er| er.to_string()));
    match res {
        Ok(b) => to_jstring(&mut env, ApiResponse::success(b)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeCreateBackup(
    mut env: JNIEnv,
    _class: JClass,
    label: JString,
    settings_json: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let lbl = read_string(&mut env, &label)?;
        let raw = read_string(&mut env, &settings_json)?;
        let settings: Vec<SettingSnapshot> =
            if raw.trim().is_empty() { vec![] } else { serde_json::from_str(&raw).map_err(|e| e.to_string())? };
        engine
            .create_manual_backup(&lbl, settings)
            .map_err(|e| e.to_string())
    })();
    match res {
        Ok(b) => to_jstring(&mut env, ApiResponse::success(b)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_realme_themeengine_bridge_RustEngine_nativeRestoreBackup(
    mut env: JNIEnv,
    _class: JClass,
    backup_id: JString,
) -> jstring {
    let res = (|| {
        let engine = get_engine()?;
        let id = read_string(&mut env, &backup_id)?;
        engine.restore_backup(&id).map_err(|e| e.to_string())
    })();
    match res {
        Ok(b) => to_jstring(&mut env, ApiResponse::success(b)),
        Err(e) => to_jstring(&mut env, ApiResponse::<()>::failure(e)),
    }
}
