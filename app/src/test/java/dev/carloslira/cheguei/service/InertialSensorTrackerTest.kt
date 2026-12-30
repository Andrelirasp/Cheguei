package dev.carloslira.cheguei.service

import android.hardware.Sensor
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test

class InertialSensorTrackerTest {

    @Test
    fun `start registers linear acceleration and game rotation vector with 500ms batching`() {
        val sensorManager = mockk<SensorManager>(relaxed = true)
        val linearAccel = mockk<Sensor>()
        val gameRotation = mockk<Sensor>()

        every { sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) } returns linearAccel
        every { sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) } returns gameRotation

        val tracker = InertialSensorTracker(sensorManager = sensorManager)
        tracker.start(onLinearAcceleration = { _, _, _, _ -> }, onHeadingDelta = {})

        verify(exactly = 1) {
            sensorManager.registerListener(
                any<SensorEventListener>(),
                linearAccel,
                SensorManager.SENSOR_DELAY_UI,
                InertialSensorTracker.MAX_REPORT_LATENCY_US,
            )
        }
        verify(exactly = 1) {
            sensorManager.registerListener(
                any<SensorEventListener>(),
                gameRotation,
                SensorManager.SENSOR_DELAY_UI,
                InertialSensorTracker.MAX_REPORT_LATENCY_US,
            )
        }
        verify(exactly = 0) { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    }

    @Test
    fun `start falls back to TYPE_ROTATION_VECTOR when TYPE_GAME_ROTATION_VECTOR is null`() {
        val sensorManager = mockk<SensorManager>(relaxed = true)
        val linearAccel = mockk<Sensor>()
        val rotationVector = mockk<Sensor>()

        every { sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) } returns linearAccel
        every { sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) } returns null
        every { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) } returns rotationVector

        val tracker = InertialSensorTracker(sensorManager = sensorManager)
        tracker.start(onLinearAcceleration = { _, _, _, _ -> }, onHeadingDelta = {})

        verify(exactly = 1) {
            sensorManager.registerListener(
                any<SensorEventListener>(),
                rotationVector,
                SensorManager.SENSOR_DELAY_UI,
                InertialSensorTracker.MAX_REPORT_LATENCY_US,
            )
        }
    }

    @Test
    fun `duplicate start is idempotent and stop unregisters listener cleanly`() {
        val sensorManager = mockk<SensorManager>(relaxed = true)
        val linearAccel = mockk<Sensor>()
        every { sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) } returns linearAccel
        every { sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) } returns null
        every { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) } returns null

        val tracker = InertialSensorTracker(sensorManager = sensorManager)
        tracker.start(onLinearAcceleration = { _, _, _, _ -> }, onHeadingDelta = {})
        tracker.start(onLinearAcceleration = { _, _, _, _ -> }, onHeadingDelta = {})

        verify(exactly = 1) {
            sensorManager.registerListener(
                any<SensorEventListener>(),
                linearAccel,
                SensorManager.SENSOR_DELAY_UI,
                InertialSensorTracker.MAX_REPORT_LATENCY_US,
            )
        }

        tracker.stop()
        verify(exactly = 1) { sensorManager.unregisterListener(any<SensorEventListener>()) }
    }

    @Test
    fun `start is a safe no-op when sensors or SensorManager are unavailable`() {
        val trackerWithoutManager = InertialSensorTracker(sensorManager = null)
        trackerWithoutManager.start(onLinearAcceleration = { _, _, _, _ -> }, onHeadingDelta = {})
        trackerWithoutManager.stop()

        val sensorManager = mockk<SensorManager>(relaxed = true)
        every { sensorManager.getDefaultSensor(any()) } returns null
        val trackerWithoutSensors = InertialSensorTracker(sensorManager = sensorManager)
        trackerWithoutSensors.start(onLinearAcceleration = { _, _, _, _ -> }, onHeadingDelta = {})

        verify(exactly = 0) {
            sensorManager.registerListener(any<SensorEventListener>(), any(), any<Int>(), any<Int>())
        }
    }

    @Test
    fun `handleSensorEvent forwards linear acceleration and wraps yaw delta across 360 boundary`() {
        val sensorManager = mockk<SensorManager>(relaxed = true)
        val linearAccel = mockk<Sensor>()
        every { sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) } returns linearAccel
        every { sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) } returns null
        every { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) } returns null

        val accelSamples = mutableListOf<FloatArray>()
        val yawDeltas = mutableListOf<Double>()

        val tracker = InertialSensorTracker(
            sensorManager = sensorManager,
            azimuthExtractor = { values -> values.firstOrNull()?.toDouble() },
        )

        tracker.start(
            onLinearAcceleration = { x, y, z, _ -> accelSamples.add(floatArrayOf(x, y, z)) },
            onHeadingDelta = { delta -> yawDeltas.add(delta) },
        )

        tracker.handleSensorEvent(Sensor.TYPE_LINEAR_ACCELERATION, floatArrayOf(0.5f, -0.2f, 0.1f), 100L)
        tracker.handleSensorEvent(Sensor.TYPE_LINEAR_ACCELERATION, floatArrayOf(Float.NaN, 0f, 0f), 200L)
        assertEquals(1, accelSamples.size)

        tracker.handleSensorEvent(Sensor.TYPE_GAME_ROTATION_VECTOR, floatArrayOf(350f), 300L)
        tracker.handleSensorEvent(Sensor.TYPE_GAME_ROTATION_VECTOR, floatArrayOf(10f), 400L)
        tracker.handleSensorEvent(Sensor.TYPE_GAME_ROTATION_VECTOR, floatArrayOf(350f), 500L)

        assertEquals(2, yawDeltas.size)
        assertEquals(20.0, yawDeltas[0], 1e-6)
        assertEquals(-20.0, yawDeltas[1], 1e-6)
    }

    @Test
    fun `TYPE_ROTATION_VECTOR emits yaw deltas and stop resets baseline azimuth`() {
        val sensorManager = mockk<SensorManager>(relaxed = true)
        val rotationVector = mockk<Sensor>()
        every { sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) } returns null
        every { sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) } returns null
        every { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) } returns rotationVector

        val yawDeltas = mutableListOf<Double>()
        val tracker = InertialSensorTracker(
            sensorManager = sensorManager,
            azimuthExtractor = { values -> values.firstOrNull()?.toDouble() },
        )

        tracker.start(
            onLinearAcceleration = { _, _, _, _ -> },
            onHeadingDelta = { delta -> yawDeltas.add(delta) },
        )
        tracker.handleSensorEvent(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(100f), 100L)
        tracker.handleSensorEvent(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(115f), 200L)
        tracker.stop()

        tracker.start(
            onLinearAcceleration = { _, _, _, _ -> },
            onHeadingDelta = { delta -> yawDeltas.add(delta) },
        )
        tracker.handleSensorEvent(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(250f), 300L)
        tracker.handleSensorEvent(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(260f), 400L)

        assertEquals(listOf(15.0, 10.0), yawDeltas)
    }
}
