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

import com.pandulapeter.campfire.metronome.api.model.AccompanimentSpan

/**
 * An accompaniment ready to be placed: its hits rendered and sorted into the beats of its loop, so that the sequencer
 * places a beat's hits as it places the beat, in the beat's own tempo.
 *
 * @param spans The loop's tempo and meter map, sorted, the first starting at bar zero (`Accompaniment.spans`, the
 *   pattern's own timing where those leave a bar out).
 * @param beats The hits of every beat of the loop, in order, a bar lasting its span's beats, each list sorted by its
 *   offset into the beat.
 * @param sounds Every sound the loop plays, once each, and those of its muted hits already rendered, which it keeps.
 * @param shortBars The bars lasting fewer beats than their span's signature, with their beats (`Accompaniment.shortBars`).
 * @param pickupBars The short bars that are the end of a bar (`Accompaniment.pickupBars`).
 * @param startBar The bar the loop starts at wherever it starts, within [bars] (`Accompaniment.startBar`).
 * @param isPlayedOnce Whether it ends after its last bar rather than going round (`Accompaniment.isPlayedOnce`).
 */
internal class AccompanimentLoop(
    val bars: Int,
    val countInBars: Int,
    val spans: List<AccompanimentSpan>,
    private val beats: List<List<Hit>>,
    val sounds: Collection<RenderedSound>,
    private val shortBars: Map<Int, Int> = emptyMap(),
    private val pickupBars: Set<Int> = emptySet(),
    val startBar: Int = 0,
    val isPlayedOnce: Boolean = false,
) {
    /** The beat of the loop each bar starts at, and the loop's length in beats last. */
    private val barStarts = barStartsOf(spans, bars)

    /** The span the loop's [bar] plays in. */
    fun spanAt(bar: Int) = spans.last { it.firstBar <= bar }

    /** How many beats the loop's [bar] lasts. */
    fun beatsOfBar(bar: Int): Int {
        val whole = spanAt(bar).timeSignature.beats
        return shortBars[bar]?.takeIf { it in 1 until whole } ?: whole
    }

    /** The beat of its signature the loop's [bar] starts at: a pickup's are the signature's last, any other's its first. */
    fun firstBeatOfBar(bar: Int) = if (bar in pickupBars) spanAt(bar).timeSignature.beats - beatsOfBar(bar) else 0

    /**
     * The hits of the [beat]th beat the loop's [bar] lasts, counted from the bar's own first beat: none before it, where a
     * loop taking over in the middle of a bar finds a pickup's beats still ahead.
     */
    fun hitsOfBeat(bar: Int, beat: Int) = if (beat in 0 until barStarts[bar + 1] - barStarts[bar]) beats[barStarts[bar] + beat] else emptyList()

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

    companion object {

        /**
         * The beat of a loop of [bars] each bar starts at, every bar lasting its span's beats in [spans] (sorted, the
         * first at bar zero), followed by the loop's length in beats.
         */
        fun barStartsOf(spans: List<AccompanimentSpan>, bars: Int): IntArray {
            val starts = IntArray(bars + 1)
            var span = 0
            for (bar in 0 until bars) {
                while (span + 1 < spans.size && spans[span + 1].firstBar <= bar) span++
                starts[bar + 1] = starts[bar] + spans[span].timeSignature.beats
            }
            return starts
        }
    }
}
