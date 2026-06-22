package com.deckfusion.app.ui.screens

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
data class QuickLink(
    val title: String,
    val path: String, // App path or URL
    val bannerColorHex: String,
    val iconName: String
)

@Serializable
data class TelemetryConfig(
    val showCpu: Boolean = true,
    val showRam: Boolean = true,
    val showGpu: Boolean = true
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainDashboard(networkManager: NetworkManager) {
    val colors = LocalDeckColors.current
    val context = LocalContext.current
    val telemetry by networkManager.telemetry.collectAsState()

    val sharedPrefs = remember { context.getSharedPreferences("DeckDashboard", Context.MODE_PRIVATE) }
    var links by remember { mutableStateOf(loadLinks(sharedPrefs)) }
    var telemetryConfig by remember { mutableStateOf(loadTelemetryConfig(sharedPrefs)) }
    
    var editingLink by remember { mutableStateOf<Pair<Int, QuickLink>?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }
    var showTelemetrySettings by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = colors.backgroundGradient
                )
            )
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Telemetry Bar Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface.copy(alpha = 0.6f))
                    .border(1.dp, colors.accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = { /* No-op */ },
                        onLongClick = { showTelemetrySettings = true }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DECKFUSION HUB",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (telemetryConfig.showCpu) {
                        TelemetryStat(
                            label = "CPU",
                            value = "${telemetry.cpu.toInt()}%",
                            temp = "${telemetry.cpuTemp.toInt()}°C",
                            progress = telemetry.cpu / 100f
                        )
                    }
                    if (telemetryConfig.showRam) {
                        TelemetryStat(
                            label = "RAM",
                            value = "${telemetry.ram.toInt()}%",
                            temp = "",
                            progress = telemetry.ram / 100f
                        )
                    }
                    if (telemetryConfig.showGpu) {
                        TelemetryStat(
                            label = "GPU",
                            value = "",
                            temp = "${telemetry.gpuTemp.toInt()}°C",
                            progress = if (telemetry.gpuTemp > 0) telemetry.gpuTemp / 100f else 0f
                        )
                    }
                    
                    IconButton(onClick = { showTelemetrySettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = colors.textSecondary.copy(alpha = 0.5f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Quick Links Section header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK LINKS & APPS",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Long press to edit",
                    color = colors.textSecondary.copy(alpha = 0.5f),
                    fontSize = 10.sp
                )
            }

            // 3. Horizontal Carousel
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(links) { index, link ->
                    QuickLinkCard(
                        link = link,
                        onLongClick = { editingLink = index to link }
                    ) {
                        networkManager.sendAction(
                            ActionPayload(
                                type = "LAUNCH_APP",
                                appPath = link.path
                            )
                        )
                    }
                }
                
                // Add New Slot
                item {
                    AddLinkCard { isAddingNew = true }
                }
            }
        }
    }

    // Dialogs
    if (showTelemetrySettings) {
        TelemetrySettingsDialog(
            config = telemetryConfig,
            onDismiss = { showTelemetrySettings = false },
            onSave = { newConfig ->
                telemetryConfig = newConfig
                saveTelemetryConfig(sharedPrefs, newConfig)
                showTelemetrySettings = false
            }
        )
    }

    if (isAddingNew) {
        LinkEditDialog(
            onDismiss = { isAddingNew = false },
            onSave = { newLink ->
                val newList = links + newLink
                links = newList
                saveLinks(sharedPrefs, newList)
                isAddingNew = false
            }
        )
    }

    editingLink?.let { (index, link) ->
        LinkEditDialog(
            link = link,
            onDismiss = { editingLink = null },
            onDelete = {
                val newList = links.toMutableList().apply { removeAt(index) }
                links = newList
                saveLinks(sharedPrefs, newList)
                editingLink = null
            },
            onSave = { updatedLink ->
                val newList = links.toMutableList().apply { set(index, updatedLink) }
                links = newList
                saveLinks(sharedPrefs, newList)
                editingLink = null
            }
        )
    }
}

