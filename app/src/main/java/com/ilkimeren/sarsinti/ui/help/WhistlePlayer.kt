package com.ilkimeren.sarsinti.ui.help

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Düdük sesi (12d): kulağın en iyi duyduğu tizlikte (~3,1 kHz) kesik bir ses, alarm ses
 * kanalından en yüksek seste, durdurulana kadar. Telefon hoparlörü gerçek bir düdükten zayıftır.
 */
class WhistlePlayer(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
    private var track: AudioTrack? = null
    private var previousVolume: Int? = null

    val isPlaying: Boolean get() = track != null

    fun start() {
        if (track != null) return
        val onSamples = (SAMPLE_RATE * ON_SECONDS).toInt()
        val totalSamples = (SAMPLE_RATE * (ON_SECONDS + OFF_SECONDS)).toInt()
        val pcm = ShortArray(totalSamples) { i ->
            if (i < onSamples) (sin(2 * PI * FREQUENCY_HZ * i / SAMPLE_RATE) * Short.MAX_VALUE * 0.9).toInt().toShort() else 0
        }
        // Alarm sesini en yükseğe çıkar, durunca eski haline getir (Rahatsız Etmeyin açıksa izin verilmeyebilir).
        previousVolume = audioManager?.getStreamVolume(AudioManager.STREAM_ALARM)
        runCatching {
            audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        }
        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(totalSamples * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        newTrack.write(pcm, 0, totalSamples)
        newTrack.setLoopPoints(0, totalSamples, -1)
        newTrack.play()
        track = newTrack
    }

    fun stop() {
        track?.let {
            runCatching { it.stop() }
            it.release()
        }
        track = null
        previousVolume?.let { volume ->
            runCatching { audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, volume, 0) }
        }
        previousVolume = null
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val FREQUENCY_HZ = 3_150.0
        const val ON_SECONDS = 0.5
        const val OFF_SECONDS = 0.25
    }
}
