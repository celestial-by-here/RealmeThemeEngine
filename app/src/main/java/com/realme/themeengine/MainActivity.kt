package com.realme.themeengine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.realme.themeengine.bridge.DeviceProbe
import com.realme.themeengine.bridge.RustEngine
import com.realme.themeengine.bridge.ShizukuManager
import com.realme.themeengine.ui.navigation.RteDestination
import com.realme.themeengine.ui.screens.*
import com.realme.themeengine.ui.theme.*
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RustEngine.init(filesDir.absolutePath)
        setContent {
            RteApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RteApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    var current by remember { mutableStateOf(RteDestination.HOME) }
    var dashboard by remember { mutableStateOf(loadDashboard(ctx)) }

    fun refresh() {
        dashboard = loadDashboard(ctx)
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    DisposableEffect(Unit) {
        ShizukuManager.registerListeners {
            refresh()
        }
        onDispose {
            ShizukuManager.unregisterListeners()
        }
    }

    val primaryHex = dashboard
        ?.optJSONObject("active_theme")
        ?.optJSONObject("palette")
        ?.optString("primary", "#4ADE80")
        ?: "#4ADE80"

    RteTheme(primaryColor = parseHexColor(primaryHex)) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = RteSurface,
                    drawerContentColor = RteTextPrimary
                ) {
                    Text(
                        "Realme Theme Engine",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    )
                    HorizontalDivider(color = RteBorder)
                    RteDestination.entries.forEach { dest ->
                        NavigationDrawerItem(
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) },
                            selected = current == dest,
                            onClick = {
                                current = dest
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = RteSurfaceElevated,
                                selectedIconColor = parseHexColor(primaryHex),
                                selectedTextColor = RteTextPrimary,
                                unselectedIconColor = RteTextSecondary,
                                unselectedTextColor = RteTextSecondary
                            )
                        )
                    }
                }
            }
        ) {
            Scaffold(
                containerColor = RteBg,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = { Text(current.label, color = RteTextPrimary) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = RteTextPrimary)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = RteBg)
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = RteSurface) {
                        listOf(
                            RteDestination.HOME,
                            RteDestination.THEMES,
                            RteDestination.AOD,
                            RteDestination.DEVICE,
                            RteDestination.SETTINGS
                        ).forEach { dest ->
                            NavigationBarItem(
                                selected = current == dest,
                                onClick = { current = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = parseHexColor(primaryHex),
                                    selectedTextColor = RteTextPrimary,
                                    unselectedIconColor = RteTextSecondary,
                                    unselectedTextColor = RteTextSecondary,
                                    indicatorColor = RteSurfaceElevated
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    when (current) {
                        RteDestination.HOME -> HomeScreen(dashboard, { current = it }, ::refresh, ::showMessage)
                        RteDestination.THEMES -> ThemesScreen(::refresh, ::showMessage)
                        RteDestination.AOD -> AodScreen(::refresh, ::showMessage)
                        RteDestination.LOCK_SCREEN -> LockScreenScreen(::refresh, ::showMessage)
                        RteDestination.ICONS -> IconsScreen(::refresh, ::showMessage)
                        RteDestination.FONTS -> FontsScreen(::refresh, ::showMessage)
                        RteDestination.STATUS_BAR -> StatusBarScreen(::refresh, ::showMessage)
                        RteDestination.CONTROL_CENTER -> ControlCenterScreen(::refresh, ::showMessage)
                        RteDestination.NOTIFICATIONS -> NotificationsScreen(::refresh, ::showMessage)
                        RteDestination.ANIMATIONS -> AnimationsScreen(::refresh, ::showMessage)
                        RteDestination.WALLPAPERS -> WallpapersScreen(::refresh, ::showMessage)
                        RteDestination.PLUGINS -> PluginsScreen(::refresh, ::showMessage)
                        RteDestination.DEVICE -> DeviceScreen(::refresh, ::showMessage)
                        RteDestination.SETTINGS -> SettingsScreen(::refresh, ::showMessage)
                    }
                }
            }
        }
    }
}

private fun loadDashboard(ctx: android.content.Context): JSONObject? {
    val probe = DeviceProbe.probe(ctx)
    RustEngine.updateDeviceInfo(probe)
    val res = RustEngine.dashboard()
    return if (res.ok && res.dataJson.isNotBlank()) JSONObject(res.dataJson) else null
}
