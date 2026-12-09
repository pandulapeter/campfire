/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

/**
 * An accompaniment ready to be placed: its hits rendered and sorted into the beats of its loop, so that the sequencer
 * places a beat's hits as it places the beat, in the beat's own tempo.
 *
 * @param beats The hits of every beat of the loop, in order, each list sorted by its offset into the beat.
 * @param sounds Every sound the loop plays, once each, and those of its muted hits already rendered, which it keeps.
 * @param shortBars The bars lasting fewer than [beatsPerBar] beats, with their beats (`Accompaniment.shortBars`).
 * @param startBar The bar the loop starts at wherever it starts, within [bars] (`Accompaniment.startBar`).
 * @param isPlayedOnce Whether it ends after its last bar rather than going round (`Accompaniment.isPlayedOnce`).
 */
internal class AccompanimentLoop(
    val bars: Int,
    val countInBars: Int,
    val beatsPerBar: Int,
    private val beats: List<List<Hit>>,
    val sounds: Collection<RenderedSound>,
    private val shortBars: Map<Int, Int> = emptyMap(),
    val startBar: Int = 0,
    val isPlayedOnce: Boolean = false,
) {
    /** How many beats the loop's [bar] lasts. */
    fun beatsOfBar(bar: Int) = shortBars[bar]?.takeIf { it in 1 until beatsPerBar } ?: beatsPerBar

    fun hitsOfBeat(bar: Int, beat: Int) = if (beat < beatsPerBar) beats[bar * beatsPerBar + beat] else emptyList()

    /**
     * A hit of the loop, [offsetTicks] into its beat (of `Accompaniment.TICKS_PER_BEAT`), at a [gain] of its own, damped
     * [dampFrames] after it is struck, or never where that is null ([RenderedSound.dampFrameOf]).
     */
    class Hit(
        val offsetTicks: Int,
        val sound: RenderedSound,
        val gain: Float,
        val dampFrames: Int?,
    )
}
