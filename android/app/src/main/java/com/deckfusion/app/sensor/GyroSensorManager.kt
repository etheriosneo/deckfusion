package com.deckfusion.app.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs

class GyroSensorManager(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    
    private var onGyroChanged: ((dx: Float, dy: Float) -> Unit)? = null
    private var isRunning = false

    // Configuration constants
    private val sensitivity = 50.0f
    private val deadzone = 0.04f

    fun startListening(onChanged: (dx: Float, dy: Float) -> Unit) {
        if (isRunning) return
        onGyroChanged = onChanged
        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            isRunning = true
        }
    }

    fun stopListening() {
        if (!isRunning) return
        sensorManager.unregisterListener(this)
        onGyroChanged = null
        isRunning = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != Sensor.TYPE_GYROSCOPE) return
        
        // Z-axis represents horizontal rotation (yaw) -> moves cursor horizontally.
        // X-axis represents vertical tilt (pitch) -> moves cursor vertically.
        // In landscape orientation, we invert axes to match screen coordinates.
        val yaw = event.values[2]
        val pitch = event.values[0]

        // Filter through deadzone to prevent drift
        val dx = if (abs(yaw) > deadzone) -yaw * sensitivity else 0f
        val dy = if (abs(pitch) > deadzone) -pitch * sensitivity else 0f

        if (dx != 0f || dy != 0f) {
            onGyroChanged?.invoke(dx, dy)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No action required
    }
}
