package com.realme.themeengine.ui.screens

import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realme.themeengine.bridge.RustEngine
import com.realme.themeengine.bridge.ShizukuManager
import com.realme.themeengine.ui.components.*
import com.realme.themeengine.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Composable
fun IconsScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    var modules by remember { mutableStateOf(loadModules()) }
    val ic = modules.optJSONObject("icons") ?: JSONObject()
    var packName by remember { mutableStateOf(ic.optString("pack_name", "RTE Adaptive Default")) }
    var shape by remember { mutableStateOf(ic.optString("shape", "squircle")) }
    var monochrome by remember { mutableStateOf(ic.optBoolean("adaptive_monochrome", false)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Icon Engine", "Icon pack profiles, adaptive shapes • PNG / WebP / SVG") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Global Launcher Injection", style = MaterialTheme.typography.titleMedium)
                    StatusBadge("FIRMWARE_RESTRICTED")
                }
                Spacer(Modifier.height(4.dp))
                Text("realme UI restricts silent third-party icon replacement. Profiles & mappings are saved for compatible launchers and export.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = packName, onValueChange = { packName = it }, label = { Text("Icon Pack Profile") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Adaptive Shape", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("squircle", "circle", "rounded_square", "teardrop").forEach { s ->
                        FilterChip(selected = shape == s, onClick = { shape = s }, label = { Text(s, fontSize = 11.sp) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Adaptive Monochrome")
                    Switch(checked = monochrome, onCheckedChange = { monochrome = it })
                }
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    onPreview = { onMessage("Icon profile preview: $packName ($shape)") },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        updated.put("icons", JSONObject().apply {
                            put("pack_name", packName)
                            put("shape", shape)
                            put("scale", 1.0)
                            put("supported_formats", JSONArray(listOf("png", "webp", "svg")))
                            put("adaptive_monochrome", monochrome)
                            put("custom_mappings", JSONArray())
                        })
                        val res = RustEngine.updateModules(updated, "icons")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Icon profile saved") }
                        else onMessage(res.error ?: "Save failed")
                    },
                    onReset = {
                        val res = RustEngine.resetModule("icons")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Icons reset") }
                        else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun FontsScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    var modules by remember { mutableStateOf(loadModules()) }
    val ft = modules.optJSONObject("fonts") ?: JSONObject()
    var fontScale by remember { mutableStateOf(ft.optDouble("scale", 1.0).toFloat()) }
    var activeName by remember { mutableStateOf(ft.optString("active_font_name", "System Sans")) }
    var previewText by remember { mutableStateOf(ft.optString("preview_text", "Realme Theme Engine — 09:41 AM")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Font Engine", "TTF/OTF metadata, preview & font scale profiles") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("System Partition Font Replace", style = MaterialTheme.typography.titleMedium)
                    StatusBadge("FIRMWARE_RESTRICTED")
                }
                Spacer(Modifier.height(4.dp))
                Text("Replacing /system/fonts requires root. RTE supports profile previews and safe font_scale adjustment via Shizuku.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Text(previewText, fontSize = (18f * fontScale).sp, color = RteTextPrimary)
                Spacer(Modifier.height(10.dp))
                Text("Font Scale: ${"%.2f".format(fontScale)}x", style = MaterialTheme.typography.bodySmall)
                Slider(value = fontScale, onValueChange = { fontScale = it }, valueRange = 0.8f..1.4f)
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    onPreview = { onMessage("Font preview updated (${"%.2f".format(fontScale)}x)") },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        updated.put("fonts", JSONObject().apply {
                            put("active_font_name", activeName)
                            put("font_format", "system")
                            put("scale", fontScale.toDouble())
                            put("preview_text", previewText)
                            put("installed_profiles", JSONArray())
                        })
                        val res = RustEngine.updateModules(updated, "fonts")
                        if (!res.ok) { onMessage(res.error ?: "Save failed"); return@ModuleActionBar }
                        modules = JSONObject(res.dataJson)
                        onRefresh()
                        if (ShizukuManager.isAuthorized()) {
                            val r = ShizukuManager.putAllowlistedSetting("system", "font_scale", "%.2f".format(Locale.US, fontScale))
                            onMessage(if (r.success) "Applied font_scale via Shizuku" else "Saved locally; Shizuku error: ${r.error}")
                        } else onMessage("Font profile saved (Shizuku required for global font_scale)")
                    },
                    onReset = {
                        fontScale = 1.0f
                        val res = RustEngine.resetModule("fonts")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Fonts reset") }
                        else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun NotificationsScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    var modules by remember { mutableStateOf(loadModules()) }
    val nt = modules.optJSONObject("notifications") ?: JSONObject()
    var headsUp by remember { mutableStateOf(nt.optBoolean("heads_up_enabled", true)) }
    var privacyMask by remember { mutableStateOf(nt.optBoolean("privacy_mask_on_lock", true)) }
    var grouping by remember { mutableStateOf(nt.optBoolean("grouping_enabled", true)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Notification Studio", "Profiles, heads-up control, grouping & privacy") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Heads-up Notifications")
                    Switch(checked = headsUp, onCheckedChange = { headsUp = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Lock Screen Privacy Mask")
                    Switch(checked = privacyMask, onCheckedChange = { privacyMask = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Smart Grouping")
                    Switch(checked = grouping, onCheckedChange = { grouping = it })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) },
                    shape = RoundedCornerShape(10.dp)
                ) { Text("System Notification Settings", fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    onPreview = { onMessage("Notification profile: headsUp=$headsUp, privacy=$privacyMask") },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        updated.put("notifications", JSONObject().apply {
                            put("profile_name", "Focused Dark")
                            put("appearance_style", "modern_dark")
                            put("heads_up_enabled", headsUp)
                            put("grouping_enabled", grouping)
                            put("history_enabled", false)
                            put("privacy_mask_on_lock", privacyMask)
                        })
                        val res = RustEngine.updateModules(updated, "notifications")
                        if (!res.ok) { onMessage(res.error ?: "Save failed"); return@ModuleActionBar }
                        modules = JSONObject(res.dataJson)
                        onRefresh()
                        if (ShizukuManager.isAuthorized()) {
                            ShizukuManager.putAllowlistedSetting("global", "heads_up_notifications_enabled", if (headsUp) "1" else "0")
                            ShizukuManager.putAllowlistedSetting("secure", "lock_screen_allow_private_notifications", if (privacyMask) "0" else "1")
                            onMessage("Notification settings applied via Shizuku")
                        } else onMessage("Notification profile saved locally")
                    },
                    onReset = {
                        val res = RustEngine.resetModule("notifications")
                        if (res.ok) { modules = JSONObject(res.dataJson); onRefresh(); onMessage("Notifications reset") }
                        else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun AnimationsScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    var modules by remember { mutableStateOf(loadModules()) }
    val anim = modules.optJSONObject("animations") ?: JSONObject()
    var windowScale by remember { mutableStateOf(anim.optDouble("window_scale", 1.0).toFloat()) }
    var transitionScale by remember { mutableStateOf(anim.optDouble("transition_scale", 1.0).toFloat()) }
    var animatorScale by remember { mutableStateOf(anim.optDouble("animator_scale", 1.0).toFloat()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Animation Studio", "Real system animation scale tuning via Shizuku allowlist") }
        item {
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("System Animation Scales", style = MaterialTheme.typography.titleMedium)
                    StatusBadge(if (ShizukuManager.isAuthorized()) "SUPPORTED_WITH_SHIZUKU" else "PERMISSION_REQUIRED")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Snappy" to 0.5f, "Normal" to 1.0f, "Slow" to 1.5f, "Off" to 0.0f).forEach { (label, v) ->
                        FilterChip(
                            selected = windowScale == v && transitionScale == v && animatorScale == v,
                            onClick = { windowScale = v; transitionScale = v; animatorScale = v },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Window Scale: ${"%.1f".format(windowScale)}x", style = MaterialTheme.typography.bodySmall)
                Slider(value = windowScale, onValueChange = { windowScale = it }, valueRange = 0f..3f)
                Text("Transition Scale: ${"%.1f".format(transitionScale)}x", style = MaterialTheme.typography.bodySmall)
                Slider(value = transitionScale, onValueChange = { transitionScale = it }, valueRange = 0f..3f)
                Text("Animator Scale: ${"%.1f".format(animatorScale)}x", style = MaterialTheme.typography.bodySmall)
                Slider(value = animatorScale, onValueChange = { animatorScale = it }, valueRange = 0f..3f)
                Spacer(Modifier.height(8.dp))
                ModuleActionBar(
                    onPreview = { onMessage("Preset: W=${"%.1f".format(windowScale)} T=${"%.1f".format(transitionScale)} A=${"%.1f".format(animatorScale)}") },
                    onApply = {
                        val updated = JSONObject(modules.toString())
                        updated.put("animations", JSONObject().apply {
                            put("preset_name", "custom")
                            put("window_scale", windowScale.toDouble())
                            put("transition_scale", transitionScale.toDouble())
                            put("animator_scale", animatorScale.toDouble())
                            put("motion_intensity", 0.7)
                            put("wallpaper_parallax", true)
                        })
                        val res = RustEngine.updateModules(updated, "animations")
                        if (!res.ok) { onMessage(res.error ?: "Validation failed"); return@ModuleActionBar }
                        modules = JSONObject(res.dataJson)
                        onRefresh()
                        if (ShizukuManager.isAuthorized()) {
                            val r1 = ShizukuManager.putAllowlistedSetting("global", "window_animation_scale", "%.1f".format(Locale.US, windowScale))
                            val r2 = ShizukuManager.putAllowlistedSetting("global", "transition_animation_scale", "%.1f".format(Locale.US, transitionScale))
                            val r3 = ShizukuManager.putAllowlistedSetting("global", "animator_duration_scale", "%.1f".format(Locale.US, animatorScale))
                            if (r1.success && r2.success && r3.success) onMessage("Applied system animation scales via Shizuku")
                            else onMessage("Saved locally; Shizuku error: ${r1.error ?: r2.error ?: r3.error}")
                        } else onMessage("Saved animation profile locally (Authorize Shizuku to apply system-wide)")
                    },
                    onReset = {
                        windowScale = 1.0f; transitionScale = 1.0f; animatorScale = 1.0f
                        val res = RustEngine.resetModule("animations")
                        if (res.ok) {
                            modules = JSONObject(res.dataJson)
                            if (ShizukuManager.isAuthorized()) {
                                ShizukuManager.putAllowlistedSetting("global", "window_animation_scale", "1.0")
                                ShizukuManager.putAllowlistedSetting("global", "transition_animation_scale", "1.0")
                                ShizukuManager.putAllowlistedSetting("global", "animator_duration_scale", "1.0")
                            }
                            onRefresh()
                            onMessage("Animation scales reset to 1.0x")
                        } else onMessage(res.error ?: "Reset failed")
                    }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun WallpapersScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    val presets = listOf(
        Triple("Obsidian Emerald", 0xFF0B0F14.toInt(), 0xFF14532D.toInt()),
        Triple("Cyber Cobalt", 0xFF070B14.toInt(), 0xFF0C4A6E.toInt()),
        Triple("Amber Dusk", 0xFF12100E.toInt(), 0xFF78350F.toInt()),
        Triple("Deep Violet", 0xFF0D0A14.toInt(), 0xFF4C1D95.toInt())
    )

    fun applyGradientWallpaper(c1: Int, c2: Int, flag: Int, label: String) {
        try {
            val bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint().apply {
                shader = LinearGradient(0f, 0f, 1080f, 2400f, c1, c2, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, 1080f, 2400f, paint)
            val wm = WallpaperManager.getInstance(ctx)
            wm.setBitmap(bmp, null, true, flag)
            bmp.recycle()
            RustEngine.recordOp("wallpapers", "apply", true, "Applied gradient wallpaper '$label'")
            onRefresh()
            onMessage("Applied '$label' wallpaper")
        } catch (e: Exception) {
            RustEngine.recordOp("wallpapers", "apply", false, e.message ?: "Error")
            onMessage("Wallpaper failed: ${e.message}")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Wallpaper Engine", "Static gradient wallpapers via official WallpaperManager API") }
        items(presets) { (name, c1, c2) ->
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    StatusBadge("SUPPORTED")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { applyGradientWallpaper(c1, c2, WallpaperManager.FLAG_SYSTEM, name) },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Home", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { applyGradientWallpaper(c1, c2, WallpaperManager.FLAG_LOCK, name) },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Lock", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { applyGradientWallpaper(c1, c2, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK, name) },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Both", fontSize = 12.sp) }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun PluginsScreen(onRefresh: () -> Unit, onMessage: (String) -> Unit) {
    var plugins by remember { mutableStateOf(loadPlugins()) }
    fun reload() { plugins = loadPlugins(); onRefresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Plugin Manager", "Declarative JSON manifests • SHA-256 verified • Zero native code exec")
        }
        items(plugins) { p ->
            val manifest = p.optJSONObject("manifest") ?: JSONObject()
            val id = manifest.optString("id")
            val enabled = p.optBoolean("enabled", false)
            RteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(manifest.optString("name"), style = MaterialTheme.typography.titleMedium)
                        Text("v${manifest.optString("version")} • ${manifest.optString("author")}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { want ->
                            val res = RustEngine.togglePlugin(id, want)
                            if (res.ok) { reload(); onMessage("${if (want) "Enabled" else "Disabled"} ${manifest.optString("name")}") }
                            else onMessage(res.error ?: "Failed")
                        }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(manifest.optString("description"), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(if (p.optBoolean("integrity_verified")) "SUPPORTED" else "UNKNOWN")
                    TextButton(onClick = {
                        val res = RustEngine.uninstallPlugin(id)
                        if (res.ok) { reload(); onMessage("Uninstalled plugin") }
                        else onMessage(res.error ?: "Uninstall failed")
                    }) { Text("Uninstall", color = RteDanger, fontSize = 12.sp) }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

private fun loadPlugins(): List<JSONObject> {
    val res = RustEngine.listPlugins()
    if (!res.ok || res.dataJson.isBlank()) return emptyList()
    val arr = JSONArray(res.dataJson)
    return (0 until arr.length()).map { arr.getJSONObject(it) }
}
