package com.deckfusion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckfusion.app.network.ActionPayload
import com.deckfusion.app.network.NetworkManager
import com.deckfusion.app.ui.theme.LocalDeckColors

@Composable
fun AudioMixer(
    networkManager: NetworkManager,
    selectedRockerSession: String,
    onRockerSessionSelect: (String) -> Unit
) {
    val colors = LocalDeckColors.current
    val sessions by networkManager.audioSessions.collectAsState()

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
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VIRTUAL AUDIO MIXER",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Bound Rocker: $selectedRockerSession",
                    color = colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            
            Text(
                text = "Tap a card to link it to your phone's physical volume buttons",
                color = colors.textSecondary.copy(alpha = 0.8f),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No active audio sessions found.\nStart playing music or open a game on host PC.",
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(sessions) { session ->
                        val isBound = selectedRockerSession.equals(session.name, ignoreCase = true)
                        
                        VolumeSliderCard(
                            sessionName = session.name,
                            volume = session.volume,
                            isBound = isBound,
                            onSelect = {
                                onRockerSessionSelect(session.name)
                            },
                            onVolumeChanged = { newVol ->
                                networkManager.sendAction(
                                    ActionPayload(
                                        type = "SET_VOLUME",
                                        session = session.name,
                                        volume = newVol
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VolumeSliderCard(
    sessionName: String,
    volume: Float,
    isBound: Boolean,
    onSelect: () -> Unit,
    onVolumeChanged: (Float) -> Unit
) {
    val colors = LocalDeckColors.current
    val displayTitle = remember(sessionName) {
        if (sessionName == "MASTER") "Master Audio" else sessionName
    }

    Column(
        modifier = Modifier
            .width(130.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isBound) colors.surface.copy(alpha = 0.9f) else colors.cardBackground.copy(alpha = 0.5f)
            )
            .border(
                width = 2.dp,
                color = if (isBound) colors.primary else colors.accent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onSelect() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // App / Session Icon Emoji Fallback
        Text(
            text = when (sessionName.uppercase()) {
                "MASTER" -> "🔊"
                "DISCORD" -> "💬"
                "SPOTIFY" -> "🎵"
                "CHROME" -> "🌐"
                "SYSTEM SOUNDS" -> "💻"
                else -> "🎮"
            },
            fontSize = 32.sp
        )

        // Session Name
        Text(
            text = displayTitle,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.height(36.dp)
        )

        // Vertical Slider Area
        Box(
            modifier = Modifier
                .height(140.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = volume,
                onValueChange = onVolumeChanged,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                    inactiveTrackColor = colors.accent.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .fillMaxHeight()
                    .width(32.dp)
            )
        }

        // Percentage Indicator
        Text(
            text = "${(volume * 100).toInt()}%",
            color = if (isBound) colors.primary else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
