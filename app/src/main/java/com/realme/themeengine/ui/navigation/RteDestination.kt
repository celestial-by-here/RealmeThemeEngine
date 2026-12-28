package com.realme.themeengine.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class RteDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Outlined.Dashboard),
    THEMES("themes", "Themes", Icons.Outlined.Palette),
    AOD("aod", "AOD", Icons.Outlined.AccessTime),
    LOCK_SCREEN("lock_screen", "Lock Screen", Icons.Outlined.Lock),
    ICONS("icons", "Icons", Icons.Outlined.Apps),
    FONTS("fonts", "Fonts", Icons.Outlined.TextFields),
    STATUS_BAR("status_bar", "Status Bar", Icons.Outlined.SignalCellularAlt),
    CONTROL_CENTER("control_center", "Control Center", Icons.Outlined.Tune),
    NOTIFICATIONS("notifications", "Notifications", Icons.Outlined.Notifications),
    ANIMATIONS("animations", "Animations", Icons.Outlined.Speed),
    WALLPAPERS("wallpapers", "Wallpapers", Icons.Outlined.Wallpaper),
    PLUGINS("plugins", "Plugins", Icons.Outlined.Extension),
    DEVICE("device", "Device", Icons.Outlined.PhoneAndroid),
    SETTINGS("settings", "Settings", Icons.Outlined.Settings)
}
