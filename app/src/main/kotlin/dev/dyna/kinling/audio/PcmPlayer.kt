package dev.dyna.kinling.audio

import android.media.*
import android.os.Handler
import android.os.HandlerThread

/** Static mono PCM on every ABI. The mixer consumes a complete clip while this thread sleeps. */
class PcmPlayer : AutoCloseable {
    private val thread = HandlerThread("Kinling chimes").apply { start() }
    private val handler = Handler(thread.looper)
    private val clips = arrayOfNulls<ShortArray>(Cue.entries.size)
    private var voice: AudioTrack? = null

    private fun drop() {
        runCatching { voice?.release() }
        voice = null
    }

    fun play(cue: Cue) {
        handler.post {
            drop()
            try {
                val pcm =
                    clips[cue.ordinal] ?: CozySynth.render(cue).also { clips[cue.ordinal] = it }
                val track =
                    AudioTrack.Builder()
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(CozySynth.rate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(pcm.size * 2)
                        .build()
                voice = track
                if (track.write(pcm, 0, pcm.size) == pcm.size) track.play() else drop()
            } catch (_: RuntimeException) {
                drop()
            }
        }
    }

    fun silence() {
        handler.removeCallbacksAndMessages(null)
        handler.post { drop() }
    }

    override fun close() {
        silence()
        thread.quitSafely()
    }
}
