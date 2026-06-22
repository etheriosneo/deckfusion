package com.deckfusion.app.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckfusion.app.network.ActionPayload
import com.deckfusion.app.network.NetworkManager
import com.deckfusion.app.ui.theme.LocalDeckColors
import com.deckfusion.app.ui.utils.getIconByName
import com.deckfusion.app.ui.utils.iconPresets
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SavedButton(
    val id: Int,
    val label: String,
    val actionType: String, // KEY_PRESS, SET_VOLUME, SET_BRIGHTNESS, PROJECT_DISPLAY, LAUNCH_APP, POWER_COMMAND, NONE
    val param: String,
    val colorHex: String,
    val icon: String
)

@Composable
fun MacroGrid(networkManager: NetworkManager, gridRows: Int, gridCols: Int) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LocalDeckColors.current
    
    val totalButtons = gridRows * gridCols
    val sharedPrefs = remember { context.getSharedPreferences("DeckFusionGrid", Context.MODE_PRIVATE) }
    
    // Mutable state lists for grid buttons
    var macroButtons by remember { mutableStateOf(loadButtons(sharedPrefs, totalButtons)) }
    
    // Dialog / Editing state variables
    var editingButton by remember { mutableStateOf<SavedButton?>(null) }
    
    // Re-load buttons when grid dimensions alter
    LaunchedEffect(totalButtons) {
        macroButtons = loadButtons(sharedPrefs, totalButtons)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = colors.backgroundGradient
                )
            )
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HARDWARE MACRO CONTROLS",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Long press any button to edit",
                    color = colors.textSecondary.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridCols),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(totalButtons) { index ->
                    val button = macroButtons.getOrNull(index) ?: SavedButton(
                        id = index,
                        label = "Button ${index + 1}",
                        actionType = "NONE",
                        param = "",
                        colorHex = "#2a475e",
                        icon = "⏹️"
                    )

                    MacroKey(
                        button = button,
                        onTap = {
                            // 1. Play LRA Switch Haptic feedback
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            
                            // 2. Trigger native Android vibrator fallback
                            triggerVibration(context)

                            // 3. Dispatch action to Host PC
                            if (button.actionType != "NONE") {
                                val payload = buildPayload(button.actionType, button.param)
                                networkManager.sendAction(payload)
                            }
                        },
                        onLongTap = {
                            editingButton = button
                        }
                    )
                }
            }
        }
    }

    // Modal Editing Dialog
    editingButton?.let { button ->
        ButtonConfigDialog(
            button = button,
            onDismiss = { editingButton = null },
            onSave = { updatedButton ->
                val list = macroButtons.toMutableList()
                val idx = list.indexOfFirst { it.id == updatedButton.id }
                if (idx != -1) {
                    list[idx] = updatedButton
                } else {
                    list.add(updatedButton)
                }
                macroButtons = list
                saveButtons(sharedPrefs, list)
                editingButton = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MacroKey(
    button: SavedButton,
    onTap: () -> Unit,
    onLongTap: () -> Unit
) {
    val colors = LocalDeckColors.current
    val buttonColor = remember(button.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(button.colorHex))
        } catch (e: Exception) {
            colors.accent
        }
    }

    Surface(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongTap
            ),
        color = if (button.actionType == "NONE") Color.Transparent else buttonColor.copy(alpha = 0.15f),
        shape = RoundedCornerShape(16.dp),
        border = if (button.actionType == "NONE") {
            BorderStroke(1.dp, colors.textSecondary.copy(alpha = 0.2f))
        } else {
            BorderStroke(1.5.dp, buttonColor.copy(alpha = 0.5f))
        }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (button.actionType != "NONE") {
                // Subtle background glow for active buttons
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(buttonColor.copy(alpha = 0.2f), Color.Transparent),
                                radius = 300f
                            )
                        )
                )
            }
            
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(8.dp)
            ) {
                if (button.actionType == "NONE") {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = getIconByName(button.icon),
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(44.dp).padding(bottom = 6.dp)
                    )
                    Text(
                        text = button.label.uppercase(),
                        color = colors.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ButtonConfigDialog(
    button: SavedButton,
    onDismiss: () -> Unit,
    onSave: (SavedButton) -> Unit
) {
    val colors = LocalDeckColors.current
    var label by remember { mutableStateOf(button.label) }
    var actionType by remember { mutableStateOf(button.actionType) }
    var param by remember { mutableStateOf(button.param) }
    var colorHex by remember { mutableStateOf(button.colorHex) }
    var icon by remember { mutableStateOf(button.icon) }

    val actionTypes = listOf("KEY_PRESS", "SET_VOLUME", "SET_BRIGHTNESS", "PROJECT_DISPLAY", "LAUNCH_APP", "POWER_COMMAND", "NONE")
    val presetColors = listOf("#2a475e", "#ff0055", "#00f0ff", "#4caf50", "#ffeb3b", "#9c27b0", "#3f51b5", "#ffffff")
    
    // Custom App Presets
    val appPresets = listOf(
        Triple("Chrome", "chrome", "web"),
        Triple("VS Code", "code", "computer"),
        Triple("Steam", "steam://", "game"),
        Triple("Discord", "discord", "chat"),
        Triple("Calculator", "calc", "calc"),
        Triple("Task Mgr", "taskmgr", "taskmgr")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Macro", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section: Basic Info
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Button Label") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Section: Action Selection
                Text("Command Type", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.primary)
                ScrollableRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actionTypes.forEach { type ->
                        FilterChip(
                            selected = actionType == type,
                            onClick = { actionType = type },
                            label = { Text(type.replace("_", " "), fontSize = 10.sp) }
                        )
                    }
                }

                // Section: App Presets (Visible only if LAUNCH_APP is selected)
                if (actionType == "LAUNCH_APP") {
                    Text("Quick Presets", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textSecondary)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        appPresets.forEach { (name, path, emoji) ->
                            AssistChip(
                                onClick = {
                                    label = name
                                    param = path
                                    icon = emoji
                                },
                                label = { Text(name) },
                                leadingIcon = { Text(emoji) }
                            )
                        }
                    }
                }

                // Command Parameter
                OutlinedTextField(
                    value = param,
                    onValueChange = { param = it },
                    label = { Text("Command / Path / Keys") },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("e.g. chrome.exe") },
                    singleLine = true
                )

                // Color & Icon
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Color", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(maxItemsInEachRow = 4, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            presetColors.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(android.graphics.Color.parseColor(hex)))
                                        .border(2.dp, if (colorHex == hex) Color.White else Color.Transparent, CircleShape)
                                        .clickable { colorHex = hex }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Icon", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(maxItemsInEachRow = 4, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            iconPresets.forEach { iconName ->
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (icon == iconName) colors.primary.copy(alpha = 0.2f) else Color.Transparent)
                                        .clickable { icon = iconName },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = getIconByName(iconName),
                                        contentDescription = null,
                                        tint = if (icon == iconName) colors.primary else colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (button.actionType != "NONE") {
                    TextButton(
                        onClick = { onSave(button.copy(actionType = "NONE", label = "Empty", icon = "plus")) },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.Red.copy(alpha = 0.7f))
                    ) {
                        Text("Clear Slot")
                    }
                }
                Button(onClick = { onSave(SavedButton(button.id, label, actionType, param, colorHex, icon)) }) {
                    Text("Apply")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ScrollableRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

// Utility vibration triggers
private fun triggerVibration(context: Context) {
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    vibrator?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            it.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            @Suppress("DEPRECATION")
            it.vibrate(40)
        }
    }
}

