package dev.carloslira.cheguei.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmAudioControllerTest {

    private class FakeAudioPlayer : AlarmAudioController.AudioPlayer {
        val volumes = mutableListOf<Float>()
        var started = false
        var stopped = false

        override fun start(initialVolume: Float): Boolean {
            started = true
            volumes.add(initialVolume)
            return true
        }

        override fun setVolume(volume: Float) {
            volumes.add(volume)
        }

        override fun stopAndRelease() {
            stopped = true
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
}
