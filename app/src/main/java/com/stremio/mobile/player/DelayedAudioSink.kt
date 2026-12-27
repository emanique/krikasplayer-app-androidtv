package com.stremio.mobile.player

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink

/**
 * The picture and the subtitles follow the position that the sound reports. Reporting it ahead of
 * the truth by [delayUs] makes the sound be heard that much later than the picture.
 */
@UnstableApi
class DelayedAudioSink(sink: AudioSink, private val delayUs: () -> Long) : ForwardingAudioSink(sink) {
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        return if (position == AudioSink.CURRENT_POSITION_NOT_SET) position else position + delayUs()
    }
}