@Composable
fun TelemetrySettingsDialog(
    config: TelemetryConfig,
    onDismiss: () -> Unit,
    onSave: (TelemetryConfig) -> Unit
) {
    var showCpu by remember { mutableStateOf(config.showCpu) }
    var showRam by remember { mutableStateOf(config.showRam) }
    var showGpu by remember { mutableStateOf(config.showGpu) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dashboard Settings") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showCpu, onCheckedChange = { showCpu = it })
                    Text("Show CPU Stats")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showRam, onCheckedChange = { showRam = it })
                    Text("Show RAM Stats")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showGpu, onCheckedChange = { showGpu = it })
                    Text("Show GPU Stats")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(TelemetryConfig(showCpu, showRam, showGpu)) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LinkEditDialog(
    link: QuickLink? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (QuickLink) -> Unit
) {
    val colors = LocalDeckColors.current
    var title by remember { mutableStateOf(link?.title ?: "") }
    var path by remember { mutableStateOf(link?.path ?: "") }
    var iconName by remember { mutableStateOf(link?.iconName ?: "rocket") }
    var colorHex by remember { mutableStateOf(link?.bannerColorHex ?: "#2a475e") }

    val presetColors = listOf("#2a475e", "#ff0055", "#00f0ff", "#4caf50", "#ffeb3b", "#9c27b0", "#3f51b5", "#ffffff")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (link == null) "Add Quick Link" else "Edit Link", color = colors.textPrimary) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("App Path or URL") },
                    placeholder = { Text("e.g. chrome.exe or https://google.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Icon & Theme", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textSecondary)
                
                // Icon Picker
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    iconPresets.forEach { name ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (iconName == name) colors.primary.copy(alpha = 0.2f) else Color.Transparent)
                                .border(1.dp, if (iconName == name) colors.primary else colors.accent.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .clickable { iconName = name },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = getIconByName(name),
                                contentDescription = null,
                                tint = if (iconName == name) colors.primary else colors.textSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Color Picker
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(2.dp, if (colorHex == hex) Color.White else Color.Transparent, CircleShape)
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(QuickLink(title, path, colorHex, iconName)) },
                enabled = title.isNotBlank() && path.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red.copy(alpha = 0.7f))
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun AddLinkCard(onClick: () -> Unit) {
    val colors = LocalDeckColors.current
    Box(
        modifier = Modifier
            .width(160.dp)
            .fillMaxHeight(0.85f)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface.copy(alpha = 0.3f))
            .border(2.dp, colors.accent.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(48.dp)
            )
            Text("Add Link", color = colors.textSecondary, fontWeight = FontWeight.Bold)
        }
    }
}

private fun loadLinks(sharedPrefs: android.content.SharedPreferences): List<QuickLink> {
    val jsonStr = sharedPrefs.getString("dashboard_links", null)
    if (jsonStr != null) {
        try {
            return Json.decodeFromString<List<QuickLink>>(jsonStr)
        } catch (e: Exception) {}
    }
    // Defaults
    return listOf(
        QuickLink("Chrome", "chrome", "#00f0ff", "web"),
        QuickLink("VS Code", "code", "#3f51b5", "code"),
        QuickLink("Steam", "steam://", "#2a475e", "game")
    )
}

private fun saveLinks(sharedPrefs: android.content.SharedPreferences, links: List<QuickLink>) {
    sharedPrefs.edit().putString("dashboard_links", Json.encodeToString(links)).apply()
}

private fun loadTelemetryConfig(sharedPrefs: android.content.SharedPreferences): TelemetryConfig {
    val jsonStr = sharedPrefs.getString("telemetry_config", null)
    if (jsonStr != null) {
        try {
            return Json.decodeFromString<TelemetryConfig>(jsonStr)
        } catch (e: Exception) {}
    }
    return TelemetryConfig()
}

private fun saveTelemetryConfig(sharedPrefs: android.content.SharedPreferences, config: TelemetryConfig) {
    sharedPrefs.edit().putString("telemetry_config", Json.encodeToString(config)).apply()
}

@Composable
fun TelemetryStat(
    label: String,
    value: String,
    temp: String,
    progress: Float
) {
    val colors = LocalDeckColors.current
    Column(
        modifier = Modifier.width(90.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (value.isNotEmpty()) value else temp,
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = progress.coerceIn(0f, 1f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = colors.primary,
            trackColor = colors.accent.copy(alpha = 0.2f)
        )
        if (value.isNotEmpty() && temp.isNotEmpty()) {
            Text(
                text = temp,
                color = colors.textSecondary.copy(alpha = 0.7f),
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickLinkCard(link: QuickLink, onLongClick: () -> Unit, onClick: () -> Unit) {
    val colors = LocalDeckColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val bannerColor = remember(link.bannerColorHex) { Color(android.graphics.Color.parseColor(link.bannerColorHex)) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1.0f,
        label = "scale"
    )

    Box(
        modifier = Modifier
            .width(200.dp)
            .fillMaxHeight(0.85f)
            .scale(scale)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = colors.primary.copy(alpha = 0.5f),
                spotColor = colors.primary
            )
            .clip(RoundedCornerShape(16.dp))
            .background(colors.cardBackground)
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(
                    colors = if (isPressed) {
                        listOf(colors.primary, colors.textSecondary)
                    } else {
                        listOf(colors.accent.copy(alpha = 0.4f), colors.surface)
                    }
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Glowing Art Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(bannerColor, bannerColor.copy(alpha = 0.1f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = getIconByName(link.iconName),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }

        // Title and Action Details
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        ) {
            Text(
                text = link.title,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Launch on PC",
                color = colors.textSecondary.copy(alpha = 0.8f),
                fontSize = 11.sp
            )
        }
    }
}
