package com.deckfusion.app.ui.utils

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

fun getIconByName(name: String): ImageVector {
    return when (name.lowercase()) {
        "rocket" -> Icons.Filled.RocketLaunch
        "web" -> Icons.Filled.Language
        "computer" -> Icons.Filled.Computer
        "game" -> Icons.Filled.VideogameAsset
        "music" -> Icons.Filled.MusicNote
        "tv" -> Icons.Filled.Tv
        "folder" -> Icons.Filled.Folder
        "settings" -> Icons.Filled.Settings
        "chat" -> Icons.Filled.Chat
        "record" -> Icons.Filled.RadioButtonChecked
        "volume" -> Icons.Filled.VolumeUp
        "power" -> Icons.Filled.PowerSettingsNew
        "brightness" -> Icons.Filled.BrightnessHigh
        "keyboard" -> Icons.Filled.Keyboard
        "dashboard" -> Icons.Filled.Dashboard
        "apps" -> Icons.Filled.Apps
        "mouse" -> Icons.Filled.Mouse
        "calc" -> Icons.Filled.Calculate
        "taskmgr" -> Icons.Filled.Terminal
        "chrome" -> Icons.Filled.Language
        "code" -> Icons.Filled.Code
        "steam" -> Icons.Filled.VideogameAsset
        "discord" -> Icons.Filled.Chat
        else -> Icons.Filled.CheckBoxOutlineBlank
    }
}

val iconPresets = listOf(
    "rocket", "web", "computer", "game", "music", "tv", "folder", "settings", 
    "chat", "record", "volume", "power", "brightness", "keyboard", "dashboard", 
    "apps", "mouse", "calc", "code"
)
