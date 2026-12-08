package com.taptimer.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes and plays a short crisp chime on timer start, plus optional haptic feedback.
 */
class ChimePlayer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Plays a short two-note chime (~220ms) on the media audio stream.
     */
    fun playStartChime() {
        scope.launch {
            val samples = generateChimePcm()
            val bufferBytes = samples.size * 2
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(samples, 0, samples.size)
                track.play()
                delay(CHIME_DURATION_MS + 60L)
                track.stop()
            } catch (_: IllegalStateException) {
                // Ignore if audio focus or device output is unavailable
            } finally {
                track.release()
            }
        }
    }

    /**
     * Triggers a subtle haptic pulse when [enabled] is true.
     */
    @Suppress("DEPRECATION")
    fun triggerHaptic(enabled: Boolean) {
        if (!enabled) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val CHIME_DURATION_MS = 220L
        private const val NOTE_1_HZ = 1046.50 // C6
        private const val NOTE_2_HZ = 1318.51 // E6

        internal fun generateChimePcm(): ShortArray {
            val totalSamples = (SAMPLE_RATE * CHIME_DURATION_MS / 1000L).toInt()
            val splitSample = (totalSamples * 0.42).toInt()
            val fadeSamples = (SAMPLE_RATE * 0.008).toInt().coerceAtLeast(1)
            val output = ShortArray(totalSamples)

            for (i in 0 until totalSamples) {
                val freq = if (i < splitSample) NOTE_1_HZ else NOTE_2_HZ
                val localIdx = if (i < splitSample) i else (i - splitSample)
                val localLen = if (i < splitSample) splitSample else (totalSamples - splitSample)

                val t = localIdx.toDouble() / SAMPLE_RATE
                val attack = (localIdx.toDouble() / fadeSamples).coerceIn(0.0, 1.0)
                val release = ((localLen - localIdx).toDouble() / fadeSamples).coerceIn(0.0, 1.0)
                val decay = exp(-t * 14.0)
                val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * (freq * 2.0) * t)
                val sample = (wave * attack * release * decay * 0.45 * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                output[i] = sample.toShort()
            }
            return output
        }
    }
}
