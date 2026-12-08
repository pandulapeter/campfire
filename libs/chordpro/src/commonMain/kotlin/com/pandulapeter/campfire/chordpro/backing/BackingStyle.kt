/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

/**
 * A backing style: the [tracks] that play along with a grid, as one `{x_campfire_style}` line and the
 * `{x_campfire_track}` lines after it write them, named by its `name` attribute and written for a bar of [beats] beats
 * of a [unit] note (its `time` attribute, as `{time}` writes one; 4/4 where it has none). See [ChordProBacking].
 */
public data class BackingStyle(
    val name: String,
    val tracks: List<BackingTrack>,
    val beats: Int = DEFAULT_BEATS,
    val unit: Int = DEFAULT_UNIT,
) {

    /**
     * The style as the file holds it once written: what [ChordProBacking.stylesIn] reads back from what
     * [ChordProBacking.withStyle] wrote, which every writer applies first. Whoever holds a style while it is edited
     * holds it normalized, so that comparing it with the file's compares like with like. The rules are in
     * `backing/CLAUDE.md`.
     */
    public fun normalized(): BackingStyle = BackingNormalization.style(this)

    /**
     * The style moved into a bar of [beats] beats of a [unit] note, as the groovebox moves it when its time signature
     * changes: every bar of a pattern keeps its steps a beat, the beats past the new bar's last cut and the ones it gains
     * rests, so the beats both bars share sound as they did. A bar whose steps do not fall evenly on its beats is first
     * spread finer until they do (a hold after a melodic step, a rest after a drum's), and a pattern following the strum
     * row is kept as it is, since the grid's own row says its strokes.
     */
    public fun refitted(beats: Int, unit: Int): BackingStyle = BackingRefit.style(this, beats, unit)

    /**
     * The style with every track the step grid edits at its [resolution] written at [steps] steps a bar, as the
     * groovebox's steps per beat writes it, so the choice travels with the file as its tracks' steps: a step keeps its
     * time where a new step falls on it, a new step between them is a hold on a melodic track and a rest on a drum (as a
     * coarser track is spread over the grid), and a step whose time the new bar lacks is dropped. A track of an
     * instrument Campfire does not play, one following the strum row, one holding a step this version cannot read, one
     * of no bar, and one whose bars do not divide into the [resolution] are left as written.
     */
    public fun atResolution(steps: Int): BackingStyle = BackingRegrid.style(this, steps)

    /** Whether [atResolution] at [steps] would drop a step that sounds (not a rest or a hold), which the grid warns of. */
    public fun dropsSoundingStepAt(steps: Int): Boolean = BackingRegrid.dropsSoundingStep(this, steps)

    /**
     * The steps one bar of the style is cut into where its tracks are drawn and checked together: of the meter's
     * [resolutionsOf], the coarsest that the most tracks divide into (every bar of a track's pattern dividing it), so
     * that a finer track is never squeezed and the grid is no finer than its tracks need. Quarters are chosen only where
     * a bar is written in them, so a style of no step finer than a held chord opens on eighths. A track whose bars do
     * not divide into it can only be played as written.
     */
    public fun resolution(): Int = BackingResolution.of(this)

    public companion object {

        /**
         * The step counts a bar of [beats] beats of a [unit] note may be cut into, coarsest first: quarters where the
         * beat is a quarter note or longer, then eighths, triplets, and sixteenths of a quarter note, those a whole
         * number (six, nine, and twelve in 6/8, where a quarter would fall between the dotted beats), or the beats alone
         * where none is.
         */
        public fun resolutionsOf(beats: Int, unit: Int): List<Int> = BackingResolution.resolutionsOf(beats, unit)

        /** The meter a style with no `time` attribute is written for: 4/4. */
        public const val DEFAULT_BEATS: Int = 4
        public const val DEFAULT_UNIT: Int = 4
    }
}

/**
 * One line of a [BackingStyle]: the [instrument] it is played on, as written, and the [name] that tells it apart from
 * another track on the same instrument (`rhythm guitar:`), null where the line names the instrument alone.
 */
public data class BackingTrack(val name: String?, val instrument: String, val pattern: BackingPattern) {

    /** The instrument Campfire plays the track on, or null for one it does not know, whose track is muted. */
    val kind: BackingInstrument? get() = BackingInstrument.of(instrument)
}

/** What a [BackingTrack] plays, bar after bar, looped over the grid. */
public sealed interface BackingPattern {

    /** The steps of each bar of a pattern [bars] long (`|` between them), at least one step each, or no bar for silence. */
    public data class Steps(val bars: List<List<BackingStep>>) : BackingPattern

    /** The strokes of the grid's own strum row (`|S`), written `strum`. */
    public data object Strum : BackingPattern
}
