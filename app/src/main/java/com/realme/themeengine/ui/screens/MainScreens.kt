package com.realme.themeengine.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realme.themeengine.bridge.DeviceProbe
import com.realme.themeengine.bridge.RustEngine
import com.realme.themeengine.bridge.ShizukuManager
import com.realme.themeengine.ui.components.*
import com.realme.themeengine.ui.navigation.RteDestination
import com.realme.themeengine.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun HomeScreen(
    dashboardJson: JSONObject?,
    onNavigate: (RteDestination) -> Unit,
    onRefresh: () -> Unit,
    onMessage: (String) -> Unit
) {
    val activeTheme = dashboardJson?.optJSONObject("active_theme")
    val compat = dashboardJson?.optJSONObject("compatibility")
    val shizukuReady = dashboardJson?.optBoolean("shizuku_ready", false) ?: false
    val activeModules = dashboardJson?.optJSONArray("active_modules")
    val recentOps = dashboardJson?.optJSONArray("recent_operations")
    val features = compat?.optJSONArray("features")

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Realme Theme Engine",
                subtitle = "Rust Core v${dashboardJson?.optString("engine_version", "1.0.0")} • RMX5313 / Android 16"
            )
        }

        // Current Theme Card
        item {
            val palette = activeTheme?.optJSONObject("palette")
            RteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Theme", style = MaterialTheme.typography.bodySmall)
                        Text(
                            activeTheme?.optString("name", "Obsidian Emerald") ?: "Obsidian Emerald",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            activeTheme?.optString("description", "") ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("primary", "secondary", "accent").forEach { key ->
                            val c = parseHexColor(palette?.optString(key, "#4ADE80") ?: "#4ADE80")
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onNavigate(RteDestination.THEMES) },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Manage Themes") }
                    OutlinedButton(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Re-probe") }
                }
            }
        }

        // Shizuku & Device Compatibility Summary
        item {
            RteCard {
                Text("System Status", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                InfoRow(
                    "Shizuku",
                    if (shizukuReady) "Authorized" else "Not Authorized",
                    if (shizukuReady) RtePrimary else RteWarning
                )
                InfoRow(
                    "Target Profile",
                    compat?.optString("target_profile", "Probing...") ?: "Probing..."
                )
                InfoRow(
                    "Display Panel",
                    if (compat?.optBoolean("display_is_likely_lcd", true) == true)
                        "LCD (No True AOD)" else "OLED/AMOLED",
                    RteSecondary
                )
                InfoRow(
                    "Active Modules",
                    "${activeModules?.length() ?: 0} enabled"
                )
                InfoRow(
                    "Plugins Enabled",
                    "${dashboardJson?.optInt("enabled_plugin_count", 0) ?: 0} / ${dashboardJson?.optInt("plugin_count", 0) ?: 0}"
                )
                InfoRow(
                    "Backups Stored",
                    "${dashboardJson?.optInt("backup_count", 0) ?: 0}"
                )
                if (!shizukuReady) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val ok = ShizukuManager.requestAuthorization()
                            if (ok) onMessage("Requested Shizuku authorization")
                            else onMessage(ShizukuManager.lastError ?: "Shizuku unavailable")
                            onRefresh()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Request Shizuku Authorization") }
                }
            }
        }

        // Quick Module Grid
        item {
            RteCard {
                Text("Customization Modules", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val quick = listOf(
                    RteDestination.AOD, RteDestination.LOCK_SCREEN,
                    RteDestination.ICONS, RteDestination.FONTS,
                    RteDestination.STATUS_BAR, RteDestination.CONTROL_CENTER,
                    RteDestination.NOTIFICATIONS, RteDestination.ANIMATIONS,
                    RteDestination.WALLPAPERS, RteDestination.PLUGINS
                )
                quick.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { dest ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RteSurfaceElevated)
                                    .clickable { onNavigate(dest) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(dest.icon, contentDescription = dest.label, tint = RtePrimary, modifier = Modifier.size(18.dp))
                                Text(dest.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Available Features Snapshot
        if (features != null && features.length() > 0) {
            item {
                RteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Compatibility Highlights", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onNavigate(RteDestination.DEVICE) }) {
                            Text("View All", fontSize = 12.sp)
                        }
                    }
                    val count = minOf(features.length(), 5)
                    for (i in 0 until count) {
                        val f = features.getJSONObject(i)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(f.optString("name"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            StatusBadge(f.optString("status", "UNKNOWN"))
                        }
                    }
                }
            }
        }

        // Recent Operations
        item {
            RteCard {
                Text("Recent Operations", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                if (recentOps == null || recentOps.length() == 0) {
                    Text("No operations logged yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    val count = minOf(recentOps.length(), 6)
                    for (i in 0 until count) {
                        val op = recentOps.getJSONObject(i)
                        val ok = op.optBoolean("success", true)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${op.optString("module")} • ${op.optString("action")}", style = MaterialTheme.typography.labelMedium)
                                Text(op.optString("message"), style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                if (ok) "OK" else "ERR",
                                color = if (ok) RtePrimary else RteDanger,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun ThemesScreen(
    onRefresh: () -> Unit,
    onMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var themes by remember { mutableStateOf(loadThemes()) }
    var activeId by remember { mutableStateOf(RustEngine.dashboard().let { if (it.ok) JSONObject(it.dataJson).optJSONObject("active_theme")?.optString("id") ?: "" else "" }) }
    var newName by remember { mutableStateOf("") }
    var newPrimary by remember { mutableStateOf("#4ADE80") }
    var importText by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }

    fun reload() {
        themes = loadThemes()
        val d = RustEngine.dashboard()
        if (d.ok) {
            activeId = JSONObject(d.dataJson).optJSONObject("active_theme")?.optString("id") ?: ""
        }
        onRefresh()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Theme Studio", "Create, edit, duplicate, import/export & apply profiles")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showCreate = !showCreate }, shape = RoundedCornerShape(12.dp)) {
                    Text(if (showCreate) "Hide Creator" else "New Theme")
                }
                OutlinedButton(onClick = { showImport = !showImport }, shape = RoundedCornerShape(12.dp)) {
                    Text("Import JSON")
                }
            }
        }

        if (showCreate) {
            item {
                RteCard {
                    Text("Create Custom Theme", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Theme Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPrimary,
                        onValueChange = { newPrimary = it },
                        label = { Text("Primary Hex (#4ADE80)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val palette = JSONObject().apply {
                                put("primary", newPrimary.trim())
                                put("secondary", "#22D3EE")
                                put("accent", "#A78BFA")
                                put("background", "#0B0F14")
                                put("surface", "#151B23")
                                put("text_primary", "#F0F6FC")
                                put("text_secondary", "#8B949E")
                            }
                            val res = RustEngine.createTheme(newName.trim(), "Custom RTE profile", palette)
                            if (res.ok) {
                                newName = ""
                                showCreate = false
                                reload()
                                onMessage("Theme created")
                            } else {
                                onMessage(res.error ?: "Failed to create theme")
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Save Theme") }
                }
            }
        }

        if (showImport) {
            item {
                RteCard {
                    Text("Import Theme Package", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        label = { Text("Paste RTE theme JSON package") },
                        modifier = Modifier.fillMaxWidth().height(120.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val res = RustEngine.importTheme(importText)
                            if (res.ok) {
                                importText = ""
                                showImport = false
                                reload()
                                onMessage("Theme imported & verified (SHA-256)")
                            } else onMessage(res.error ?: "Import failed")
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Verify & Import") }
                }
            }
        }

        items(themes) { theme ->
            val id = theme.optString("id")
            val isActive = id == activeId
            val palette = theme.optJSONObject("palette")
            RteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(theme.optString("name"), style = MaterialTheme.typography.titleMedium)
                        Text(theme.optString("description"), style = MaterialTheme.typography.bodySmall)
                    }
                    if (isActive) StatusBadge("SUPPORTED")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("primary", "secondary", "accent", "background", "surface").forEach { key ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(parseHexColor(palette?.optString(key, "#4ADE80") ?: "#4ADE80"))
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val res = RustEngine.applyTheme(id)
                            if (res.ok) { reload(); onMessage("Applied '${theme.optString("name")}'") }
                            else onMessage(res.error ?: "Apply failed")
                        },
                        enabled = !isActive,
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(if (isActive) "Active" else "Apply", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            val res = RustEngine.duplicateTheme(id)
                            if (res.ok) { reload(); onMessage("Duplicated theme") }
                            else onMessage(res.error ?: "Duplicate failed")
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Duplicate", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            val res = RustEngine.exportTheme(id)
                            if (res.ok) {
                                clipboard.setText(AnnotatedString(res.dataJson))
                                onMessage("Exported SHA-256 package to clipboard")
                            } else onMessage(res.error ?: "Export failed")
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Export", fontSize = 12.sp) }
                    if (!isActive) {
                        TextButton(onClick = {
                            val res = RustEngine.deleteTheme(id)
                            if (res.ok) { reload(); onMessage("Theme deleted") }
                            else onMessage(res.error ?: "Delete failed")
                        }) { Text("Delete", color = RteDanger, fontSize = 12.sp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun DeviceScreen(
    onRefresh: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    var probe by remember { mutableStateOf(DeviceProbe.probe(ctx)) }
    var report by remember {
        mutableStateOf(
            RustEngine.updateDeviceInfo(probe).let { if (it.ok) JSONObject(it.dataJson) else null }
        )
    }

    fun reprobe() {
        probe = DeviceProbe.probe(ctx)
        val res = RustEngine.updateDeviceInfo(probe)
        if (res.ok) {
            report = JSONObject(res.dataJson)
            onRefresh()
            onMessage("Device compatibility re-evaluated")
        } else {
            onMessage(res.error ?: "Probe failed")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Device Compatibility", "Live Android API probe & honest feature classification")
            Button(onClick = { reprobe() }, shape = RoundedCornerShape(12.dp)) {
                Text("Refresh Device Probe")
            }
        }
        item {
            RteCard {
                Text("Hardware & OS", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                InfoRow("Manufacturer / Model", "${probe.optString("manufacturer")} ${probe.optString("model")}")
                InfoRow("Android / SDK", "${probe.optString("android_version")} (API ${probe.optInt("sdk_int")})")
                InfoRow("realme UI", probe.optString("realme_ui_version"))
                InfoRow("CPU ABI", probe.optString("cpu_abi"))
                InfoRow("Display", "${probe.optInt("screen_width_px")}x${probe.optInt("screen_height_px")} @ ${"%.0f".format(probe.optDouble("refresh_rate_hz"))}Hz")
                InfoRow("Panel Tech", probe.optString("display_technology"), RteSecondary)
                InfoRow("RAM (Avail / Total)", "${probe.optLong("available_ram_mb")} / ${probe.optLong("total_ram_mb")} MB")
                InfoRow("Storage (Avail / Total)", "${probe.optLong("available_storage_mb")} / ${probe.optLong("total_storage_mb")} MB")
                InfoRow("Overlay Permission", if (probe.optBoolean("overlay_permission")) "Granted" else "Missing")
                InfoRow("Notifications", if (probe.optBoolean("notification_permission")) "Granted" else "Missing")
                InfoRow("Write Settings", if (probe.optBoolean("write_settings_permission")) "Granted" else "Missing")
            }
        }
        item {
            val shizuku = probe.optJSONObject("shizuku")
            RteCard {
                Text("Shizuku Bridge", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                InfoRow("Installed", if (shizuku?.optBoolean("installed") == true) "Yes" else "No")
                InfoRow("Service Running", if (shizuku?.optBoolean("running") == true) "Yes" else "No")
                InfoRow("Authorized", if (shizuku?.optBoolean("authorized") == true) "Yes" else "No")
                InfoRow("UID", "${shizuku?.optInt("uid", -1) ?: -1}")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val ok = ShizukuManager.requestAuthorization()
                            onMessage(if (ok) "Authorization dialog requested" else (ShizukuManager.lastError ?: "Unavailable"))
                            reprobe()
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Authorize Shizuku", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            ctx.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                            )
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Overlay Perm", fontSize = 12.sp) }
                }
            }
        }
        val features = report?.optJSONArray("features")
        if (features != null) {
            item { Text("Feature Matrix", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
            items(features.length()) { idx ->
                val f = features.getJSONObject(idx)
                RteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(f.optString("name"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusBadge(f.optString("status"))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(f.optString("reason"), style = MaterialTheme.typography.bodySmall)
                    val fb = f.optString("fallback")
                    if (fb.isNotBlank() && fb != "null") {
                        Spacer(Modifier.height(4.dp))
                        Text("Fallback: $fb", style = MaterialTheme.typography.bodySmall, color = RteSecondary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SettingsScreen(
    onRefresh: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    var backups by remember { mutableStateOf(loadBackups()) }
    var backupLabel by remember { mutableStateOf("") }

    fun reload() {
        backups = loadBackups()
        onRefresh()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Settings & Backup", "Atomic backups, SHA-256 verification, rollback & diagnostics")
        }
        item {
            RteCard {
                Text("Create Manual Backup", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = backupLabel,
                    onValueChange = { backupLabel = it },
                    label = { Text("Backup Label (e.g. Before tweaks)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val settingsSnap = ShizukuManager.snapshotAllowlistedSettings(ctx)
                        val lbl = backupLabel.trim().ifBlank { "Manual Backup" }
                        val res = RustEngine.createBackup(lbl, settingsSnap)
                        if (res.ok) {
                            backupLabel = ""
                            reload()
                            onMessage("Backup '$lbl' created with SHA-256 checksum")
                        } else onMessage(res.error ?: "Backup failed")
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Create Snapshot") }
            }
        }
        item {
            Text("Saved Snapshots (${backups.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (backups.isEmpty()) {
            item {
                RteCard {
                    Text("No backups yet. Automatic pre-change backups are also created whenever you apply a theme or module config.", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            items(backups) { b ->
                RteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.optString("label"), style = MaterialTheme.typography.titleMedium)
                            Text("Reason: ${b.optString("reason")}", style = MaterialTheme.typography.bodySmall)
                            Text("SHA-256: ${b.optString("sha256").take(16)}…", style = MaterialTheme.typography.bodySmall, color = RteSecondary)
                        }
                        Button(
                            onClick = {
                                val res = RustEngine.restoreBackup(b.optString("id"))
                                if (res.ok) {
                                    reload()
                                    onMessage("Restored backup '${b.optString("label")}'")
                                } else onMessage(res.error ?: "Restore failed")
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Restore", fontSize = 12.sp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

private fun loadThemes(): List<JSONObject> {
    val res = RustEngine.listThemes()
    if (!res.ok || res.dataJson.isBlank()) return emptyList()
    val arr = JSONArray(res.dataJson)
    return (0 until arr.length()).map { arr.getJSONObject(it) }
}

private fun loadBackups(): List<JSONObject> {
    val res = RustEngine.listBackups()
    if (!res.ok || res.dataJson.isBlank()) return emptyList()
    val arr = JSONArray(res.dataJson)
    return (0 until arr.length()).map { arr.getJSONObject(it) }
}
