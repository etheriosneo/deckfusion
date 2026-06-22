package com.deckfusion.app.network

import kotlinx.serialization.Serializable

@Serializable
data class Telemetry(
    val cpu: Float = 0f,
    val ram: Float = 0f,
    val cpuTemp: Float = 0f,
    val gpuTemp: Float = 0f
)

@Serializable
data class AudioSession(
    val name: String,
    val volume: Float,
    val muted: Boolean
)

@Serializable
data class StatePush(
    val type: String = "STATE_PUSH",
    val telemetry: Telemetry = Telemetry(),
    val audioSessions: List<AudioSession> = emptyList()
)

@Serializable
data class ActionPayload(
    val type: String, // KEY_PRESS, MOUSE_MOVE, MOUSE_CLICK, SET_VOLUME, SET_BRIGHTNESS, PROJECT_DISPLAY, LAUNCH_APP, POWER_COMMAND
    val action: String? = null,
    val key: String? = null,
    val dx: Float? = null,
    val dy: Float? = null,
    val clickType: String? = null, // LEFT, RIGHT
    val session: String? = null,
    val volume: Float? = null,
    val level: Int? = null,
    val mode: String? = null, // DUPLICATE, EXTEND, INTERNAL, EXTERNAL
    val appPath: String? = null
)