// Payload Assembler
private fun buildPayload(actionType: String, param: String): ActionPayload {
    return when (actionType) {
        "KEY_PRESS" -> ActionPayload(type = "KEY_PRESS", key = param)
        "SET_VOLUME" -> {
            // Parses e.g. "MASTER:0.8" or "Discord:0.5" or just "0.8"
            if (param.contains(":")) {
                val parts = param.split(":")
                ActionPayload(type = "SET_VOLUME", session = parts[0], volume = parts[1].toFloatOrNull() ?: 0.5f)
            } else {
                ActionPayload(type = "SET_VOLUME", session = "MASTER", volume = param.toFloatOrNull() ?: 0.5f)
            }
        }
        "SET_BRIGHTNESS" -> ActionPayload(type = "SET_BRIGHTNESS", level = param.toIntOrNull() ?: 50)
        "PROJECT_DISPLAY" -> ActionPayload(type = "PROJECT_DISPLAY", mode = param.uppercase())
        "LAUNCH_APP" -> ActionPayload(type = "LAUNCH_APP", appPath = param)
        "POWER_COMMAND" -> ActionPayload(type = "POWER_COMMAND", action = param.uppercase())
        else -> ActionPayload(type = "NONE")
    }
}

// Persistent Storage Helpers
private fun loadButtons(sharedPrefs: android.content.SharedPreferences, size: Int): List<SavedButton> {
    val buttons = mutableListOf<SavedButton>()
    for (i in 0 until size) {
        val jsonStr = sharedPrefs.getString("button_$i", null)
        if (jsonStr != null) {
            try {
                buttons.add(Json.decodeFromString<SavedButton>(jsonStr))
            } catch (e: Exception) {
                buttons.add(createDefaultButton(i))
            }
        } else {
            buttons.add(createDefaultButton(i))
        }
    }
    return buttons
}

private fun saveButtons(sharedPrefs: android.content.SharedPreferences, list: List<SavedButton>) {
    sharedPrefs.edit().apply {
        list.forEach { button ->
            putString("button_${button.id}", Json.encodeToString(button))
        }
        apply()
    }
}

private fun createDefaultButton(id: Int): SavedButton {
    val defaultLabels = listOf("Vol Mute", "Vol Up", "Vol Down", "Web Search", "Launch Steam", "Display Clone", "Alt Tab", "Task Manager", "Proj Extend", "Shutdown PC")
    val defaultActions = listOf("KEY_PRESS", "KEY_PRESS", "KEY_PRESS", "LAUNCH_APP", "LAUNCH_APP", "PROJECT_DISPLAY", "KEY_PRESS", "KEY_PRESS", "PROJECT_DISPLAY", "POWER_COMMAND")
    val defaultParams = listOf("{VOLUME_MUTE}", "{VOLUME_UP}", "{VOLUME_DOWN}", "https://www.google.com", "steam://", "DUPLICATE", "%{TAB}", "^+{ESC}", "EXTEND", "SLEEP")
    val defaultIcons = listOf("volume", "volume", "volume", "web", "game", "tv", "apps", "taskmgr", "tv", "power")
    
    // Only pre-fill the first few slots, leave the rest empty
    if (id >= defaultLabels.size) {
        return SavedButton(id, "Empty Slot", "NONE", "", "#2a475e", "plus")
    }

    val idx = id
    return SavedButton(
        id = id,
        label = defaultLabels[idx],
        actionType = defaultActions[idx],
        param = defaultParams[idx],
        colorHex = "#2a475e",
        icon = defaultIcons[idx]
    )
}
