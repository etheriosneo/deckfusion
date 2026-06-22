package com.deckfusion.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.deckfusion.app.network.ConnectionStatus
import com.deckfusion.app.network.NetworkManager
import com.deckfusion.app.ui.theme.LocalDeckColors
import com.deckfusion.app.ui.theme.ThemePreset

@Composable
fun CustomizationPanel(
    networkManager: NetworkManager,
    currentTheme: ThemePreset,
    onThemeSelect: (ThemePreset) -> Unit,
    gridRows: Int,
    gridCols: Int,
    onGridSizeSelect: (rows: Int, cols: Int) -> Unit
) {
    val colors = LocalDeckColors.current
    val context = LocalContext.current
    val status by networkManager.status.collectAsState()

    val sharedPrefs = remember { context.getSharedPreferences("DeckSettings", Context.MODE_PRIVATE) }
    
    // Config states
    var ipInput by remember { mutableStateOf(sharedPrefs.getString("static_ip", "") ?: "") }
    var portInput by remember { mutableStateOf(sharedPrefs.getString("static_port", "8080") ?: "8080") }
    var tokenInput by remember { mutableStateOf(sharedPrefs.getString("security_token", "DeckFusionSecretKey123!") ?: "DeckFusionSecretKey123!") }

    var showScanner by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showScanner = true
        } else {
            Toast.makeText(context, "Camera permission is required to scan QR code", Toast.LENGTH_SHORT).show()
        }
    }

    if (showScanner) {
        QrScannerDialog(
            onDismiss = { showScanner = false },
            onResult = { result ->
                if (networkManager.pairViaQr(result)) {
                    Toast.makeText(context, "Pairing successful!", Toast.LENGTH_SHORT).show()
                    // Update UI fields
                    sharedPrefs.edit().apply {
                        putString("static_ip", networkManager.hostIp)
                        putString("static_port", networkManager.hostPort.toString())
                        putString("security_token", networkManager.token)
                        apply()
                    }
                    ipInput = networkManager.hostIp ?: ""
                    portInput = networkManager.hostPort.toString()
                    tokenInput = networkManager.token
                    showScanner = false
                }
            }
        )
    }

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
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "SYSTEM CONFIGURATIONS",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            // Connection Status Display Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface.copy(alpha = 0.5f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Connection Status", color = colors.textSecondary, fontSize = 11.sp)
                    Text(
                        text = status.name,
                        color = when (status) {
                            ConnectionStatus.CONNECTED -> Color.Green
                            ConnectionStatus.DISCOVERING, ConnectionStatus.CONNECTING -> colors.primary
                            ConnectionStatus.DISCONNECTED -> Color.Red
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = { networkManager.reconnect() },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Text("Reconnect", color = colors.background)
                }
            }

            // Theme Selection Row
            Column {
                Text("Select Theme Palette", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePreset.values().forEach { preset ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (preset == currentTheme) colors.primary else colors.accent.copy(alpha = 0.3f)
                                )
                                .border(
                                    1.dp,
                                    if (preset == currentTheme) Color.White else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onThemeSelect(preset) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.name.replace("_", " "),
                                color = if (preset == currentTheme) colors.background else colors.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Grid Density Controls
            Column {
                Text("Select Macro Grid Dimensions", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    listOf(3 to 5, 4 to 6, 4 to 8).forEach { (r, c) ->
                        val isSelected = (gridRows == r && gridCols == c)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) colors.primary else colors.accent.copy(alpha = 0.3f)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) Color.White else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onGridSizeSelect(r, c) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${r}x${c} Grid",
                                color = if (isSelected) colors.background else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Manual IP Setting Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Manual Network Pairing (Optional)", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        
                        Button(
                            onClick = {
                                when (PackageManager.PERMISSION_GRANTED) {
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) -> {
                                        showScanner = true
                                    }
                                    else -> {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Scan QR", fontSize = 12.sp)
                        }
                    }
                    
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ipInput,
                            onValueChange = { ipInput = it },
                            label = { Text("Host PC IP") },
                            modifier = Modifier.weight(2f),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it },
                            label = { Text("Port") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("AES-GCM Encryption Token") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            sharedPrefs.edit().apply {
                                putString("static_ip", ipInput)
                                putString("static_port", portInput)
                                putString("security_token", tokenInput)
                                apply()
                            }
                            
                            // Propagate changes
                            networkManager.updateToken(tokenInput)
                            val portInt = portInput.toIntOrNull() ?: 8080
                            if (ipInput.isNotBlank()) {
                                networkManager.setStaticIp(ipInput, portInt)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Apply Network Parameters", color = colors.background)
                    }
                }
            }
        }
    }
}
