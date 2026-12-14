/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

/**
 * Hits looped on the click's clock, beside the clicks and placed by them: a backing track as the engine knows it, with no
 * notion of a chord, a grid, or a style. Whoever builds it decides every note; the engine only repeats [bars] bars of
 * [tracks] for as long as the pattern carrying it plays, or plays them once where it [isPlayedOnce].
 *
 * The loop starts at [startBar] (its bar zero unless it names another) with a start or an update from the next bar, so an accompaniment added to a playing
 * click comes in with `Metronome.update(pattern, fromNextBar = true)`, on beat one of the next bar, and moves on a bar at
 * every bar line of the click's. An update from the next beat that brings a loop while one plays keeps the loop's place
 * (its bar, wrapped into the new [bars], and any count-in left), which is how a changed mix, tempo, or step carries on
 * where it was; one bringing a loop where none played starts it at [startBar] from the next beat.
 *
 * @param tracks The parts, each one instrument's hits; they all loop together.
 * @param bars How many bars the loop is long, at least one, each in its span's time signature ([spans]).
 * @param referencePitch A4 in Hz, which every hit's notes sound at.
 * @param countInBars Bars of clicks before the loop starts, sounding whether or not [MetronomePattern.isClickSounding]
 *   is, in the signature's default accents on the beats alone (no subdivision, no muted beat), at the pattern's volume or
 *   at full volume where that is zero; no hit of the loop plays in them. Wanted where nothing counted the player in (a backing started from silence),
 *   not where a click already did. Read only where the loop starts at its bar zero; an update from the next beat to a
 *   playing loop leaves the count-in as it was.
 * @param shortBars The bars of the loop that last fewer beats than the signature's, by their index from 0, each with
 *   its beats (at least one): a chart's two-beat bar in 4/4. Such a bar ends after its beats, the click's next bar line
 *   coming with it, its hits placed from its start as in any bar; one not named, and any of the count-in, lasts a
 *   whole bar. A value outside 1 until the signature's beats is a whole bar too.
 * @param pickupBars The short bars ([shortBars]) that are the end of a bar rather than its start: a tune's pickup. Their
 *   beats are the signature's last, clicked and accented as those, so a pickup and the short last bar before it read as
 *   one bar; a count-in before a loop starting on one is as many beats shorter, the pickup coming in on its last beats.
 * @param isPlayedOnce Whether the loop ends at the end of its last bar rather than going round to bar zero (a song played
 *   to its end, not a style repeated): no hit of a bar after it is placed, its last hits ring on as under a stop made as
 *   that bar line is heard, and the click with it is stopped as `Metronome.stop` stops it, unless its clicks sound
 *   ([MetronomePattern.isClickSounding]), which then play on without the loop, as after an update leaving it out.
 *   `Metronome.accompanimentEnds` counts the end once it is heard. An update from the next beat keeps it (a loop that has
 *   ended stays ended, and one left with fewer bars than the bar heard ends at that beat); a start or an update from the next bar plays it again from [startBar], an update from the next bar
 *   made once the bar line it ends at is rendered doing so at the bar line after, uncounted as an end. It ends at the
 *   end of its last bar in that bar's span's tempo, and the bars after it keep that span's meter and tempo.
 * @param spans The loop's tempo and meter map: each span's first bar, signature, and bpm, the clicks switching to them
 *   at that bar line ([AccompanimentSpan]). Bars before the first span, and every bar where there is none, play in the
 *   pattern's own tempo and time signature, as a loop of one tempo and meter does. A count-in counts in the span of the
 *   bar the loop starts at; a span whose signature is the pattern's clicks its accents, any other its signature's own. A
 *   tick ([AccompanimentHit.tick]) counts every bar's own beats, so a 3/4 bar after a 4/4 one starts at four beats.
 */
public data class Accompaniment(
    val tracks: List<AccompanimentTrack>,
    val bars: Int,
    val referencePitch: Int = 440,
    val countInBars: Int = 0,
    val shortBars: Map<Int, Int> = emptyMap(),
    val pickupBars: Set<Int> = emptySet(),
    val startBar: Int = 0,
    val isPlayedOnce: Boolean = false,
    val spans: List<AccompanimentSpan> = emptyList(),
) {

    /**
     * The span the loop's [bar] plays in: the last of [spans] starting at or before it, or null where none does, the bar
     * then played in the tempo and time signature of the pattern carrying the loop.
     */
    public fun spanAt(bar: Int): AccompanimentSpan? = spans.filter { it.firstBar <= bar }.maxByOrNull { it.firstBar }

    /**
     * Whether any hit of the loop is ever heard: one with notes, at a level above zero, on a track above zero, and on the
     * drums with a key among [InstrumentVoice.DRUM_KEYS]. A note too high for its voice to play still counts.
     */
    val canSound: Boolean
        get() = tracks.any { track -> track.level > 0f && track.hits.any { it.hit.level > 0f && it.hit.canSound() } }

    private fun InstrumentHit.canSound() = when (voice) {
        InstrumentVoice.DRUMS -> (notes + partners.filterNotNull()).any { it in InstrumentVoice.DRUM_KEYS }
        else -> notes.isNotEmpty()
    }

    public companion object {

        /**
         * The resolution [AccompanimentHit.tick] counts in: ticks per click of the bar. Divisible by 2, 3, 4, 5, and 8, and
         * fine enough for a hit moved a few milliseconds off the grid at any tempo the click plays.
         */
        public const val TICKS_PER_BEAT: Int = 480
    }
}
