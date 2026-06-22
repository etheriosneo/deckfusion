package com.deckfusion.app

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckfusion.app.network.ActionPayload
import com.deckfusion.app.network.ConnectionStatus
import com.deckfusion.app.network.NetworkManager
import com.deckfusion.app.sensor.GyroSensorManager
import com.deckfusion.app.ui.screens.*
import com.deckfusion.app.ui.theme.DeckColors
import com.deckfusion.app.ui.theme.DeckFusionTheme
import com.deckfusion.app.ui.theme.LocalDeckColors
import com.deckfusion.app.ui.theme.ThemePreset

class MainActivity : ComponentActivity() {
    private val TAG = "MainActivity"
    private lateinit var networkManager: NetworkManager
    private lateinit var gyroSensorManager: GyroSensorManager
    
    // Tracks active rocker selection for key interception
    private var activeRockerSession = "MASTER"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        networkManager = NetworkManager(applicationContext)
        gyroSensorManager = GyroSensorManager(applicationContext)

        // Load saved settings
        val sharedPrefs = getSharedPreferences("DeckSettings", Context.MODE_PRIVATE)
        val savedThemeName = sharedPrefs.getString("theme", ThemePreset.STEAMOS_DARK.name)
        val savedTheme = try { ThemePreset.valueOf(savedThemeName!!) } catch (e: Exception) { ThemePreset.STEAMOS_DARK }
        val savedRows = sharedPrefs.getInt("grid_rows", 4)
        val savedCols = sharedPrefs.getInt("grid_cols", 6)
        val savedToken = sharedPrefs.getString("security_token", "DeckFusionSecretKey123!") ?: "DeckFusionSecretKey123!"

        // Update token in network manager
        networkManager.updateToken(savedToken)

        // Start discovery loop
        networkManager.startDiscovery()

        setContent {
            var currentTheme by remember { mutableStateOf(savedTheme) }
            var gridRows by remember { mutableStateOf(savedRows) }
            var gridCols by remember { mutableStateOf(savedCols) }
            var selectedRockerSession by remember { mutableStateOf("MASTER") }
            var selectedTab by remember { mutableStateOf(0) }

            // Sync rocker state with key interceptor
            LaunchedEffect(selectedRockerSession) {
                activeRockerSession = selectedRockerSession
            }

            DeckFusionTheme(themePreset = currentTheme) {
                val colors = LocalDeckColors.current
                val status by networkManager.status.collectAsState()

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                ) {
                    // Landscape side navigation bar
                    NavigationRail(
                        containerColor = colors.surface.copy(alpha = 0.8f),
                        contentColor = colors.textPrimary,
                        header = {
                            Icon(
                                imageVector = Icons.Default.SettingsInputHdmi,
                                contentDescription = "Logo",
                                tint = if (status == ConnectionStatus.CONNECTED) colors.primary else colors.textSecondary,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        
                        NavRailItem(
                            icon = Icons.Default.Dashboard,
                            label = "Dashboard",
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            colors = colors
                        )
                        NavRailItem(
                            icon = Icons.Default.Apps,
                            label = "Macros",
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            colors = colors
                        )
                        NavRailItem(
                            icon = Icons.Default.VolumeUp,
                            label = "Mixer",
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            colors = colors
                        )
                        NavRailItem(
                            icon = Icons.Default.Mouse,
                            label = "Touchpad",
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            colors = colors
                        )
                        NavRailItem(
                            icon = Icons.Default.Build,
                            label = "Settings",
                            selected = selectedTab == 4,
                            onClick = { selectedTab = 4 },
                            colors = colors
                        )
                        
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    // Content panel
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                    ) {
                        when (selectedTab) {
                            0 -> MainDashboard(networkManager = networkManager)
                            1 -> MacroGrid(networkManager = networkManager, gridRows = gridRows, gridCols = gridCols)
                            2 -> AudioMixer(
                                networkManager = networkManager,
                                selectedRockerSession = selectedRockerSession,
                                onRockerSessionSelect = { selectedRockerSession = it }
                            )
                            3 -> TouchpadScreen(networkManager = networkManager, gyroSensorManager = gyroSensorManager)
                            4 -> CustomizationPanel(
                                networkManager = networkManager,
                                currentTheme = currentTheme,
                                onThemeSelect = { newTheme ->
                                    currentTheme = newTheme
                                    sharedPrefs.edit().putString("theme", newTheme.name).apply()
                                },
                                gridRows = gridRows,
                                gridCols = gridCols,
                                onGridSizeSelect = { r, c ->
                                    gridRows = r
                                    gridCols = c
                                    sharedPrefs.edit().putInt("grid_rows", r).putInt("grid_cols", c).apply()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Overriding Physical Device Volume Rocker keys
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            adjustBoundSessionVolume(0.05f)
            return true
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            adjustBoundSessionVolume(-0.05f)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun adjustBoundSessionVolume(delta: Float) {
        val currentSessions = networkManager.audioSessions.value
        val activeSession = currentSessions.find { it.name.equals(activeRockerSession, ignoreCase = true) }
        
        val newVol = if (activeSession != null) {
            (activeSession.volume + delta).coerceIn(0f, 1f)
        } else {
            // Fallback default volume value
            0.5f + delta
        }

        Log.d(TAG, "Hardware Key: Setting $activeRockerSession volume to $newVol")
        networkManager.sendAction(
            ActionPayload(
                type = "SET_VOLUME",
                session = activeRockerSession,
                volume = newVol
            )
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        networkManager.disconnect()
    }
}

@Composable
fun NavRailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    colors: DeckColors
) {
    NavigationRailItem(
        icon = { Icon(imageVector = icon, contentDescription = label) },
        label = { Text(text = label, fontSize = 10.sp) },
        selected = selected,
        onClick = onClick,
        colors = NavigationRailItemDefaults.colors(
            selectedIconColor = colors.background,
            selectedTextColor = colors.primary,
            indicatorColor = colors.primary,
            unselectedIconColor = colors.textSecondary,
            unselectedTextColor = colors.textSecondary
        )
    )
}
