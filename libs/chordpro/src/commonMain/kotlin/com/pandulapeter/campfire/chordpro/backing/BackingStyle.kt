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
 * A backing style: the [tracks] that play along with a grid, as one style block writes them (an
 * `{x_campfire_start_of_style}` line, the `{x_campfire_track}` and `{x_campfire_fill}` lines after it, and an
 * `{x_campfire_end_of_style}` line), named by its `label` attribute and written for a bar of [beats] beats
 * of a [unit] note (its `time` attribute, as `{time}` writes one; 4/4 where it has none). See [ChordProBacking].
 *
 * @param swing How far the off-beat steps are moved later, in hundredths of the way to where a triplet would put them
 *   (its `swing` attribute, written as that share: `swing="0.6"`): 0 is straight, 100 the triplet's long-short. The
 *   off-beats are those of the subdivision the spec's **Swing** rule picks (`ui/backing`'s `swungStepsOf`); a
 *   resolution of none (quarters, triplets) plays straight whatever it says.
 * @param attributes Every other item of the style line (a later version's attribute, a bare word among them), as written
 *   and in order: kept unread, and written back by every writer and every copy, so that no edit of this version destroys
 *   what a later one wrote.
 * @param writtenLines The lines the style is written as (its start line, its track lines as the file holds them, and its
 *   end line, written where the file left the block open), kept only for a style that [needsNewerVersion], which every copy writes verbatim; null for any other.
 * @param otherLines The lines of its block that are neither its start line, a track or fill it reads, nor its end line,
 *   as written, in order: a track or fill line that reads as none (put aside with `#`, or with no header), and a later
 *   version's `x_campfire_` directives and `#` lines inside a closed block, which every copy writes after its tracks.
 */
public data class BackingStyle(
    val name: String,
    val tracks: List<BackingTrack>,
    val beats: Int = DEFAULT_BEATS,
    val unit: Int = DEFAULT_UNIT,
    val swing: Int = STRAIGHT,
    val attributes: List<String> = emptyList(),
    val writtenLines: List<String>? = null,
    val otherLines: List<String> = emptyList(),
) {

    /** The features its `requires` attribute names (`requires="tuplets,velocity"`), which a reader must know to play it. */
    val requiredFeatures: List<String> get() = BackingStyleLines.requiredFeaturesOf(attributes)

    /**
     * Whether its `requires` attribute names a feature this version does not know ([KNOWN_FEATURES]): such a style is kept
     * exactly as written and read only. The step grid cannot edit it, a refit and a regrid leave it alone, every copy
     * writes its [writtenLines], it is never replaced by a built-in's id, and a name naming it is passed over by the
     * player, as one that finds nothing: it plays less, never wrong.
     */
    val needsNewerVersion: Boolean get() = requiredFeatures.any { it !in KNOWN_FEATURES }

    /**
     * Whether this version reads every part of the style: no attribute of the style line ([attributes]), line of its block
     * ([otherLines]), instrument, or step it keeps unread. Only such a style may be replaced by the id of a built-in equal to it, since the id keeps
     * nothing of what this version could not read.
     */
    val isFullyRead: Boolean get() = attributes.isEmpty() && otherLines.isEmpty() && tracks.all { it.isFullyRead }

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
    public fun refitted(beats: Int, unit: Int): BackingStyle = if (needsNewerVersion) this else BackingRefit.style(this, beats, unit)

    /**
     * The style with every track the step grid edits at its [resolution] written at [steps] steps a bar, as the
     * groovebox's steps per beat writes it, so the choice travels with the file as its tracks' steps: a step keeps its
     * time where a new step falls on it, a new step between them is a hold on a melodic track and a rest on a drum (as a
     * coarser track is spread over the grid), and a step whose time the new bar lacks is dropped. A track of an
     * instrument Campfire does not play, one following the strum row, one holding a step this version cannot read, one
     * of no bar, and one whose bars do not divide into the [resolution] are left as written.
     */
    public fun atResolution(steps: Int): BackingStyle = if (needsNewerVersion) this else BackingRegrid.style(this, steps)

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

        /** A style with no `swing` attribute, or one that cannot be read, plays straight. */
        public const val STRAIGHT: Int = 0

        /** The most a style swings: the off-beat where a triplet would put it. */
        public const val MAX_SWING: Int = 100

        /**
         * The features of a `requires` attribute this version knows: none, the attribute being the first release's way
         * for a later one to mark a style that a reader not knowing a feature must not play or edit. A stored value.
         */
        public val KNOWN_FEATURES: Set<String> = emptySet()

        /** The meter a style with no `time` attribute is written for: 4/4. */
        public const val DEFAULT_BEATS: Int = 4
        public const val DEFAULT_UNIT: Int = 4
    }
}

/**
 * One line of a [BackingStyle]: the [instrument] it is played on, as written, and the [name] that tells it apart from
 * another track on the same instrument (`rhythm guitar:`), null where the line names the instrument alone.
 *
 * @param attributes The track's own settings, everything after a ` ;` on its line (`bass: R . 5 . ; octave="-1"`), in
 *   ChordPro's `key="value"` form: room for a later version, which this one keeps verbatim and ignores; null where the
 *   line has no `;`. They are never steps, so they add none and change no bar's subdivision.
 * @param isFill Whether the line is a fill (`{x_campfire_fill: kick: x x X X}`) rather than a track: its [name] and
 *   [instrument] are then the header of the track it fills in for ([fills]). A fill is one bar, played in a section's last
 *   bar before another section begins, in place of that track's bar.
 */
public data class BackingTrack(
    val name: String?,
    val instrument: String,
    val pattern: BackingPattern,
    val attributes: String? = null,
    val isFill: Boolean = false,
) {

    /** The instrument Campfire plays the track on, or null for one it does not know, whose track is muted. */
    val kind: BackingInstrument? get() = BackingInstrument.of(instrument)

    /** Whether this version reads every part of the track: an instrument it plays, steps it reads, and no [attributes]. */
    val isFullyRead: Boolean
        get() = attributes == null && kind != null && (pattern as? BackingPattern.Steps)?.bars.orEmpty().all { bar -> bar.all { it.isEditable } }

    /** Whether this is a fill ([isFill]) of [track]: its header is [track]'s, in any case. */
    public fun fills(track: BackingTrack): Boolean =
        isFill && !track.isFill && instrument.equals(track.instrument, ignoreCase = true) && name.orEmpty().equals(track.name.orEmpty(), ignoreCase = true)

    public companion object {

        /** A fill ([isFill]) of [track], playing [pattern]. */
        public fun fillOf(track: BackingTrack, pattern: BackingPattern): BackingTrack =
            BackingTrack(name = track.name, instrument = track.instrument, pattern = pattern, isFill = true)
    }
}

/** What a [BackingTrack] plays, bar after bar, looped over the grid. */
public sealed interface BackingPattern {

    /** The steps of each bar of a pattern [bars] long (`|` between them), at least one step each, or no bar for silence. */
    public data class Steps(val bars: List<List<BackingStep>>) : BackingPattern

    /** The strokes of the grid's own strum row (`|S`), written `strum`. */
    public data object Strum : BackingPattern
}
