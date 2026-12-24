package jp.androidindielab.rollescape

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val SAMPLE_RATE = 22_050

internal class RollSounds {
    private val tracks = arrayOfNulls<AudioTrack>(RollEvent.entries.size)

    fun prepare() {
        for (event in RollEvent.entries) {
            if (tracks[event.ordinal] == null) tracks[event.ordinal] = createTrack(event)
        }
    }

    fun play(event: RollEvent) {
        val track = tracks[event.ordinal] ?: return
        track.stop()
        track.reloadStaticData()
        track.play()
    }

    fun release() {
        for (index in tracks.indices) {
            tracks[index]?.release()
            tracks[index] = null
        }
    }

    private fun createTrack(event: RollEvent): AudioTrack? {
        val samples = synthesize(event)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: UnsupportedOperationException) {
            return null
        }
        if (track.write(samples, 0, samples.size) == samples.size) return track
        track.release()
        return null
    }

    // Three short synthesized effects: a damped knock, a falling sweep, and a metallic chime.
    private fun synthesize(event: RollEvent): ShortArray {
        val duration = when (event) {
            RollEvent.IMPACT -> 0.09
            RollEvent.FALL -> 0.24
            RollEvent.CLEAR -> 0.34
        }
        return ShortArray((duration * SAMPLE_RATE).toInt()) { index ->
            val time = index.toDouble() / SAMPLE_RATE
            val progress = time / duration
            val wave = when (event) {
                RollEvent.IMPACT -> sin(2 * PI * 124 * time) + 0.4 * sin(2 * PI * 510 * time)
                RollEvent.FALL -> sin(2 * PI * (490 * time - 800 * time * time))
                RollEvent.CLEAR -> sin(2 * PI * 930 * time) + 0.45 * sin(2 * PI * 1470 * time)
            }
            val envelope = (time * 500).coerceAtMost(1.0) * exp(-4.5 * progress) * (1.0 - progress)
            (wave * envelope * 7_500).toInt().toShort()
        }
    }
}
