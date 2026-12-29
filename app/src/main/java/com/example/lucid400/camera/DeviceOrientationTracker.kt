package com.example.lucid400.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Detects the physical orientation of the phone (0 / 90 / 180 / 270 degrees, counter-clockwise from
 * natural portrait) using the accelerometer, WITHOUT rotating the Activity. The UI stays locked in
 * portrait; only the still-image transform uses this value so landscape shots come out upright.
 */
class DeviceOrientationTracker(
    context: Context,
    private val onRotationChanged: (Int) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var registered = false
    private var candidate = 0
    private var candidateSince = 0L

    @Volatile
    var rotationDegrees: Int = 0
        private set

    fun start() {
        if (registered) return
        val sensor = accelerometer ?: return
        registered = runCatching {
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI) == true
        }.getOrDefault(false)
    }

    fun stop() {
        if (!registered) return
        registered = false
        runCatching { sensorManager?.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val ax = abs(x)
        val ay = abs(y)
        // Require a clear gravity direction; diagonal tilts wait for the next sample.
        if (sqrt(ax * ax + ay * ay) < 4.5f) return
        val detected = when {
            ax > ay * 1.35f && ax > 5f -> if (x > 0f) 90 else 270
            ay > ax * 1.35f && y < -5f -> 180
            ay > ax * 1.35f && y > 5f -> 0
            else -> return
        }
        val now = SystemClock.elapsedRealtime()
        if (detected != candidate) {
            candidate = detected
            candidateSince = now
            return
        }
        // Debounce for ~220 ms so jostling the phone does not flip the capture orientation.
        if (detected != rotationDegrees && now - candidateSince >= 220L) {
            rotationDegrees = detected
            onRotationChanged(detected)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
