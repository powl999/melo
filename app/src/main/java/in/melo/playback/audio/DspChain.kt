/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback.audio

import `in`.melo.playback.LoudnessProcessor
import `in`.melo.playback.TransitionFilterProcessor

/**
 * The float processing one player's output runs through: the transition's filters and echo,
 * then loudness, whose limiter holds while a filter or echo could push a peak over full scale.
 */
class DspChain(
    val transition: TransitionFilterProcessor,
    val loudness: LoudnessProcessor,
) {
    private val transitionStage = transition.asFloatAudioProcessor()

    fun configure(sampleRate: Int, channelCount: Int) {
        transitionStage.configure(sampleRate, channelCount)
        loudness.configure(sampleRate, channelCount)
    }

    fun process(block: AudioBlock) {
        transitionStage.process(block)
        loudness.holdLimiter = transition.isFiltering || transition.isEchoing
        loudness.process(block)
    }

    fun flush() {
        transitionStage.flush()
        loudness.flush()
    }

    fun reset() {
        transitionStage.reset()
        loudness.reset()
    }

    /** A new stream starts on this player: loudness moves to its gain without a ramp from the last one. */
    fun onStreamBoundary() = loudness.onStreamBoundary()
}
