package com.example.outzone

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import kotlin.math.sqrt

class ShakeDetector(private val onShake: () -> Unit) : SensorEventListener {
    private var lastShake = 0L
    private var shakeHits = 0
    private var lastHit = 0L

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val force = sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
        val now = System.currentTimeMillis()
        if (force < 11f && now - lastHit > 900L) shakeHits = 0
        if (force > 15.5f && now - lastHit > 120L) {
            shakeHits++
            lastHit = now
        }
        if (shakeHits >= 3 && now - lastShake > 1800L) {
            lastShake = now
            shakeHits = 0
            onShake()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
