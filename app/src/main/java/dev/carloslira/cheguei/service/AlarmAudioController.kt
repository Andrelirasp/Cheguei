package dev.carloslira.cheguei.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.R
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
    private val audioDeviceMonitor: AudioDeviceMonitor = NoOpAudioDeviceMonitor,
    fadeDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        audioPlayerFactory = AndroidAudioPlayerFactory(context.applicationContext),
        vibratorDriver = AndroidVibratorDriver(context.applicationContext),
        audioDeviceMonitor = AndroidAudioDeviceMonitor(context.applicationContext),
        fadeDispatcher = Dispatchers.Main.immediate,
    )

    internal interface AudioPlayer {
        fun start(
            initialVolume: Float,
            preferredDeviceId: Int? = null,
            allowRingtoneFallback: Boolean = true,
        ): Boolean
        fun setVolume(volume: Float)
        fun clearPreferredDevice()
        fun stopAndRelease()
    }

    internal interface AudioPlayerFactory {
        fun create(): AudioPlayer
    }

    internal interface VibratorDriver {
        fun startWaveform()
        fun cancel()
    }

    internal interface AudioDeviceMonitor {
        fun findConnectedHeadphoneId(): Int?
        fun registerDisconnectCallback(deviceId: Int, onDisconnected: () -> Unit)
        fun unregisterDisconnectCallback()
    }

    private val scope = CoroutineScope(SupervisorJob() + fadeDispatcher)
    private var activePlayer: AudioPlayer? = null
    private var fadeJob: Job? = null
    private var hasActiveSession = false
    private var currentVolume: Float = START_VOLUME
    private var routedDeviceId: Int? = null

    fun start(
        gradualVolume: Boolean,
        vibrationEnabled: Boolean,
        headphoneOnly: Boolean = false,
    ) {
        if (hasActiveSession) {
            stop()
        }
        hasActiveSession = true

        val targetDeviceId = if (headphoneOnly) audioDeviceMonitor.findConnectedHeadphoneId() else null
        routedDeviceId = targetDeviceId

        val initialVolume = if (gradualVolume) START_VOLUME else TARGET_VOLUME
        currentVolume = initialVolume

        val player = audioPlayerFactory.create()
        val started = player.start(
            initialVolume = initialVolume,
            preferredDeviceId = targetDeviceId,
            allowRingtoneFallback = !headphoneOnly,
        )
        if (started) {
            activePlayer = player
        } else {
            player.stopAndRelease()
        }

        if (vibrationEnabled) {
            vibratorDriver.startWaveform()
        }

        if (gradualVolume && started) {
            startVolumeRamp(
                fromVolume = START_VOLUME,
                toVolume = TARGET_VOLUME,
                durationMs = FADE_DURATION_MS,
                steps = FADE_STEPS,
            )
        }

        if (started && targetDeviceId != null) {
            audioDeviceMonitor.registerDisconnectCallback(targetDeviceId) {
                scope.launch {
                    handleHeadphoneDisconnected(
                        disconnectedDeviceId = targetDeviceId,
                        gradualVolume = gradualVolume,
                    )
                }
            }
        }
    }

    fun stop() {
        hasActiveSession = false
        routedDeviceId = null
        audioDeviceMonitor.unregisterDisconnectCallback()

        fadeJob?.cancel()
        fadeJob = null

        activePlayer?.stopAndRelease()
        activePlayer = null

        vibratorDriver.cancel()
    }

    private fun handleHeadphoneDisconnected(
        disconnectedDeviceId: Int,
        gradualVolume: Boolean,
    ) {
        if (!hasActiveSession || routedDeviceId != disconnectedDeviceId) return
        routedDeviceId = null
        activePlayer?.clearPreferredDevice()

        if (currentVolume >= DISCONNECT_RAMP_THRESHOLD || !gradualVolume) {
            fadeJob?.cancel()
            currentVolume = START_VOLUME
            activePlayer?.setVolume(START_VOLUME)
            startVolumeRamp(
                fromVolume = START_VOLUME,
                toVolume = TARGET_VOLUME,
                durationMs = DISCONNECT_RAMP_DURATION_MS,
                steps = DISCONNECT_RAMP_STEPS,
            )
        }
    }

    private fun startVolumeRamp(
        fromVolume: Float,
        toVolume: Float,
        durationMs: Long,
        steps: Int,
    ) {
        fadeJob = scope.launch {
            val stepDelayMs = durationMs / steps
            for (step in 1..steps) {
                delay(stepDelayMs)
                val fraction = step / steps.toFloat()
                val volume = (fromVolume + ((toVolume - fromVolume) * fraction))
                    .coerceIn(START_VOLUME, TARGET_VOLUME)
                currentVolume = volume
                activePlayer?.setVolume(volume)
            }
        }
    }

    private object NoOpAudioDeviceMonitor : AudioDeviceMonitor {
        override fun findConnectedHeadphoneId(): Int? = null
        override fun registerDisconnectCallback(deviceId: Int, onDisconnected: () -> Unit) = Unit
        override fun unregisterDisconnectCallback() = Unit
    }

    private class AndroidAudioDeviceMonitor(
        context: Context,
    ) : AudioDeviceMonitor {
        private val audioManager: AudioManager? =
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        private var activeCallback: AudioDeviceCallback? = null

        override fun findConnectedHeadphoneId(): Int? {
            val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return null
            return outputs.firstOrNull { isHeadphoneType(it.type) }?.id
        }

        override fun registerDisconnectCallback(deviceId: Int, onDisconnected: () -> Unit) {
            unregisterDisconnectCallback()
            val manager = audioManager ?: return
            val callback = object : AudioDeviceCallback() {
                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                    if (removedDevices.any { it.id == deviceId }) {
                        unregisterDisconnectCallback()
                        onDisconnected()
                    }
                }
            }
            activeCallback = callback
            manager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }

        override fun unregisterDisconnectCallback() {
            val callback = activeCallback ?: return
            activeCallback = null
            runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
        }

        private fun isHeadphoneType(type: Int): Boolean {
            if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                type == AudioDeviceInfo.TYPE_USB_HEADSET
            ) {
                return true
            }
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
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

        override fun start(
            initialVolume: Float,
            preferredDeviceId: Int?,
            allowRingtoneFallback: Boolean,
        ): Boolean {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attributes)
                .build()
            focusRequest = request
            audioManager?.requestAudioFocus(request)

            val preferredDevice = findOutputDevice(preferredDeviceId)
            val candidateUris = resolveCandidateUris()

            if (candidateUris.isNotEmpty() &&
                startWithMediaPlayer(candidateUris, attributes, initialVolume, preferredDevice)
            ) {
                return true
            }
            if (allowRingtoneFallback &&
                candidateUris.isNotEmpty() &&
                startWithRingtone(candidateUris, attributes, initialVolume)
            ) {
                return true
            }
            if (startWithRawFallback(R.raw.alarm_harmonic_loop, attributes, initialVolume, preferredDevice)) {
                return true
            }

            stopAndRelease()
            return false
        }

        private fun findOutputDevice(preferredDeviceId: Int?): AudioDeviceInfo? {
            if (preferredDeviceId == null) return null
            return audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.firstOrNull { it.id == preferredDeviceId }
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
            preferredDevice: AudioDeviceInfo?,
        ): Boolean {
            for (uri in uris) {
                var candidate: MediaPlayer? = null
                try {
                    candidate = MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(context, uri)
                        if (preferredDevice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            setPreferredDevice(preferredDevice)
                        }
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

        private fun startWithRawFallback(
            rawResId: Int,
            attributes: AudioAttributes,
            initialVolume: Float,
            preferredDevice: AudioDeviceInfo?,
        ): Boolean {
            var candidate: MediaPlayer? = null
            return try {
                val afd = context.resources.openRawResourceFd(rawResId) ?: return false
                afd.use { descriptor ->
                    candidate = MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(
                            descriptor.fileDescriptor,
                            descriptor.startOffset,
                            descriptor.length,
                        )
                        if (preferredDevice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            setPreferredDevice(preferredDevice)
                        }
                        isLooping = true
                        prepare()
                        setVolume(initialVolume, initialVolume)
                        start()
                    }
                }
                mediaPlayer = candidate
                true
            } catch (_: Exception) {
                runCatching { candidate?.reset() }
                runCatching { candidate?.release() }
                false
            }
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
                }
            }
            return false
        }

        override fun clearPreferredDevice() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { mediaPlayer?.setPreferredDevice(null) }
            }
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
            } finally {
                mediaPlayer = null
            }

            try {
                ringtone?.stop()
            } catch (_: Exception) {
            } finally {
                ringtone = null
            }

            try {
                focusRequest?.let { request ->
                    audioManager?.abandonAudioFocusRequest(request)
                }
            } catch (_: Exception) {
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
            }
        }

        override fun cancel() {
            try {
                vibrator?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val START_VOLUME = 0.1f
        const val TARGET_VOLUME = 1.0f
        const val FADE_DURATION_MS = 6_000L
        const val FADE_STEPS = 30
        const val DISCONNECT_RAMP_THRESHOLD = 0.7f
        const val DISCONNECT_RAMP_DURATION_MS = 3_000L
        const val DISCONNECT_RAMP_STEPS = 15
        private val ALARM_VIBRATION_PATTERN = longArrayOf(0L, 500L, 350L, 500L, 800L)
    }
}
