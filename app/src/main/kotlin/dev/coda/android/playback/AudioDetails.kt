package dev.coda.android.playback

import android.os.Bundle
import dev.coda.core.cache.CacheRules
import dev.coda.core.playback.*

/** What the Now Playing format chip needs, gathered on the main thread; no URLs, tokens or hostnames. */
data class AudioDetailsInput(
    val serverSuffix: String?,
    /** Null when only the item's metadata is known (nothing plays, e.g. at the queue's end): nothing streams. */
    val source: TrackSource?,
    val engine: EngineDetails?,
    /** The server's song bitRate in kbps (`getSong`), used only when the decoder reports none (Ogg Opus originals). */
    val serverBitRateKbps: Int? = null,
    /** The server's bit depth and sample rate of the original. */
    val bitDepth: Int? = null,
    val sampleRateHz: Int? = null,
) {
    companion object {
        /** From the current item's extras alone (the keys [QueueMediaItems] and [CodaPlayer.mediaItem] write). */
        fun ofMetadata(extras: Bundle) = AudioDetailsInput(extras.getString("formatName"), source = null, engine = null,
            serverBitRateKbps = extras.intOrNull("bitRate"), bitDepth = extras.intOrNull("bitDepth"), sampleRateHz = extras.intOrNull("sampleRate"))
    }
}

/** An item's number extra; null where it has none. */
internal fun Bundle.intOrNull(key: String): Int? = if (containsKey(key)) getInt(key) else null

/** Pure formatting of the chip text, so it is unit-testable. */
object AudioDetailsFormat {
    fun codecName(mime: String?): String? = when (mime) {
        null -> null
        "audio/flac" -> "FLAC"; "audio/opus" -> "Opus"; "audio/vorbis" -> "Vorbis"; "audio/mpeg" -> "MP3"
        "audio/mp4a-latm" -> "AAC"; "audio/alac" -> "ALAC"; "audio/raw" -> "PCM"
        else -> mime.removePrefix("audio/")
    }

    /** True when this is an Opus transcode; decoded codec evidence beats the source/filename (a server may ignore format=opus). */
    fun isOpusTranscode(input: AudioDetailsInput): Boolean {
        val codec = codecName(input.engine?.codecMime)
        return input.source?.transcodeFormat != null && (codec == null || codec == "Opus")
    }

    /**
     * Bitrate in kbps: the decoder's value, else 128 for an Opus transcode (Ogg Opus reports none, streamed or cached), else the
     * server's own bitRate for the song (Ogg Opus originals report none either). The server's value describes the
     * original, so a transcode never uses it. A missing or zero server value is no value.
     */
    fun bitrateKbps(input: AudioDetailsInput): Int? {
        input.engine?.bitrate?.let { return (it + 500) / 1000 }
        // A server that ignored format=opus may have stored the original under .opus: only trust 128 for Opus.
        if (isOpusTranscode(input)) return 128
        return input.serverBitRateKbps?.takeIf { it > 0 }
    }

    // WAV and AIFF decode to raw PCM: the file type names them, also where the server sent one for an Opus request.
    private fun codec(input: AudioDetailsInput) = (codecName(input.engine?.codecMime)?.let { if (it == "PCM") input.serverSuffix?.uppercase() ?: it else it }
        ?: if (input.source?.transcodeFormat != null) "Opus" else input.serverSuffix?.uppercase() ?: "Unknown")
        .let { if (it == "AIF") "AIFF" else it }

    private fun isLossless(codec: String) = codec == "PCM" || codec.lowercase() in CacheRules.LOSSLESS_SUFFIXES

    /** 44100 as "44.1", 96000 as "96". */
    private fun khz(hz: Int): String = java.math.BigDecimal(hz).movePointLeft(3).stripTrailingZeros().toPlainString()

    /**
     * The file that plays (BP-U-72): lossless as codec, bit depth and kHz ("FLAC 24/96"; "FLAC 44.1 kHz" without a depth),
     * lossy as codec and kbps ("MP3 320", "Opus 128"). Just the codec when those values are unknown.
     */
    fun playingFormat(input: AudioDetailsInput): String {
        val codec = codec(input)
        val values = if (isLossless(codec)) input.sampleRateHz?.takeIf { it > 0 }?.let(::khz)
            ?.let { khz -> input.bitDepth?.takeIf { it > 0 }?.let { "$it/$khz" } ?: "$khz kHz" } else bitrateKbps(input)?.toString()
        return listOfNotNull(codec, values).joinToString(" ")
    }

    /** Whether the song plays from a stream, not from a file on the phone. */
    fun streams(input: AudioDetailsInput): Boolean = input.source is TrackSource.Remote

    /** [playingFormat] for TalkBack: "FLAC, 24 bit, 96 kilohertz", "Opus, 128 kilobits per second, streaming". */
    fun playingFormatSpoken(input: AudioDetailsInput): String {
        val codec = codec(input)
        val values = if (isLossless(codec)) input.sampleRateHz?.takeIf { it > 0 }?.let(::khz)
            ?.let { khz -> listOfNotNull(input.bitDepth?.takeIf { it > 0 }?.let { "$it bit" }, "$khz kilohertz") }
            else bitrateKbps(input)?.let { listOf("$it kilobits per second") }
        return (listOf(codec) + values.orEmpty() + listOfNotNull("streaming".takeIf { streams(input) })).joinToString(", ")
    }
}

/** Process-wide read access for the UI: the playback service lives in the same process as the screens. */
object AudioDetailsHub {
    @Volatile var provider: (() -> AudioDetailsInput?)? = null
    /** Main thread only (the engine's player is main-thread bound). */
    fun snapshot(): AudioDetailsInput? = provider?.invoke()
}
