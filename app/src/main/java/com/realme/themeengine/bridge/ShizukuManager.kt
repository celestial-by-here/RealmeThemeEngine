package com.realme.themeengine.bridge

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Centralized official Shizuku SDK manager.
 * - Detects installation, running binder state, and authorization.
 * - Requests permission safely and monitors binder/permission callbacks.
 * - Validates EVERY operation through the Rust allowlist before executing.
 * - Never executes arbitrary scripts or root commands.
 */
object ShizukuManager {
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_SHIZUKU = 9401

    @Volatile
    var lastError: String? = null
        private set

    private var listenerRegistered = false
    private var statusCallback: (() -> Unit)? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        lastError = null
        statusCallback?.invoke()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        lastError = "Shizuku binder disconnected"
        statusCallback?.invoke()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                lastError = if (grantResult == PackageManager.PERMISSION_GRANTED) null
                else "Shizuku authorization denied by user"
                statusCallback?.invoke()
            }
        }

    fun registerListeners(onChanged: () -> Unit) {
        statusCallback = onChanged
        if (!listenerRegistered) {
            try {
                Shizuku.addBinderReceivedListener(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenerRegistered = true
            } catch (e: Throwable) {
                lastError = e.message
            }
        }
    }

    fun unregisterListeners() {
        if (listenerRegistered) {
            try {
                Shizuku.removeBinderReceivedListener(binderReceivedListener)
                Shizuku.removeBinderDeadListener(binderDeadListener)
                Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            } catch (_: Throwable) {
            }
            listenerRegistered = false
        }
        statusCallback = null
    }

    fun isInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isAuthorized(): Boolean {
        return try {
            isRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun requestAuthorization(): Boolean {
        return try {
            if (!isRunning()) {
                lastError = "Shizuku service is not running"
                return false
            }
            if (Shizuku.isPreV11()) {
                lastError = "Shizuku v11+ is required"
                return false
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                return true
            }
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            true
        } catch (e: Throwable) {
            lastError = e.message ?: "Failed to request Shizuku permission"
            false
        }
    }

    fun getStatusJson(context: Context): JSONObject {
        val installed = isInstalled(context)
        val running = isRunning()
        val authorized = isAuthorized()
        val version = if (running) try { Shizuku.getVersion() } catch (_: Throwable) { -1 } else -1
        val uid = if (running) try { Shizuku.getUid() } catch (_: Throwable) { -1 } else -1
        return JSONObject().apply {
            put("installed", installed)
            put("running", running)
            put("authorized", authorized)
            put("version", version)
            put("uid", uid)
            put("last_error", lastError ?: JSONObject.NULL)
        }
    }

    data class ExecResult(
        val success: Boolean,
        val output: String,
        val error: String?
    )

    /**
     * Executes an allowlisted Android setting write after Rust validates the op & arguments.
     * Uses Shizuku's newProcess API via reflection (compatible with Shizuku SDK 13.x).
     */
    fun putAllowlistedSetting(namespace: String, key: String, value: String): ExecResult {
        val opJson = JSONObject().apply {
            put("op", "put_setting")
            put("namespace", namespace)
            put("key", key)
            put("value", value)
        }
        val validation = RustEngine.validateShizukuOp(opJson)
        if (!validation.ok) {
            RustEngine.recordOp("shizuku", "validate", false, validation.error ?: "Denied")
            return ExecResult(false, "", validation.error ?: "Blocked by RTE security policy")
        }

        if (!isAuthorized()) {
            val msg = "Shizuku is not running or not authorized"
            RustEngine.recordOp("shizuku", "put_setting", false, msg)
            return ExecResult(false, "", msg)
        }

        return try {
            val arr = JSONArray(validation.dataJson)
            val cmd = Array(arr.length()) { i -> arr.getString(i) }
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, cmd, null, null) as Process
            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val code = process.waitFor()
            val ok = code == 0
            RustEngine.recordOp(
                "shizuku",
                "put_$key",
                ok,
                if (ok) "Set $namespace.$key=$value" else "Failed ($code): $stderr"
            )
            ExecResult(ok, stdout.trim(), if (ok) null else stderr.trim().ifBlank { "Exit code $code" })
        } catch (e: Throwable) {
            val msg = e.message ?: "Shizuku execution failed"
            RustEngine.recordOp("shizuku", "put_$key", false, msg)
            ExecResult(false, "", msg)
        }
    }

    /**
     * Reads current allowlisted system settings so backups can snapshot them for rollback.
     */
    fun snapshotAllowlistedSettings(context: Context): JSONArray {
        val resolver = context.contentResolver
        val arr = JSONArray()
        val pairs = listOf(
            "global" to "window_animation_scale",
            "global" to "transition_animation_scale",
            "global" to "animator_duration_scale",
            "secure" to "icon_blacklist",
            "secure" to "clock_seconds",
            "system" to "font_scale"
        )
        for ((ns, key) in pairs) {
            val valStr = try {
                when (ns) {
                    "global" -> Settings.Global.getString(resolver, key)
                    "secure" -> Settings.Secure.getString(resolver, key)
                    "system" -> Settings.System.getString(resolver, key)
                    else -> null
                }
            } catch (_: Throwable) {
                null
            }
            arr.put(JSONObject().apply {
                put("namespace", ns)
                put("key", key)
                put("value", valStr ?: JSONObject.NULL)
            })
        }
        return arr
    }
}
