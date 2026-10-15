package com.finstream.android.core.playback

/**
 * Why a playback backend gave up. The distinction matters because the fallback ladder is only
 * useful for decoder problems: retrying a rejected stream on another backend just delays the
 * error by the length of the ladder and hides the real cause.
 */
enum class PlaybackFailureKind {
    /** No decoder handles the bitstream. Another backend may still manage it. */
    Decoder,

    /**
     * A decoder exists but the stream is beyond its limits. Switching backends would only trade a
     * black screen for a stuttering software decode, so the server has to re-encode instead.
     */
    DecoderOverload,

    /** The server answered, but with an error status. Swapping backends cannot help. */
    Server,

    /** The stream was unreachable: timeout, DNS, connection reset. */
    Network,

    Other,
}

data class PlaybackFailure(
    val kind: PlaybackFailureKind,
    val message: String,
    /** Set only for [PlaybackFailureKind.Server], so the cause is visible without server logs. */
    val httpStatus: Int? = null,
    /**
     * False for a slow first frame. That timeout is not proof the codec is unsupported, and
     * remembering it forces every later play onto a transcode URL.
     */
    val blocklistCodec: Boolean = true,
)
