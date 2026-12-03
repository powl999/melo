/*
 * Copyright (C) 2026 BitChord Project
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 */
package `in`.melo.playback.audio.bitperfect

import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import java.nio.ByteBuffer

/** A delegate sink that records what it is asked to do, for the routing tests. */
@UnstableApi
internal class FakeAudioSink : AudioSink {
    var configuredConfig: AudioSink.AudioSinkConfig? = null
    private var sinkListener: AudioSink.Listener? = null
    var flushed: Boolean = false
    var resetCount: Int = 0
    var discontinuityHandled: Boolean = false
    var playedToEndOfStream: Boolean = false
    var isEndedReturn: Boolean = false
    var hasPendingDataReturn: Boolean = false

    var bytesToConsumePerCall: Int = Int.MAX_VALUE
    var lastHandledBuffer: ByteBuffer? = null

    /** Bytes still unread in the buffer this sink was last handed. */
    var lastHandledRemaining: Int = -1
    var handleBufferCallCount: Int = 0
    var lastPresentationTimeUs: Long = C.TIME_UNSET
    var lastEncodedAccessUnitCount: Int = 0

    var formatSupportReturn: Int = AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
    var supportsFormatReturn: Boolean = true
    var supportsFormatPredicate: ((Format) -> Boolean)? = null

    /**
     * Per-format support level, for delegates that accept some encodings
     * natively and not others. This, rather than [supportsFormatPredicate],
     * is what the sink reads when choosing an output encoding — only
     * SUPPORTED_DIRECTLY means the delegate will really open that track.
     */
    var formatSupportPredicate: ((Format) -> Int)? = null

    override fun setListener(listener: AudioSink.Listener) {
        this.sinkListener = listener
    }

    override fun supportsFormat(format: Format): Boolean {
        return supportsFormatPredicate?.invoke(format) ?: supportsFormatReturn
    }

    override fun getFormatSupport(format: Format): Int =
        formatSupportPredicate?.invoke(format) ?: formatSupportReturn

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long = 0L

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        this.configuredConfig = audioSinkConfig
    }

    override fun play() {}

    override fun handleDiscontinuity() {
        discontinuityHandled = true
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        handleBufferCallCount++
        lastHandledBuffer = buffer
        lastPresentationTimeUs = presentationTimeUs
        lastEncodedAccessUnitCount = encodedAccessUnitCount

        val remaining = buffer.remaining()
        lastHandledRemaining = remaining
        val consume = minOf(remaining, bytesToConsumePerCall)
        buffer.position(buffer.position() + consume)

        return !buffer.hasRemaining()
    }

    override fun playToEndOfStream() {
        playedToEndOfStream = true
    }

    override fun isEnded(): Boolean = isEndedReturn

    override fun hasPendingData(): Boolean = hasPendingDataReturn

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {}

    override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters.DEFAULT

    override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {}

    override fun getSkipSilenceEnabled(): Boolean = false

    override fun setAudioAttributes(audioAttributes: AudioAttributes) {}

    override fun getAudioAttributes(): AudioAttributes? = null

    override fun setAudioSessionId(audioSessionId: Int) {}

    override fun setAuxEffectInfo(auxEffectInfo: AuxEffectInfo) {}

    override fun getAudioTrackBufferSizeUs(): Long = 0L

    override fun enableTunnelingV21() {}

    override fun disableTunneling() {}

    override fun setVolume(volume: Float) {}

    override fun pause() {}

    override fun flush() {
        flushed = true
    }

    override fun reset() {
        resetCount++
        configuredConfig = null
    }

    override fun release() {}
}
