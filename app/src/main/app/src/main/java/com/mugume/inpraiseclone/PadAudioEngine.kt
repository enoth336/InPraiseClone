package com.mugume.inpraiseclone

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class PadAudioEngine {
    private val sampleRate = 44100
    private var audioTrack: AudioTrack? = null
    @Volatile private var isRunning = false
    @Volatile var masterVolume: Float = 0.7f
    @Volatile var padVolume: Float = 0.6f
    @Volatile var cutoff: Float = 0.5f // 0.0 (warm dark) to 1.0 (bright)
    @Volatile private var targetRootFreq: Double = 0.0
    @Volatile private var currentRootFreq: Double = 0.0
    @Volatile private var padEnabled: Boolean = false

    private val noteNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun setKey(noteIndex: Int?) {
        if (noteIndex == null) {
            padEnabled = false
        } else {
            // Root in C2-B2 range (MIDI 36-47)
            val midiNote = 36 + noteIndex
            targetRootFreq = 440.0 * 2.0.pow((midiNote - 69) / 12.0)
            if (currentRootFreq == 0.0) currentRootFreq = targetRootFreq
            padEnabled = true
        }
    }

    fun start() {
        if (isRunning) return
        isRunning = true

        val bufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.AudioFormatBuilder(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack?.play()

        Thread {
            val buffer = ShortArray(bufferSize / 2)
            var p1 = 0.0; var p2 = 0.0; var p3 = 0.0; var p4 = 0.0; var p5 = 0.0
            var currentGain = 0.0
            var lpL = 0.0
            var lpR = 0.0

            while (isRunning) {
                val targetGain = if (padEnabled) (masterVolume * padVolume).toDouble() else 0.0
                val alpha = 0.015 + (cutoff * 0.25) // simple 1-pole low-pass filter

                var i = 0
                while (i < buffer.size - 1) {
                    currentGain += (targetGain - currentGain) * 0.00025
                    currentRootFreq += (targetRootFreq - currentRootFreq) * 0.0001

                    val f = if (currentRootFreq > 0.0) currentRootFreq else 65.41
                    // Lush worship drone: Sub Root + Root + Fifth + Octave + Detuned Shimmer Octave
                    p1 += (f * 2.0 * PI) / sampleRate
                    p2 += (f * 1.002 * 2.0 * PI) / sampleRate
                    p3 += (f * 1.498 * 2.0 * PI) / sampleRate // Fifth
                    p4 += (f * 2.0 * 2.0 * PI) / sampleRate   // Octave
                    p5 += (f * 2.004 * 2.0 * PI) / sampleRate // Shimmer detune

                    if (p1 > 2 * PI) p1 -= 2 * PI
                    if (p2 > 2 * PI) p2 -= 2 * PI
                    if (p3 > 2 * PI) p3 -= 2 * PI
                    if (p4 > 2 * PI) p4 -= 2 * PI
                    if (p5 > 2 * PI) p5 -= 2 * PI

                    val rawL = (sin(p1) * 0.35 + sin(p2) * 0.25 + sin(p3) * 0.20 + sin(p4) * 0.15 + sin(p5) * 0.05) * currentGain
                    val rawR = (sin(p1) * 0.35 + sin(p2 * 1.001) * 0.25 + sin(p3 * 0.999) * 0.20 + sin(p4) * 0.15 + sin(p5) * 0.05) * currentGain

                    lpL += alpha * (rawL - lpL)
                    lpR += alpha * (rawR - lpR)

                    buffer[i] = (lpL.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                    buffer[i + 1] = (lpR.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                    i += 2
                }
                audioTrack?.write(buffer, 0, buffer.size)
            }
        }.start()
    }

    fun stop() {
        isRunning = false
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
    }
}

private fun AudioFormat.AudioFormatBuilder(sampleRate: Int, channelMask: Int, encoding: Int): AudioFormat {
    return AudioFormat.Builder()
        .setSampleRate(sampleRate)
        .setChannelMask(channelMask)
        .setEncoding(encoding)
        .build()
}
