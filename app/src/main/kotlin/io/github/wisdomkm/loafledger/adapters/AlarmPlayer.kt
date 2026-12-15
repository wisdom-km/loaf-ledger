package io.github.wisdomkm.loafledger.adapters

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import io.github.wisdomkm.loafledger.core.domain.AlarmRing

/** Looping alarm sound and a repeating vibration. Failures fall through to the next sound. */
internal object AlarmPlayer {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audio: AudioManager? = null
    private var focus: AudioFocusRequest? = null

    fun start(context: Context, sound: String, vibrate: Boolean) {
        stop()
        requestFocus(context)
        player = play(context, sound)
        if (vibrate) vibrator = pulse(context)
    }

    fun stop() {
        val current = player
        player = null
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.release() }
        }
        val shaking = vibrator
        vibrator = null
        if (shaking != null) runCatching { shaking.cancel() }
        abandonFocus()
    }

    private fun requestFocus(context: Context) {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        audio = manager
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= 26) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .build()
            focus = request
            runCatching { manager.requestAudioFocus(request) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        }
    }

    private fun abandonFocus() {
        val manager = audio
        audio = null
        if (manager == null) return
        if (Build.VERSION.SDK_INT >= 26) {
            val request = focus
            focus = null
            if (request != null) runCatching { manager.abandonAudioFocusRequest(request) }
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.abandonAudioFocus(null) }
        }
    }

    private fun play(context: Context, sound: String): MediaPlayer? {
        val uris = ArrayList<Uri>()
        if (sound.isNotBlank()) runCatching { Uri.parse(sound) }.getOrNull()?.let { uris.add(it) }
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { uris.add(it) }
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let { uris.add(it) }
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let { uris.add(it) }
        Settings.System.DEFAULT_ALARM_ALERT_URI?.let { uris.add(it) }
        for (uri in uris) {
            val made = runCatching { loop(context, uri) }.getOrNull()
            if (made != null) return made
        }
        return null
    }

    private fun loop(context: Context, uri: Uri): MediaPlayer {
        val created = MediaPlayer()
        try {
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            created.setDataSource(context, uri)
            created.isLooping = true
            created.prepare()
            created.start()
            return created
        } catch (error: Exception) {
            runCatching { created.release() }
            throw error
        }
    }

    private fun pulse(context: Context): Vibrator? {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return null
        if (!vibrator.hasVibrator()) return null
        val pattern = AlarmRing.VIBRATE_PULSE
        val started = runCatching {
            when {
                Build.VERSION.SDK_INT >= 33 -> {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), attrs)
                }
                Build.VERSION.SDK_INT >= 26 -> {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), attrs)
                }
                else -> {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, 0)
                }
            }
        }
        return if (started.isSuccess) vibrator else null
    }
}
