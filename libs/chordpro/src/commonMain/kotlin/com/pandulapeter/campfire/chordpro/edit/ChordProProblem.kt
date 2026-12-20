/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

/**
 * Something of a ChordPro text that a reader of backing styles, grids, or tabs passes over or plays otherwise than written, or
 * that ChordPro rejects and Campfire reads as the writer meant it,
 * found by [ChordProProblems]: its [kind] and the [range] of the whole text it stands on (inclusive at both ends, as an
 * [IntRange] is), never empty.
 */
public data class ChordProProblem(val kind: Kind, val range: IntRange) {

    public enum class Kind {
        /** A backing track's instrument Campfire does not play (the instrument word): the track is muted. */
        UNKNOWN_INSTRUMENT,

        /**
         * The instrument of a tune's `{x_campfire_tune}` (its name) Campfire plays no melody on, a drum among them: the
         * melody is heard on [com.pandulapeter.campfire.chordpro.grid.ChordProTunes.DEFAULT_INSTRUMENT].
         */
        UNKNOWN_TUNE_INSTRUMENT,

        /** A step of a backing track this version cannot read (the step): it is heard as a rest. */
        UNREADABLE_STEP,

        /**
         * A bar of a backing track whose steps do not divide into its style's [resolution][com.pandulapeter.campfire.chordpro.backing.BackingStyle.resolution]
         * (the bar's steps): the step grid can only play it as written, never edit it.
         */
        BAR_OFF_RESOLUTION,

        /**
         * A style's `time` attribute (the attribute) naming a meter none of its tracks' bars divide into, wherever the
         * meter is cut: its bars are marked here rather than each of them.
         */
        METER_NOT_FILLED,

        /**
         * A style's `requires` attribute (the attribute) naming a feature this version does not know: the style is read
         * only and plays as the automatic one ([com.pandulapeter.campfire.chordpro.backing.BackingStyle.needsNewerVersion]).
         */
        NEEDS_NEWER_VERSION,

        /** A style's `time` attribute (the attribute) naming no meter: the style is read as written for 4/4. */
        UNREADABLE_METER,

        /** A track line that writes no track (its value), having no instrument before a colon: nothing of it plays. */
        UNREADABLE_TRACK,

        /** A track or fill line outside every style block (the line), which belongs to no style: nothing of it plays. */
        LINE_OUTSIDE_STYLE,

        /** A cell of a grid naming no chord, or a cell of a strum row no stroke (the cell): it plays as silence. */
        UNREADABLE_CELL,

        /** A `|:` (the bar line) no `:|` closes before its grid ends: the bars after it are played once. */
        REPEAT_LEFT_OPEN,

        /**
         * A `:|` (the bar line) with no `|:` before it in its grid, outside a volta's endings: it goes back to the start,
         * or to just after the repeat before it, which a chart rarely means.
         */
        REPEAT_WITHOUT_START,

        /**
         * Text after a grid line's last bar holding a count among other words (`x2 fast`, `fast x2`), which the playback
         * reads as no count: the line is played once.
         */
        COUNT_WITH_TEXT,

        /**
         * A word of a section's or a tab's start other than its label (the word: `twice`, `foo="x"`), for which ChordPro
         * drops the label: Campfire keeps it.
         */
        STRAY_ATTRIBUTE,

        /**
         * A quote of an environment's start or a `{chorus}` that nothing closes (from the quote to the value's end), for
         * which ChordPro reads nothing of the value: Campfire reads it to the end.
         */
        UNCLOSED_QUOTE,

        /**
         * A grid's shape of no cells (the shape: `0`, `shape="0"`, `noshape`), for which ChordPro drops the whole start
         * line: Campfire keeps its label, the grid having no shape.
         */
        GRID_SHAPE_WITHOUT_CELLS,

        /**
         * A grid bar (its cells) of another count of cells than most of its grid's, which does not divide the beats of
         * its meter evenly (`| G . . . . . C |` among bars of eight in 4/4): its cells are played evenly spread, off the
         * beat, which a chart rarely means.
         */
        UNEVEN_BAR,

        /**
         * A lyric section sung over a grid (its `{x_campfire_over}`, else its start line) whose chords are not the bars it
         * plays (`grid/`'s `LyricSection.isMatched`): it plays, but none of its chords lights while it is heard.
         */
        SUNG_CHORDS_UNMATCHED,

        /**
         * A grid's start line labelling it `none` (`grid/`'s `SungOverDirectives.isReserved`), the word
         * `{x_campfire_over: none}` sings a section over nothing by: the grid plays at its own place, but no section is
         * ever sung over it by that name.
         */
        RESERVED_GRID_LABEL,

        /**
         * An `{x_campfire_over}` naming a grid the text does not hold (the name): nothing plays at the section's place.
         * `none` is never one.
         */
        UNKNOWN_GRID,

        /**
         * A grid's start line (the line) whose name an earlier grid answers to, where a section is sung over that name:
         * the earlier one is played, never this one. Grids no section names may share a name, as a chart's sections do.
         */
        SHADOWED_GRID,

        /**
         * A style's name (the name) where a line names one to play (any `{x_campfire_style}` line: the song's, a grid's, or
         * a sung section's) that is neither a style of the text's own nor one the caller knows (a built-in's id): the
         * automatic style plays in its place.
         */
        UNKNOWN_STYLE,

        /**
         * A style line's name (the name) that an earlier style of the text already has: the earlier one is played and
         * edited by that name, never this one.
         */
        SHADOWED_STYLE,

        /**
         * A style's start line labelling it `none` (`ChordProBacking.isReservedName`), which a style line names no
         * style by: the style is never played by that name.
         */
        RESERVED_STYLE_LABEL,

        /**
         * A bar of a tab (its columns, on every staff line) whose notes fall on no even division of the bar
         * (`tabs/`'s `TabBarLattice`): it plays no notes, only its length and its chords.
         */
        UNREADABLE_TAB_BAR,

        /** A system of a tab (its columns, on every staff line) that runs on past a bar's width with no bar line: none of it plays. */
        TAB_WITHOUT_BAR_LINES,

        /** A bar of a tab (as [UNREADABLE_TAB_BAR]) that only some of its strings have a bar line in: it plays no notes. */
        UNEVEN_TAB_BAR_LINES,

        /**
         * A system of a tab (its first staff line) whose strings no instrument has as many of, so that nothing settles what
         * its notes sound: none of them plays.
         */
        UNSETTLED_TAB_TUNING,

        /**
         * A system of a tab (its first staff line) that names only some of its strings, and not as a standard tuning has
         * them, so that nothing settles what the others sound: none of its notes plays.
         */
        UNNAMED_TAB_STRINGS,

        /**
         * A repeat sign of a tab that is played as a plain bar line (the sign, on every staff line; a volta's number where
         * it is written): a `|:` or `:|` without its pair in its system, or a volta, whose endings are all played in turn.
         */
        PLAIN_TAB_REPEAT,
    }
}
