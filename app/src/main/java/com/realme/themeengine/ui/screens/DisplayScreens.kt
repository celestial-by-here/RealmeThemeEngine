package com.realme.themeengine.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realme.themeengine.bridge.RustEngine
import com.realme.themeengine.bridge.ShizukuManager
import com.realme.themeengine.service.AodOverlayService
import com.realme.themeengine.service.ControlCenterOverlayService
import com.realme.themeengine.ui.components.*
import com.realme.themeengine.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AodScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    var modules by remember { mutableStateOf(loadModules()) }
    val aod = modules.optJSONObject("aod") ?: JSONObject()

    var clockStyle by remember { mutableStateOf(aod.optString("clock_style", "digital")) }
    var showDate by remember { mutableStateOf(aod.optBoolean("show_date", true)) }
    var showBattery by remember { mutableStateOf(aod.optBoolean("show_battery", true)) }
    var timeoutSec by remember { mutableStateOf(aod.optInt("timeout_seconds", 12).toFloat()) }
    var clockColor by remember { mutableStateOf(aod.optString("clock_color", "#4ADE80")) }

    val nowTime = remember(clockStyle) {
        SimpleDateFormat(if (clockStyle == "stacked") "HH\nmm" else "HH:mm", Locale.getDefault()).format(Date())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("AOD Studio", "Honest LCD detection • Battery-aware Simulated AOD")
        }
        item {
            RteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("True Hardware AOD", style = MaterialTheme.typography.titleMedium)
                    StatusBadge("HARDWARE_UNSUPPORTED")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "RMX5313 uses an LCD panel. True per-pixel OLED AOD is not available and RTE never keeps the backlight permanently on. Use Simulated AOD Overlay with a 5–60s auto-timeout.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RteWarning
                )
            }
        }
        // Live Preview Box
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .border(1.dp, RteBorder, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        nowTime,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Light,
                        color = parseHexColor(clockColor),
                        lineHeight = 46.sp
                    )
                    if (showDate) {
                        Text(
                            SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()),
                            color = Color(0xFFB0BEC5),
                            fontSize = 14.sp
                        )
                    }
                    if (showBattery) {
                        Text("Battery 84% • Simulated", color = Color(0xFF78909C), fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            RteCard {
                Text("Configure Layout", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Clock Style", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    listOf("digital", "analog", "minimal", "stacked").forEach { style ->
                        FilterChip(
                            selected = clockStyle == style,
                            onClick = { clockStyle = style },
                            label = { Text(style.replaceFirstChar { it.uppercase() }, fontSize = 11.sp) }
                        )
                    }
                }
                Text("Clock Color", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    listOf("#4ADE80", "#22D3EE", "#A78BFA", "#FBBF24", "#F8FAFC").forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(parseHexColor(hex))
                                .border(
                                    width = if (clockColor == hex) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { clockColor = hex }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Date")
                    Switch(checked = showDate, onCheckedChange = { showDate = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Battery")
                    Switch(checked = showBattery, onCheckedChange = { showBattery = it })
                }
                Text("Safety Auto-Timeout: ${timeoutSec.toInt()}s", style = MaterialTheme.typography.bodySmall)
                Slider(value = timeoutSec, onValueChange = { timeoutSec = it }, valueRange = 5f..60f)
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    previewLabel = "Launch Sim",
                    onPreview = {
                        if (Settings.canDrawOverlays(ctx)) {
                            AodOverlayService.launch(ctx, timeoutSec.toInt())
                            onMessage("Launched Simulated AOD (${timeoutSec.toInt()}s)")
                        } else {
                            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                            onMessage("Grant Display over other apps first")
                        }
                    },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        updated.put("aod", JSONObject().apply {
                            put("enabled", true)
                            put("simulation_mode", true)
                            put("clock_style", clockStyle)
                            put("show_date", showDate)
                            put("show_battery", showBattery)
                            put("show_notifications", true)
                            put("clock_color", clockColor)
                            put("font_family", "sans-serif-light")
                            put("vertical_position", 0.32)
                            put("timeout_seconds", timeoutSec.toInt())
                            put("brightness_percent", 15)
                        })
                        val res = RustEngine.updateModules(updated, "aod")
                        if (res.ok) {
                            modules = JSONObject(res.dataJson)
                            onRefresh()
                            onMessage("AOD simulation profile saved")
                        } else onMessage(res.error ?: "Failed to save AOD config")
                    },
                    onReset = {
                        val res = RustEngine.resetModule("aod")
                        if (res.ok) {
                            modules = JSONObject(res.dataJson)
                            onRefresh()
                            onMessage("AOD reset to defaults")
                        } else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun LockScreenScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    var modules by remember { mutableStateOf(loadModules()) }
    val ls = modules.optJSONObject("lock_screen") ?: JSONObject()

    var presetName by remember { mutableStateOf(ls.optString("preset_name", "Obsidian Clean")) }
    var clockStyle by remember { mutableStateOf(ls.optString("clock_style", "bold")) }
    var notifStyle by remember { mutableStateOf(ls.optString("notification_style", "compact")) }
    var hideSensitive by remember { mutableStateOf(ls.optBoolean("hide_sensitive_content", true)) }
    var showBattery by remember { mutableStateOf(ls.optBoolean("show_battery_widget", true)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Lock Screen Studio", "Non-destructive presets • Secure keyguard untouched") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Native Keyguard Replacement", style = MaterialTheme.typography.titleMedium)
                    StatusBadge("FIRMWARE_RESTRICTED")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "RTE never replaces or interferes with PIN, pattern, password, or biometric unlock.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            RteCard {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("Clock Style", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("bold", "classic", "side", "minimal").forEach { s ->
                        FilterChip(selected = clockStyle == s, onClick = { clockStyle = s }, label = { Text(s, fontSize = 11.sp) })
                    }
                }
                Text("Notification Appearance", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("cards", "compact", "icons_only").forEach { s ->
                        FilterChip(selected = notifStyle == s, onClick = { notifStyle = s }, label = { Text(s, fontSize = 11.sp) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide Sensitive Content")
                    Switch(checked = hideSensitive, onCheckedChange = { hideSensitive = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Battery Widget")
                    Switch(checked = showBattery, onCheckedChange = { showBattery = it })
                }
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    onPreview = { onMessage("Previewing lock preset '$presetName' ($clockStyle / $notifStyle)") },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        updated.put("lock_screen", JSONObject().apply {
                            put("preset_name", presetName)
                            put("clock_style", clockStyle)
                            put("date_format", "EEE, MMM d")
                            put("show_weather_widget", false)
                            put("show_battery_widget", showBattery)
                            put("notification_style", notifStyle)
                            put("hide_sensitive_content", hideSensitive)
                            put("overlay_enabled", true)
                        })
                        val res = RustEngine.updateModules(updated, "lock_screen")
                        if (res.ok) {
                            modules = JSONObject(res.dataJson)
                            onRefresh()
                            // Optionally apply lock notification privacy via Shizuku if authorized
                            if (ShizukuManager.isAuthorized()) {
                                ShizukuManager.putAllowlistedSetting(
                                    "secure",
                                    "lock_screen_allow_private_notifications",
                                    if (hideSensitive) "0" else "1"
                                )
                            }
                            onMessage("Lock screen preset saved")
                        } else onMessage(res.error ?: "Save failed")
                    },
                    onReset = {
                        val res = RustEngine.resetModule("lock_screen")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Lock Screen reset") }
                        else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun StatusBarScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    var modules by remember { mutableStateOf(loadModules()) }
    val sb = modules.optJSONObject("status_bar") ?: JSONObject()

    var clockSeconds by remember { mutableStateOf(sb.optBoolean("clock_seconds", false)) }
    var preset by remember { mutableStateOf(sb.optString("preset", "minimal")) }
    var hideAlarm by remember { mutableStateOf(false) }
    var hideBluetooth by remember { mutableStateOf(false) }
    var hideWifi by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Status Bar Lab", "Shizuku icon_blacklist & appearance presets") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Icon Visibility Control", style = MaterialTheme.typography.titleMedium)
                    StatusBadge(if (ShizukuManager.isAuthorized()) "SUPPORTED_WITH_SHIZUKU" else "PERMISSION_REQUIRED")
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Clock Seconds")
                    Switch(checked = clockSeconds, onCheckedChange = { clockSeconds = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide Alarm Icon")
                    Switch(checked = hideAlarm, onCheckedChange = { hideAlarm = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide Bluetooth Icon")
                    Switch(checked = hideBluetooth, onCheckedChange = { hideBluetooth = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide Wi-Fi Icon")
                    Switch(checked = hideWifi, onCheckedChange = { hideWifi = it })
                }
                Text("Preset", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("minimal", "default", "compact_dark").forEach { p ->
                        FilterChip(selected = preset == p, onClick = { preset = p }, label = { Text(p, fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    onPreview = { onMessage("Status bar preset: $preset (clock seconds=$clockSeconds)") },
                    onApply = {
                        val hidden = mutableListOf<String>()
                        if (hideAlarm) hidden.add("alarm_clock")
                        if (hideBluetooth) hidden.add("bluetooth")
                        if (hideWifi) hidden.add("wifi")
                        val updated = JSONObject(modules.toString())
                        updated.put("status_bar", JSONObject().apply {
                            put("clock_seconds", clockSeconds)
                            put("clock_position", "left")
                            put("preset", preset)
                            put("tint_color", "#0B0F14")
                            put("hidden_icons", JSONArray(hidden))
                            put("overlay_simulation", false)
                        })
                        val res = RustEngine.updateModules(updated, "status_bar")
                        if (!res.ok) {
                            onMessage(res.error ?: "Failed to save config")
                            return@ModuleActionBar
                        }
                        modules = JSONObject(res.dataJson)
                        onRefresh()
                        if (ShizukuManager.isAuthorized()) {
                            val r1 = ShizukuManager.putAllowlistedSetting("secure", "clock_seconds", if (clockSeconds) "1" else "0")
                            val r2 = ShizukuManager.putAllowlistedSetting("secure", "icon_blacklist", hidden.joinToString(","))
                            if (r1.success && r2.success) onMessage("Applied status bar changes via Shizuku")
                            else onMessage("Saved locally; Shizuku apply error: ${r1.error ?: r2.error}")
                        } else {
                            onMessage("Saved preset locally (Shizuku required for system icon_blacklist)")
                        }
                    },
                    onReset = {
                        val res = RustEngine.resetModule("status_bar")
                        if (res.ok) {
                            modules = JSONObject(res.dataJson)
                            if (ShizukuManager.isAuthorized()) {
                                ShizukuManager.putAllowlistedSetting("secure", "clock_seconds", "0")
                                ShizukuManager.putAllowlistedSetting("secure", "icon_blacklist", "")
                            }
                            onRefresh()
                            onMessage("Status bar reset")
                        } else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun ControlCenterScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    var modules by remember { mutableStateOf(loadModules()) }
    val cc = modules.optJSONObject("control_center") ?: JSONObject()
    var blurPct by remember { mutableStateOf(cc.optInt("background_blur_percent", 65).toFloat()) }
    var animPreset by remember { mutableStateOf(cc.optString("animation_preset", "smooth_slide")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Control Center Lab", "Independent custom control panel with real media & settings actions") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Independent Control Panel", style = MaterialTheme.typography.titleMedium)
                    StatusBadge(if (Settings.canDrawOverlays(ctx)) "SUPPORTED_WITH_OVERLAY" else "PERMISSION_REQUIRED")
                }
                Spacer(Modifier.height(8.dp))
                Text("Background Opacity / Blur: ${blurPct.toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = blurPct, onValueChange = { blurPct = it }, valueRange = 20f..100f)
                Text("Animation Preset", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("smooth_slide", "fade", "snap").forEach { a ->
                        FilterChip(selected = animPreset == a, onClick = { animPreset = a }, label = { Text(a, fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    previewLabel = "Open Panel",
                    onPreview = {
                        if (Settings.canDrawOverlays(ctx)) {
                            ControlCenterOverlayService.launch(ctx)
                            onMessage("Opened floating RTE Control Center")
                        } else {
                            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                            onMessage("Grant overlay permission to launch floating panel")
                        }
                    },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        val ccObj = updated.optJSONObject("control_center") ?: JSONObject()
                        ccObj.put("enabled", true)
                        ccObj.put("background_blur_percent", blurPct.toInt())
                        ccObj.put("animation_preset", animPreset)
                        updated.put("control_center", ccObj)
                        val res = RustEngine.updateModules(updated, "control_center")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Control Center saved") }
                        else onMessage(res.error ?: "Save failed")
                    },
                    onReset = {
                        val res = RustEngine.resetModule("control_center")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Control Center reset") }
                        else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

internal fun loadModules(): JSONObject {
    val res = RustEngine.getModules()
    return if (res.ok && res.dataJson.isNotBlank()) JSONObject(res.dataJson) else JSONObject()
}
