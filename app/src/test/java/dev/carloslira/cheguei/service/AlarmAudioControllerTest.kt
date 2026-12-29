package dev.carloslira.cheguei.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmAudioControllerTest {

    private class FakeAudioPlayer : AlarmAudioController.AudioPlayer {
        val volumes = mutableListOf<Float>()
        var started = false
        var stopped = false
        var lastPreferredDeviceId: Int? = null
        var lastAllowRingtoneFallback: Boolean? = null
        var clearPreferredDeviceCalls = 0

        override fun start(
            initialVolume: Float,
            preferredDeviceId: Int?,
            allowRingtoneFallback: Boolean,
        ): Boolean {
            started = true
            lastPreferredDeviceId = preferredDeviceId
            lastAllowRingtoneFallback = allowRingtoneFallback
            volumes.add(initialVolume)
            return true
        }

        override fun setVolume(volume: Float) {
            volumes.add(volume)
        }

        override fun clearPreferredDevice() {
            clearPreferredDeviceCalls++
            lastPreferredDeviceId = null
        }

        override fun stopAndRelease() {
            stopped = true
        }
    }

    private class FakeAudioDeviceMonitor(
        var connectedHeadphoneId: Int? = null,
    ) : AlarmAudioController.AudioDeviceMonitor {
        var registeredDeviceId: Int? = null
        var unregisterCount = 0
        private var disconnectListener: (() -> Unit)? = null

        override fun findConnectedHeadphoneId(): Int? = connectedHeadphoneId

        override fun registerDisconnectCallback(deviceId: Int, onDisconnected: () -> Unit) {
            registeredDeviceId = deviceId
            disconnectListener = onDisconnected
        }

        override fun unregisterDisconnectCallback() {
            if (registeredDeviceId != null || disconnectListener != null) {
                unregisterCount++
            }
            registeredDeviceId = null
            disconnectListener = null
        }

        fun simulateDisconnect() {
            disconnectListener?.invoke()
        }
    }

    private class FakeAudioPlayerFactory : AlarmAudioController.AudioPlayerFactory {
        val createdPlayers = mutableListOf<FakeAudioPlayer>()

        override fun create(): AlarmAudioController.AudioPlayer {
            return FakeAudioPlayer().also { createdPlayers.add(it) }
        }
    }

    private class FakeVibratorDriver : AlarmAudioController.VibratorDriver {
        var startCount = 0
        var cancelCount = 0
        var isVibrating = false

        override fun startWaveform() {
            startCount++
            isVibrating = true
        }

        override fun cancel() {
            cancelCount++
            isVibrating = false
        }
    }

    @Test
    fun `start with gradualVolume true ramps from 0_1f to 1_0f in 30 steps over 6000ms and starts vibration`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                fadeDispatcher = dispatcher,
            )

            controller.start(gradualVolume = true, vibrationEnabled = true)
            runCurrent()

            assertEquals(1, playerFactory.createdPlayers.size)
            val player = playerFactory.createdPlayers.single()
            assertTrue(player.started)
            assertTrue(vibrator.isVibrating)
            assertEquals(1, vibrator.startCount)
            assertEquals(AlarmAudioController.START_VOLUME, player.volumes.first(), 0.0001f)

            advanceTimeBy(AlarmAudioController.FADE_DURATION_MS)
            runCurrent()

            // Initial volume + 30 fade steps = 31 volume calls
            assertEquals(AlarmAudioController.FADE_STEPS + 1, player.volumes.size)
            assertEquals(AlarmAudioController.TARGET_VOLUME, player.volumes.last(), 0.0001f)
            // Verify monotonic increase
            for (i in 1 until player.volumes.size) {
                assertTrue(player.volumes[i] >= player.volumes[i - 1])
            }

            controller.stop()
        }

    @Test
    fun `start with gradualVolume false and vibrationEnabled false sets immediate 1_0f and skips vibration`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                fadeDispatcher = dispatcher,
            )

            controller.start(gradualVolume = false, vibrationEnabled = false)
            advanceTimeBy(AlarmAudioController.FADE_DURATION_MS)
            runCurrent()

            val player = playerFactory.createdPlayers.single()
            assertTrue(player.started)
            assertEquals(listOf(AlarmAudioController.TARGET_VOLUME), player.volumes)
            assertFalse(vibrator.isVibrating)
            assertEquals(0, vibrator.startCount)

            controller.stop()
        }

    @Test
    fun `stop cancels fade coroutine, stops and releases player, and cancels vibration`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                fadeDispatcher = dispatcher,
            )

            controller.start(gradualVolume = true, vibrationEnabled = true)
            runCurrent()

            advanceTimeBy(1_000L)
            runCurrent()
            val volumesBeforeStop = playerFactory.createdPlayers.single().volumes.size

            controller.stop()

            val player = playerFactory.createdPlayers.single()
            assertTrue(player.stopped)
            assertFalse(vibrator.isVibrating)
            assertEquals(1, vibrator.cancelCount)

            // Advancing time further must not emit more fade volume updates
            advanceTimeBy(AlarmAudioController.FADE_DURATION_MS)
            runCurrent()
            assertEquals(volumesBeforeStop, player.volumes.size)
        }

    @Test
    fun `start while already playing stops previous session before starting new one`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                fadeDispatcher = dispatcher,
            )

            controller.start(gradualVolume = true, vibrationEnabled = true)
            runCurrent()
            val firstPlayer = playerFactory.createdPlayers[0]

            controller.start(gradualVolume = false, vibrationEnabled = true)
            runCurrent()

            assertTrue(firstPlayer.stopped)
            assertEquals(1, vibrator.cancelCount)
            assertEquals(2, playerFactory.createdPlayers.size)
            val secondPlayer = playerFactory.createdPlayers[1]
            assertFalse(secondPlayer.stopped)
            assertTrue(secondPlayer.started)
            assertEquals(listOf(AlarmAudioController.TARGET_VOLUME), secondPlayer.volumes)
            assertEquals(2, vibrator.startCount)

            controller.stop()
        }

    @Test
    fun `headphoneOnly true with connected headphone routes preferredDeviceId and registers disconnect callback`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val deviceMonitor = FakeAudioDeviceMonitor(connectedHeadphoneId = 42)
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                audioDeviceMonitor = deviceMonitor,
                fadeDispatcher = dispatcher,
            )

            controller.start(
                gradualVolume = true,
                vibrationEnabled = true,
                headphoneOnly = true,
            )
            runCurrent()

            val player = playerFactory.createdPlayers.single()
            assertTrue(player.started)
            assertEquals(42, player.lastPreferredDeviceId)
            assertEquals(false, player.lastAllowRingtoneFallback)
            assertEquals(42, deviceMonitor.registeredDeviceId)

            controller.stop()
        }

    @Test
    fun `headphoneOnly true with no headphone connected falls back immediately to speaker with 6s fade and vibration`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val deviceMonitor = FakeAudioDeviceMonitor(connectedHeadphoneId = null)
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                audioDeviceMonitor = deviceMonitor,
                fadeDispatcher = dispatcher,
            )

            controller.start(
                gradualVolume = true,
                vibrationEnabled = true,
                headphoneOnly = true,
            )
            runCurrent()

            val player = playerFactory.createdPlayers.single()
            assertTrue(player.started)
            assertNull(player.lastPreferredDeviceId)
            assertEquals(false, player.lastAllowRingtoneFallback)
            assertNull(deviceMonitor.registeredDeviceId)
            assertTrue(vibrator.isVibrating)
            assertEquals(AlarmAudioController.START_VOLUME, player.volumes.first(), 0.0001f)

            advanceTimeBy(AlarmAudioController.FADE_DURATION_MS)
            runCurrent()
            assertEquals(AlarmAudioController.TARGET_VOLUME, player.volumes.last(), 0.0001f)

            controller.stop()
        }

    @Test
    fun `disconnecting headphone near peak volume clears preferredDevice, keeps vibration, and ramps from 0_1f over 3000ms`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val deviceMonitor = FakeAudioDeviceMonitor(connectedHeadphoneId = 77)
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                audioDeviceMonitor = deviceMonitor,
                fadeDispatcher = dispatcher,
            )

            controller.start(
                gradualVolume = true,
                vibrationEnabled = true,
                headphoneOnly = true,
            )
            runCurrent()

            // Advance past full 6s fade-in so volume is at 1.0f (>= 0.7f)
            advanceTimeBy(AlarmAudioController.FADE_DURATION_MS)
            runCurrent()

            val player = playerFactory.createdPlayers.single()
            val countBeforeDisconnect = player.volumes.size
            assertEquals(AlarmAudioController.TARGET_VOLUME, player.volumes.last(), 0.0001f)

            deviceMonitor.simulateDisconnect()
            runCurrent()

            assertEquals(1, player.clearPreferredDeviceCalls)
            assertNull(player.lastPreferredDeviceId)
            assertTrue(vibrator.isVibrating)
            // Volume dropped to 0.1f immediately upon disconnect near peak
            assertEquals(AlarmAudioController.START_VOLUME, player.volumes[countBeforeDisconnect], 0.0001f)

            // Advance 3000ms for the gentle speaker ramp
            advanceTimeBy(AlarmAudioController.DISCONNECT_RAMP_DURATION_MS)
            runCurrent()

            assertEquals(
                countBeforeDisconnect + 1 + AlarmAudioController.DISCONNECT_RAMP_STEPS,
                player.volumes.size,
            )
            assertEquals(AlarmAudioController.TARGET_VOLUME, player.volumes.last(), 0.0001f)

            controller.stop()
        }

    @Test
    fun `disconnecting headphone early during fade-in clears preferredDevice without resetting ongoing 6s fade`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val deviceMonitor = FakeAudioDeviceMonitor(connectedHeadphoneId = 88)
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                audioDeviceMonitor = deviceMonitor,
                fadeDispatcher = dispatcher,
            )

            controller.start(
                gradualVolume = true,
                vibrationEnabled = true,
                headphoneOnly = true,
            )
            runCurrent()

            // Advance 1000ms (5 steps of 200ms -> volume = 0.25f < 0.7f)
            advanceTimeBy(1_000L)
            runCurrent()

            val player = playerFactory.createdPlayers.single()
            val volumeBeforeDisconnect = player.volumes.last()
            assertTrue(volumeBeforeDisconnect < AlarmAudioController.DISCONNECT_RAMP_THRESHOLD)

            deviceMonitor.simulateDisconnect()
            runCurrent()

            assertEquals(1, player.clearPreferredDeviceCalls)
            assertTrue(vibrator.isVibrating)
            // Volume was NOT reset to 0.1f
            assertEquals(volumeBeforeDisconnect, player.volumes.last(), 0.0001f)

            // Remaining 5000ms completes the original 6s fade-in
            advanceTimeBy(5_000L)
            runCurrent()
            assertEquals(AlarmAudioController.FADE_STEPS + 1, player.volumes.size)
            assertEquals(AlarmAudioController.TARGET_VOLUME, player.volumes.last(), 0.0001f)

            controller.stop()
        }

    @Test
    fun `stop unregisters AudioDeviceCallback and cancels disconnect ramp`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val deviceMonitor = FakeAudioDeviceMonitor(connectedHeadphoneId = 99)
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                audioDeviceMonitor = deviceMonitor,
                fadeDispatcher = dispatcher,
            )

            controller.start(
                gradualVolume = false,
                vibrationEnabled = true,
                headphoneOnly = true,
            )
            runCurrent()
            assertEquals(99, deviceMonitor.registeredDeviceId)

            deviceMonitor.simulateDisconnect()
            runCurrent()

            val player = playerFactory.createdPlayers.single()
            val volumesAtStop = player.volumes.size

            controller.stop()

            assertNull(deviceMonitor.registeredDeviceId)
            assertEquals(1, deviceMonitor.unregisterCount)
            assertTrue(player.stopped)
            assertFalse(vibrator.isVibrating)

            advanceTimeBy(AlarmAudioController.DISCONNECT_RAMP_DURATION_MS)
            runCurrent()
            assertEquals(volumesAtStop, player.volumes.size)
        }
}
