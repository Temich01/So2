package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile var enabled: Boolean = true

    fun playGunshot(weaponId: String) {
        if (!enabled) return
        val (durationMs, baseFreq, punch) = when (weaponId) {
            "awm" -> Triple(190, 95f, 1.4f)
            "deagle" -> Triple(145, 130f, 1.25f)
            "akr" -> Triple(120, 150f, 1.1f)
            "m4", "famas" -> Triple(100, 190f, 0.95f)
            "p90", "ump45" -> Triple(80, 230f, 0.8f)
            "knife" -> Triple(75, 420f, 0.5f)
            else -> Triple(95, 200f, 0.9f)
        }
        playSynthesizedNoiseBurst(durationMs, baseFreq, punch)
    }

    fun playHitMarker(headshot: Boolean) {
        if (!enabled) return
        if (headshot) {
            playTone(1350f, 75, 0.45f, sweepTo = 920f)
        } else {
            playTone(540f, 45, 0.3f, sweepTo = 320f)
        }
    }

    fun playBombBeep(urgent: Boolean = false) {
        if (!enabled) return
        playTone(if (urgent) 2600f else 2200f, 60, 0.35f)
    }

    fun playPlantTick() {
        if (!enabled) return
        playTone(1450f, 35, 0.25f)
    }

    fun playCaseTick() {
        if (!enabled) return
        playTone(880f, 22, 0.2f, sweepTo = 640f)
    }

    fun playCaseWin(rare: Boolean) {
        if (!enabled) return
        scope.launch {
            playToneSync(523.25f, 90, 0.3f)
            playToneSync(659.25f, 90, 0.3f)
            playToneSync(if (rare) 1046.5f else 783.99f, 220, 0.4f)
        }
    }

    private fun playSynthesizedNoiseBurst(durationMs: Int, baseFreq: Float, punch: Float) {
        scope.launch {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * (18f / (durationMs / 100f)))
                val thump = sin(2.0 * PI * baseFreq * exp(-t * 12f) * t).toFloat()
                val crack = (Random.nextFloat() * 2f - 1f) * env
                val sample = ((thump * 0.65f + crack * 0.55f) * punch * env).coerceIn(-1f, 1f)
                pcm[i] = (sample * Short.MAX_VALUE * 0.65f).toInt().toShort()
            }
            playPcm(pcm, sampleRate)
        }
    }

    private fun playTone(freq: Float, durationMs: Int, volume: Float, sweepTo: Float = freq) {
        scope.launch { playToneSync(freq, durationMs, volume, sweepTo) }
    }

    private fun playToneSync(freq: Float, durationMs: Int, volume: Float, sweepTo: Float = freq) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val progress = i.toFloat() / count
            val f = freq + (sweepTo - freq) * progress
            val env = (1f - progress).pow(1.4f)
            val s = sin(2.0 * PI * f * i / sampleRate).toFloat() * env * volume
            pcm[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        playPcm(pcm, sampleRate)
    }

    private fun playPcm(pcm: ShortArray, sampleRate: Int) {
        runCatching {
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
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 40L)
            track.release()
        }
    }
}
