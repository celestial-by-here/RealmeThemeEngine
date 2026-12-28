package com.realme.themeengine.bridge

import android.Manifest
import android.app.ActivityManager
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

/**
 * Probes real device hardware, display, memory, storage, permission, and Shizuku state
 * from official Android APIs and feeds it into the Rust compatibility engine.
 */
object DeviceProbe {
    fun probe(context: Context): JSONObject {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val dm = context.resources.displayMetrics
        val (widthPx, heightPx) = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.maximumWindowMetrics.bounds
                bounds.width() to bounds.height()
            } else {
                dm.widthPixels to dm.heightPixels
            }
        } catch (_: Throwable) {
            dm.widthPixels to dm.heightPixels
        }

        val display = try {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
            displayManager?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
        } catch (_: Throwable) {
            null
        }
        val refreshRate = try { display?.refreshRate ?: 60f } catch (_: Throwable) { 60f }
        val hdrCapable = try { display?.isHdr ?: false } catch (_: Throwable) { false }
        val wideColor = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                display?.isWideColorGamut ?: false
            } else false
        } catch (_: Throwable) { false }

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorageMb = (stat.totalBytes / (1024L * 1024L))
        val availStorageMb = (stat.availableBytes / (1024L * 1024L))

        val overlayPerm = Settings.canDrawOverlays(context)
        val writeSettingsPerm = Settings.System.canWrite(context)
        val notifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true

        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: ""
        val listenerEnabled = enabledListeners.contains(context.packageName)

        val liveWallpaperSupported =
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LIVE_WALLPAPER)

        val realmeUiVer = getSystemProp("ro.build.version.oplusrom")
            .ifBlank { getSystemProp("ro.build.version.realmeui") }
            .ifBlank { "Unknown" }

        // Detect LCD vs OLED honestly: RMX5313 (realme Note 70T) uses an IPS LCD panel.
        // We never claim OLED/native AOD unless the system explicitly advertises it.
        val model = Build.MODEL ?: "Unknown"
        val displayTech = when {
            model.contains("RMX5313", ignoreCase = true) -> "IPS LCD (RMX5313 profile)"
            hdrCapable && wideColor -> "OLED/AMOLED (inferred, unverified)"
            else -> "LCD / Unverified"
        }

        val shizukuStatus = ShizukuManager.getStatusJson(context)

        val supportedAbis = JSONArray().apply {
            Build.SUPPORTED_ABIS.forEach { put(it) }
        }

        return JSONObject().apply {
            put("manufacturer", Build.MANUFACTURER ?: "Unknown")
            put("brand", Build.BRAND ?: "Unknown")
            put("model", model)
            put("device", Build.DEVICE ?: "Unknown")
            put("product", Build.PRODUCT ?: "Unknown")
            put("android_version", Build.VERSION.RELEASE ?: "Unknown")
            put("sdk_int", Build.VERSION.SDK_INT)
            put("build_fingerprint", Build.FINGERPRINT ?: "Unknown")
            put("realme_ui_version", realmeUiVer)
            put("cpu_abi", Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a")
            put("supported_abis", supportedAbis)
            put("screen_width_px", widthPx)
            put("screen_height_px", heightPx)
            put("density_dpi", dm.densityDpi)
            put("refresh_rate_hz", refreshRate.toDouble())
            put("display_technology", displayTech)
            put("wide_color_gamut", wideColor)
            put("hdr_capable", hdrCapable)
            put("total_ram_mb", memInfo.totalMem / (1024L * 1024L))
            put("available_ram_mb", memInfo.availMem / (1024L * 1024L))
            put("total_storage_mb", totalStorageMb)
            put("available_storage_mb", availStorageMb)
            put("overlay_permission", overlayPerm)
            put("notification_permission", notifPerm)
            put("notification_listener_enabled", listenerEnabled)
            put("write_settings_permission", writeSettingsPerm)
            put("native_aod_reported", false)
            put("live_wallpaper_supported", liveWallpaperSupported)
            put("shizuku", shizukuStatus)
        }
    }

    private fun getSystemProp(key: String): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            method.invoke(null, key, "") as? String ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
