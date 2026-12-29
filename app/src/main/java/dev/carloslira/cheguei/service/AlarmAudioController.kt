package dev.carloslira.cheguei.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Controls alarm audio playback on [AudioAttributes.USAGE_ALARM] with optional 6-second fade-in
 * and rhythmic [VibratorManager] / [Vibrator] haptic feedback.
 */
@Singleton
class AlarmAudioController internal constructor(
    private val audioPlayerFactory: AudioPlayerFactory,
    private val vibratorDriver: VibratorDriver,
    fadeDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        audioPlayerFactory = AndroidAudioPlayerFactory(context.applicationContext),
        vibratorDriver = AndroidVibratorDriver(context.applicationContext),
        fadeDispatcher = Dispatchers.Main.immediate,
    )

    internal interface AudioPlayer {
        fun start(initialVolume: Float): Boolean
        fun setVolume(volume: Float)
        fun stopAndRelease()
    }

    internal interface AudioPlayerFactory {
        fun create(): AudioPlayer
    }

    internal interface VibratorDriver {
        fun startWaveform()
        fun cancel()
    }

    private val scope = CoroutineScope(SupervisorJob() + fadeDispatcher)
    private var activePlayer: AudioPlayer? = null
    private var fadeJob: Job? = null
    private var hasActiveSession = false

    fun start(gradualVolume: Boolean, vibrationEnabled: Boolean) {
        if (hasActiveSession) {
            stop()
        }
        hasActiveSession = true

        val initialVolume = if (gradualVolume) START_VOLUME else TARGET_VOLUME
        val player = audioPlayerFactory.create()
        val started = player.start(initialVolume)
        if (started) {
            activePlayer = player
        } else {
            player.stopAndRelease()
        }

        if (vibrationEnabled) {
            vibratorDriver.startWaveform()
        }

        if (gradualVolume && started) {
            fadeJob = scope.launch {
                val stepDelayMs = FADE_DURATION_MS / FADE_STEPS
                for (step in 1..FADE_STEPS) {
                    delay(stepDelayMs)
                    val fraction = step / FADE_STEPS.toFloat()
                    val volume = START_VOLUME + ((TARGET_VOLUME - START_VOLUME) * fraction)
                    activePlayer?.setVolume(volume.coerceIn(START_VOLUME, TARGET_VOLUME))
                }
            }
        }
    }

    fun stop() {
        hasActiveSession = false
        fadeJob?.cancel()
        fadeJob = null

        activePlayer?.stopAndRelease()
        activePlayer = null

        vibratorDriver.cancel()
    }

    private class AndroidAudioPlayerFactory(
        private val context: Context,
    ) : AudioPlayerFactory {
        override fun create(): AudioPlayer = AndroidAudioPlayer(context)
    }

    private class AndroidAudioPlayer(
        private val context: Context,
    ) : AudioPlayer {
        private val audioManager: AudioManager? =
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        private var mediaPlayer: MediaPlayer? = null
        private var ringtone: Ringtone? = null
        private var focusRequest: AudioFocusRequest? = null

        override fun start(initialVolume: Float): Boolean {
            val candidateUris = resolveCandidateUris()
            if (candidateUris.isEmpty()) {
                return false
            }

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attributes)
                .build()
            focusRequest = request
            audioManager?.requestAudioFocus(request)

            if (startWithMediaPlayer(candidateUris, attributes, initialVolume)) {
                return true
            }
            if (startWithRingtone(candidateUris, attributes, initialVolume)) {
                return true
            }

            stopAndRelease()
            return false
        }

        private fun resolveCandidateUris(): List<Uri> {
            val types = intArrayOf(
                RingtoneManager.TYPE_ALARM,
                RingtoneManager.TYPE_RINGTONE,
                RingtoneManager.TYPE_NOTIFICATION,
            )
            val uris = LinkedHashSet<Uri>()
            for (type in types) {
                runCatching { RingtoneManager.getActualDefaultRingtoneUri(context, type) }
                    .getOrNull()
                    ?.let { uris.add(it) }
                runCatching { RingtoneManager.getDefaultUri(type) }
                    .getOrNull()
                    ?.let { uris.add(it) }
            }
            return uris.toList()
        }

        private fun startWithMediaPlayer(
            uris: List<Uri>,
            attributes: AudioAttributes,
            initialVolume: Float,
        ): Boolean {
            for (uri in uris) {
                var candidate: MediaPlayer? = null
                try {
                    candidate = MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(context, uri)
                        isLooping = true
                        prepare()
                        setVolume(initialVolume, initialVolume)
                        start()
                    }
                    mediaPlayer = candidate
                    return true
                } catch (_: Exception) {
                    runCatching { candidate?.reset() }
                    runCatching { candidate?.release() }
                }
            }
            return false
        }

        private fun startWithRingtone(
            uris: List<Uri>,
            attributes: AudioAttributes,
            initialVolume: Float,
        ): Boolean {
            for (uri in uris) {
                try {
                    val candidate = RingtoneManager.getRingtone(context, uri) ?: continue
                    candidate.audioAttributes = attributes
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        candidate.isLooping = true
                        candidate.volume = initialVolume
                    }
                    candidate.play()
                    ringtone = candidate
                    return true
                } catch (_: Exception) {
                    // Try next candidate URI
                }
            }
            return false
        }

        override fun setVolume(volume: Float) {
            try {
                val player = mediaPlayer
                if (player != null) {
                    player.setVolume(volume, volume)
                    return
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone?.volume = volume
                }
            } catch (_: Exception) {
                // Ignore transient OEM/emulator player state errors during fade-in
            }
        }

        override fun stopAndRelease() {
            try {
                mediaPlayer?.let { player ->
                    if (player.isPlaying) {
                        player.stop()
                    }
                    player.reset()
                    player.release()
                }
            } catch (_: Exception) {
                // Ignore release errors on torn-down players
            } finally {
                mediaPlayer = null
            }

            try {
                ringtone?.stop()
            } catch (_: Exception) {
                // Ignore ringtone stop errors
            } finally {
                ringtone = null
            }

            try {
                focusRequest?.let { request ->
                    audioManager?.abandonAudioFocusRequest(request)
                }
            } catch (_: Exception) {
                // Ignore audio focus abandon errors
            } finally {
                focusRequest = null
            }
        }
    }

    private class AndroidVibratorDriver(
        private val context: Context,
    ) : VibratorDriver {
        private val vibrator: Vibrator?
            get() = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager =
                        context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            } catch (_: Exception) {
                null
            }

        override fun startWaveform() {
            try {
                val targetVibrator = vibrator ?: return
                if (!targetVibrator.hasVibrator()) return
                val effect = VibrationEffect.createWaveform(ALARM_VIBRATION_PATTERN, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attributes = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    targetVibrator.vibrate(effect, attributes)
                } else {
                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    @Suppress("DEPRECATION")
                    targetVibrator.vibrate(effect, audioAttributes)
                }
            } catch (_: Exception) {
                // Ignore vibrator hardware errors on unsupported devices/emulators
            }
        }

        override fun cancel() {
            try {
                vibrator?.cancel()
            } catch (_: Exception) {
                // Ignore vibrator cancel errors
            }
        }
    }

    companion object {
        const val START_VOLUME = 0.1f
        const val TARGET_VOLUME = 1.0f
        const val FADE_DURATION_MS = 6_000L
        const val FADE_STEPS = 30
        private val ALARM_VIBRATION_PATTERN = longArrayOf(0L, 500L, 350L, 500L, 800L)
    }
}
