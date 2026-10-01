package com.finstream.shared.playback

import com.finstream.shared.model.MediaStream

/**
 * Identifies a bitstream by what a hardware decoder actually has to cope with, so a device that
 * chokes on one file can be assumed to choke on every other file encoded the same way. Resolution
 * and bitrate are deliberately excluded: a decoder either implements the profile and level or it
 * does not, and keying on the exact frame size would make the memory useless.
 */
fun MediaStream.decoderSignature(): String? {
    val codec = codec?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
    val profile = profile?.lowercase()?.takeIf { it.isNotBlank() } ?: "any"
    val level = level?.toInt()?.takeIf { it > 0 }?.toString() ?: "any"
    return "$codec:$profile:$level"
}
