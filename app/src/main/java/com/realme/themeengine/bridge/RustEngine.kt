package com.realme.themeengine.bridge

import org.json.JSONArray
import org.json.JSONObject

/**
 * Thin JNI bridge to the Rust core engine (`librte_engine.so`).
 * All business logic, validation, compatibility classification, theme CRUD,
 * plugin integrity verification, and backups live in Rust.
 */
object RustEngine {
    init {
        System.loadLibrary("rte_engine")
    }

    external fun nativeInit(dataDir: String): String
    external fun nativeGetDashboard(): String
    external fun nativeUpdateDeviceInfo(deviceInfoJson: String): String
    external fun nativeListThemes(): String
    external fun nativeCreateTheme(name: String, description: String, paletteJson: String): String
    external fun nativeDuplicateTheme(themeId: String): String
    external fun nativeDeleteTheme(themeId: String): String
    external fun nativeApplyTheme(themeId: String): String
    external fun nativeExportTheme(themeId: String): String
    external fun nativeImportTheme(packageJson: String): String
    external fun nativeGetModules(): String
    external fun nativeUpdateModules(modulesJson: String, label: String): String
    external fun nativeResetModule(moduleName: String): String
    external fun nativeValidateShizukuOp(opJson: String): String
    external fun nativeRecordOperation(module: String, action: String, success: Boolean, message: String): String
    external fun nativeListPlugins(): String
    external fun nativeInstallPlugin(manifestJson: String): String
    external fun nativeTogglePlugin(pluginId: String, enabled: Boolean): String
    external fun nativeUninstallPlugin(pluginId: String): String
    external fun nativeListBackups(): String
    external fun nativeCreateBackup(label: String, settingsJson: String): String
    external fun nativeRestoreBackup(backupId: String): String

    data class EngineResult(
        val ok: Boolean,
        val dataJson: String,
        val error: String?
    )

    fun parse(rawJson: String): EngineResult {
        return try {
            val obj = JSONObject(rawJson)
            val ok = obj.optBoolean("ok", false)
            val err = if (obj.isNull("error")) null else obj.optString("error")
            val data = when {
                obj.isNull("data") -> ""
                else -> obj.opt("data")?.toString() ?: ""
            }
            EngineResult(ok, data, err)
        } catch (e: Exception) {
            EngineResult(false, "", "JSON parse error: ${e.message}")
        }
    }

    fun init(dataDir: String): EngineResult = parse(nativeInit(dataDir))
    fun dashboard(): EngineResult = parse(nativeGetDashboard())
    fun updateDeviceInfo(json: JSONObject): EngineResult = parse(nativeUpdateDeviceInfo(json.toString()))
    fun listThemes(): EngineResult = parse(nativeListThemes())
    fun createTheme(name: String, desc: String, palette: JSONObject): EngineResult =
        parse(nativeCreateTheme(name, desc, palette.toString()))
    fun duplicateTheme(id: String): EngineResult = parse(nativeDuplicateTheme(id))
    fun deleteTheme(id: String): EngineResult = parse(nativeDeleteTheme(id))
    fun applyTheme(id: String): EngineResult = parse(nativeApplyTheme(id))
    fun exportTheme(id: String): EngineResult = parse(nativeExportTheme(id))
    fun importTheme(pkgJson: String): EngineResult = parse(nativeImportTheme(pkgJson))
    fun getModules(): EngineResult = parse(nativeGetModules())
    fun updateModules(modules: JSONObject, label: String): EngineResult =
        parse(nativeUpdateModules(modules.toString(), label))
    fun resetModule(module: String): EngineResult = parse(nativeResetModule(module))
    fun validateShizukuOp(op: JSONObject): EngineResult = parse(nativeValidateShizukuOp(op.toString()))
    fun recordOp(module: String, action: String, success: Boolean, message: String) {
        nativeRecordOperation(module, action, success, message)
    }
    fun listPlugins(): EngineResult = parse(nativeListPlugins())
    fun installPlugin(manifestJson: String): EngineResult = parse(nativeInstallPlugin(manifestJson))
    fun togglePlugin(id: String, enabled: Boolean): EngineResult = parse(nativeTogglePlugin(id, enabled))
    fun uninstallPlugin(id: String): EngineResult = parse(nativeUninstallPlugin(id))
    fun listBackups(): EngineResult = parse(nativeListBackups())
    fun createBackup(label: String, settings: JSONArray = JSONArray()): EngineResult =
        parse(nativeCreateBackup(label, settings.toString()))
    fun restoreBackup(id: String): EngineResult = parse(nativeRestoreBackup(id))
}
