package com.deckfusion.app.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckfusion.app.network.ActionPayload
import com.deckfusion.app.network.NetworkManager
import com.deckfusion.app.sensor.GyroSensorManager
import com.deckfusion.app.ui.theme.LocalDeckColors

@Composable
fun TouchpadScreen(networkManager: NetworkManager, gyroSensorManager: GyroSensorManager) {
    val colors = LocalDeckColors.current
    val view = LocalView.current

    var isGyroEnabled by remember { mutableStateOf(false) }
    var speedMultiplier by remember { mutableFloatStateOf(1.8f) }

    // Start/Stop gyro listener based on switch state
    LaunchedEffect(isGyroEnabled) {
        if (isGyroEnabled) {
            gyroSensorManager.startListening { dx, dy ->
                networkManager.sendAction(
                    ActionPayload(
                        type = "MOUSE_MOVE",
                        dx = dx,
                        dy = dy
                    )
                )
            }
        } else {
            gyroSensorManager.stopListening()
        }
    }

    // Unregister gyro on view disposal
    DisposableEffect(Unit) {
        onDispose {
            gyroSensorManager.stopListening()
        }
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
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header & Controls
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
                    Text(
                        text = "TOUCHPAD & GYRO CONTROLLER",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Slide on pad or enable Gyro air mouse",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Gyro Mouse",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = isGyroEnabled,
                        onCheckedChange = {
                            isGyroEnabled = it
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.primary,
                            checkedTrackColor = colors.primary.copy(alpha = 0.4f),
                            uncheckedThumbColor = colors.accent,
                            uncheckedTrackColor = colors.accent.copy(alpha = 0.2f)
                        )
                    )
                }
            }

            // Trackpad Zone Surface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.cardBackground.copy(alpha = 0.4f))
                    .border(2.dp, colors.accent.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                networkManager.sendAction(
                                    ActionPayload(
                                        type = "MOUSE_MOVE",
                                        dx = dragAmount.x * speedMultiplier,
                                        dy = dragAmount.y * speedMultiplier
                                    )
                                )
                            }
                        )
                    }
                    .clickable {
                        // Tapping the touchpad triggers left click
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        networkManager.sendAction(
                            ActionPayload(type = "MOUSE_CLICK", clickType = "LEFT")
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SWIPE TO MOVE CURSOR\nTAP TO LEFT CLICK",
                    color = colors.textSecondary.copy(alpha = 0.5f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    letterSpacing = 1.sp
                )
            }

            // Click Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        networkManager.sendAction(
                            ActionPayload(type = "MOUSE_CLICK", clickType = "LEFT")
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                ) {
                    Text("LEFT CLICK", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        networkManager.sendAction(
                            ActionPayload(type = "MOUSE_CLICK", clickType = "RIGHT")
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                ) {
                    Text("RIGHT CLICK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
