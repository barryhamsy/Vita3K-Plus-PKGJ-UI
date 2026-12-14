package org.vita3k.emulator.ui.vita

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object VitaSoundEffects {
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    fun playNavigate() {
        if (!enabled) return
        playTone(freqStart = 1120.0, freqEnd = 1380.0, durationMs = 45, volume = 0.16f)
    }

    fun playSelect() {
        if (!enabled) return
        playDualTone(f1 = 880.0, f2 = 1318.5, durationMs = 95, volume = 0.22f)
    }

    fun playBack() {
        if (!enabled) return
        playTone(freqStart = 740.0, freqEnd = 493.88, durationMs = 85, volume = 0.18f)
    }

    fun playLaunch() {
        if (!enabled) return
        playSweep(freqStart = 523.25, freqEnd = 1567.98, durationMs = 340, volume = 0.26f)
    }

    fun playBootChime() {
        if (!enabled) return
        scope.launch {
            runCatching {
                val notes = doubleArrayOf(329.63, 493.88, 659.25, 987.77)
                val totalSamples = (SAMPLE_RATE * 1.15).toInt()
                val pcm = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-t * 2.4) * (1.0 - exp(-t * 28.0))
                    var sum = 0.0
                    for (n in notes.indices) {
                        val delay = n * 0.055
                        if (t >= delay) {
                            sum += sin(2.0 * PI * notes[n] * (t - delay))
                        }
                    }
                    val sample = (sum / notes.size * env * 0.25 * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[i] = sample.toShort()
                }
                writePcm(pcm)
            }
        }
    }

    private fun playTone(freqStart: Double, freqEnd: Double, durationMs: Int, volume: Float) {
        scope.launch {
            runCatching {
                val count = SAMPLE_RATE * durationMs / 1000
                val pcm = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val progress = i.toDouble() / count
                    val freq = freqStart + (freqEnd - freqStart) * progress
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = exp(-progress * 4.5)
                    pcm[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                writePcm(pcm)
            }
        }
    }

    private fun playDualTone(f1: Double, f2: Double, durationMs: Int, volume: Float) {
        scope.launch {
            runCatching {
                val count = SAMPLE_RATE * durationMs / 1000
                val pcm = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val progress = i.toDouble() / count
                    val env = exp(-progress * 3.8)
                    val s = 0.5 * (sin(2.0 * PI * f1 * t) + sin(2.0 * PI * f2 * t))
                    pcm[i] = (s * env * volume * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                writePcm(pcm)
            }
        }
    }

    private fun playSweep(freqStart: Double, freqEnd: Double, durationMs: Int, volume: Float) {
        scope.launch {
            runCatching {
                val count = SAMPLE_RATE * durationMs / 1000
                val pcm = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val progress = i.toDouble() / count
                    val freq = freqStart + (freqEnd - freqStart) * progress * progress
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = sin(PI * progress) * exp(-progress * 1.2)
                    pcm[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                writePcm(pcm)
            }
        }
    }

    private fun writePcm(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val byteLen = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, byteLen))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        Thread.sleep((pcm.size * 1000L / SAMPLE_RATE) + 40L)
        track.stop()
        track.release()
    }
}
