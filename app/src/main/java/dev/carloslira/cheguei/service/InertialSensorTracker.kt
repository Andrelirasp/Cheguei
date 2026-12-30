package dev.carloslira.cheguei.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Lazy, timeout-bounded wrapper around Android [SensorManager] for tunnel dead-reckoning.
 * Registers [Sensor.TYPE_LINEAR_ACCELERATION] and [Sensor.TYPE_GAME_ROTATION_VECTOR]
 * (falling back to [Sensor.TYPE_ROTATION_VECTOR]) at [SensorManager.SENSOR_DELAY_UI] with
 * batching latency [MAX_REPORT_LATENCY_US] only while dead-reckoning is active.
 */
class InertialSensorTracker internal constructor(
    private val sensorManager: SensorManager?,
    private val azimuthExtractor: (FloatArray) -> Double? = ::extractAzimuthDegrees,
    private val mainHandler: Handler? = null,
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        sensorManager = context.getSystemService(SensorManager::class.java),
        azimuthExtractor = ::extractAzimuthDegrees,
        mainHandler = Handler(Looper.getMainLooper()),
    )

    private var isRunning: Boolean = false
    private var lastAzimuthDegrees: Double? = null
    private var onLinearAcceleration: ((Float, Float, Float, Long) -> Unit)? = null
    private var onHeadingDelta: ((Double) -> Unit)? = null

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val sensorEvent = event ?: return
            handleSensorEvent(
                sensorType = sensorEvent.sensor.type,
                values = sensorEvent.values,
                timestampNanos = sensorEvent.timestamp,
            )
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start(
        onLinearAcceleration: (x: Float, y: Float, z: Float, timestampNanos: Long) -> Unit,
        onHeadingDelta: (Double) -> Unit,
    ) {
        if (isRunning) return
        val manager = sensorManager ?: return

        val linearAccelSensor = manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val rotationSensor = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        if (linearAccelSensor == null && rotationSensor == null) {
            return
        }

        this.onLinearAcceleration = onLinearAcceleration
        this.onHeadingDelta = onHeadingDelta
        lastAzimuthDegrees = null
        isRunning = true

        if (linearAccelSensor != null) {
            if (mainHandler != null) {
                manager.registerListener(
                    sensorListener,
                    linearAccelSensor,
                    SAMPLING_PERIOD_US,
                    MAX_REPORT_LATENCY_US,
                    mainHandler,
                )
            } else {
                manager.registerListener(
                    sensorListener,
                    linearAccelSensor,
                    SAMPLING_PERIOD_US,
                    MAX_REPORT_LATENCY_US,
                )
            }
        }
        if (rotationSensor != null) {
            if (mainHandler != null) {
                manager.registerListener(
                    sensorListener,
                    rotationSensor,
                    SAMPLING_PERIOD_US,
                    MAX_REPORT_LATENCY_US,
                    mainHandler,
                )
            } else {
                manager.registerListener(
                    sensorListener,
                    rotationSensor,
                    SAMPLING_PERIOD_US,
                    MAX_REPORT_LATENCY_US,
                )
            }
        }
    }

    fun stop() {
        if (isRunning) {
            sensorManager?.unregisterListener(sensorListener)
        }
        isRunning = false
        lastAzimuthDegrees = null
        onLinearAcceleration = null
        onHeadingDelta = null
    }

    internal fun handleSensorEvent(
        sensorType: Int,
        values: FloatArray,
        timestampNanos: Long,
    ) {
        if (!isRunning) return
        when (sensorType) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                if (values.size < 3) return
                val x = values[0]
                val y = values[1]
                val z = values[2]
                if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
                onLinearAcceleration?.invoke(x, y, z, timestampNanos)
            }
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR,
            -> {
                val azimuth = azimuthExtractor(values) ?: return
                if (!azimuth.isFinite()) return
                val previous = lastAzimuthDegrees
                lastAzimuthDegrees = azimuth
                if (previous != null) {
                    val delta = wrapAngleDegrees(azimuth - previous)
                    onHeadingDelta?.invoke(delta)
                }
            }
        }
    }

    companion object {
        const val MAX_REPORT_LATENCY_US: Int = 500_000
        const val SAMPLING_PERIOD_US: Int = SensorManager.SENSOR_DELAY_UI

        internal fun wrapAngleDegrees(delta: Double): Double {
            var wrapped = ((delta + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
            if (wrapped == -180.0 && delta > 0.0) {
                wrapped = 180.0
            }
            return wrapped
        }

        private fun extractAzimuthDegrees(values: FloatArray): Double? {
            if (values.size < 3) return null
            val rotationMatrix = FloatArray(9)
            val orientationAngles = FloatArray(3)
            SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            val degrees = Math.toDegrees(orientationAngles[0].toDouble())
            return degrees.takeIf { it.isFinite() }
        }
    }
}
