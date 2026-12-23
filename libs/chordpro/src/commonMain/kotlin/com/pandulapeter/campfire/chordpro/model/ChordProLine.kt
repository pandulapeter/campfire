/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper

/**
 * One line inside a [ChordProBlock.Section].
 */
public sealed interface ChordProLine {

    /**
     * A lyrics line: text with chords anchored at character offsets, and the [formatting] its markup (`<b>`, `<i>`,
     * `<u>`) gave ranges of it, ordered by where they start, then by style. The tags themselves are not part of [text].
     */
    public data class Lyrics(
        val text: String,
        val chords: List<Chord>,
        val formatting: List<Formatting> = emptyList(),
        /**
         * The colour the `{textcolour}` in force where the line stands asks for its words, as `0xRRGGBB`, or null for the
         * reader's own text colour. Like [Chord.color] it is what the file asked for, which whoever draws it may lighten or
         * darken until it reads on their background; the chords keep theirs.
         */
        val color: Int? = null,
        /** What the reader drew on the line, in the order drawn. */
        val marks: List<LyricMark> = emptyList(),
        /** The pictures its `<img>` tags draw within it, by where they stand. */
        val pictures: List<InlinePicture> = emptyList(),
    ) : ChordProLine {

        public data class Chord(
            val position: Int, // offset into text where the chord sits
            val name: String, // "Am7", "N.C.", ...
            val isAnnotation: Boolean, // [*text] annotations: shown like a chord, never transposed
            /**
             * A repeat count or bar line written as text on a chord row (`[G] [C] x4`), see
             * [com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks]. A mark is always an [isAnnotation] too, so
             * whatever skips annotations skips it; it differs only in being shown with the chords rather than the
             * comments, and in standing in the file as its bare text. The [text] it was written in is blank there.
             */
            val isMark: Boolean = false,
            /**
             * The colour the `{chordcolour}` in force where the line stands asks for, as `0xRRGGBB`, or null for the
             * reader's own chord colour. Only a real chord has one: an annotation or a mark is an instruction, which the
             * directive does not speak of. It is what the file asked for, which whoever draws it may lighten or darken
             * until it reads on their background.
             */
            val color: Int? = null,
        )

        /**
         * The characters of [text] from [start] (inclusive) to [end] (exclusive) set in [style], never empty. Ranges of
         * different styles may overlap, and one of a style never overlaps another of the same style, nor touches one of the
         * same [color], which only a [Style.COLOR] has: the colour the markup asks for, as [Chord.color] says it.
         */
        public data class Formatting(
            val start: Int,
            val end: Int,
            val style: Style,
            val color: Int? = null,
        ) {

            public enum class Style { BOLD, ITALIC, UNDERLINE, STRIKETHROUGH, SUPERSCRIPT, SUBSCRIPT, COLOR }
        }
    }

    /**
     * One line inside {start_of_tab}: monospaced, cut at its columns rather than reflowed by its words when it is
     * too wide (see [ChordProTabWrapper]); transposed on the frets, not on the
     * notes. A run of them can sit anywhere inside a section, with lyrics before and after it.
     */
    public data class Tab(
        val text: String,
        /**
         * Whether the tab line before this one in the section was written in the same `{start_of_tab}` environment.
         * A run of tablature is moved as one fingerboard for as long as this holds; a second environment in the same
         * section, even one only a blank line away, is a fingerboard of its own, as it is to the text transposition.
         */
        val continuesEnvironment: Boolean = false,
        /** The label of the `{start_of_tab}` the line was written in (`{start_of_tab: Riff}`), on every line of it. */
        val label: String? = null,
        /**
         * The selector of the `{start_of_tab}` the line was written in, on every line of it: the instrument it is
         * for (`guitar` for `{start_of_tab-guitar}`), with a `!` after it where it is for every instrument but that
         * one, or null for a tab written for everybody: the staff's instrument to its retuning, and who reads it
         * ([com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals.holds]).
         */
        val selector: String? = null,
        /**
         * What the reader is told about how the run this line starts was moved to their instrument, on the first line
         * of a run only, and only on a song the transposition moved for a [TabPlayer]. See [TabNotice].
         */
        val notice: TabNotice? = null,
        /**
         * Which `{start_of_tab}` of the song the line was written in, counted from 0 in the order the file writes them
         * (one holding no line counts none), as [Grid.environment] counts grids: what names a tab played
         * (`tabs/`'s `ChordProTabPlayback`).
         */
        val environment: Int = 0,
        /**
         * Whether the tab plays at its place in the song, on every line of it: true unless an `{x_campfire_tab:
         * play="false"}` line inside its block leaves it out.
         */
        val isPlayed: Boolean = true,
        /**
         * The style the first `{x_campfire_style}` line inside its block naming one names, as a writer writes a name, on
         * every line of it, or null: what the band under the tab plays.
         */
        val style: String? = null,
        /** The strokes drawn on the tab, on its first line alone ([runMarks]). */
        val marks: List<LyricMark> = emptyList(),
    ) : ChordProLine

    /** One line inside {start_of_grid}: tokens separated by whitespace. */
    public data class Grid(
        val tokens: List<GridToken>,
        /** The label of the `{start_of_grid}` the line was written in, on every line of it. */
        val label: String? = null,
        /**
         * Which `{start_of_grid}` of the song the line was written in, counted from 0 in the order the file writes them,
         * whatever blank lines, directives, or sections stand among its lines: what tells one grid from the next where
         * the song is cut into runs and sections (`grid/`'s `ChordProGrids`).
         */
        val environment: Int = 0,
        /** The line's place among the lines of its grid environment, from 0, strum rows counted and blank lines not. */
        val line: Int = 0,
        /**
         * Whether an `{x_campfire_hidden}` line inside its block hides it, on every line of it: a progression a lyric section
         * is sung over, neither drawn nor played at its own place.
         */
        val isHidden: Boolean = false,
        /** The strokes drawn on the grid, on its first line alone ([runMarks]). */
        val marks: List<LyricMark> = emptyList(),
    ) : ChordProLine

    /**
     * One line inside an environment ChordPro hands to another program (`{start_of_abc}`, `{start_of_ly}`,
     * `{start_of_svg}`), kept exactly as written: that program's notation, which has no chords, markup, or definitions
     * to this module however much of it looks like them (ABC's `"G"` and `[CEG]`). Inside an explicit section such an
     * environment is a run of that section's lines, anywhere else a section of its own. `{start_of_textblock}` is prose
     * and gives [Lyrics] instead.
     */
    public data class Verbatim(
        val text: String,
        /** The environment the line was written in, lowercase: `abc`, `ly`, or `svg`. */
        val environment: String,
        /**
         * The selector of the `{start_of_…}` the line was written in (`piano` for `{start_of_abc-piano}`), on every line
         * of it, read as a tab's is ([Tab.selector]).
         */
        val selector: String? = null,
        /**
         * For a line of an `abc` run, which `{start_of_abc}` of the song holding a line it was written in, counted from 0
         * in file order ([com.pandulapeter.campfire.chordpro.grid.PlayableTune.environment]); null for `ly` and `svg`.
         */
        val tune: Int? = null,
        /** Which such environment of the song holding a line it was written in, whatever program it is for, counted from 0 in file order. */
        val block: Int = 0,
        /**
         * What its `{start_of_svg}` says of the picture (`id=fermata scale=2`), on every line of it, and nothing for the other
         * environments. The lines before the `<svg` say the same, and are lines like the others.
         */
        val options: Map<String, String> = emptyMap(),
        /** The strokes drawn on the block, on its first line alone ([runMarks]). */
        val marks: List<LyricMark> = emptyList(),
    ) : ChordProLine

    /** An empty line inside an environment. */
    public data object Blank : ChordProLine
}

public sealed interface GridToken {

    public data class Bar(val text: String) : GridToken // "|", "||", "|.", "|:", ":|", ":|:", voltas such as "|1" and ":|2>", the "|S" or "|s" a strum row opens with

    public data class Chord(val name: String) : GridToken // "Am", or "C~G" for several chords in one cell

    public data object Beat : GridToken // "."

    public data class Repeat(val text: String) : GridToken // "%" (repeat previous cell), "%%"

    /**
     * One cell of a strum row (`|S dn up |`): the strokes [text] writes, joined by `~` where the cell holds several, and what
     * each of the [strokes] is, null for a part of the cell nothing is struck on.
     */
    public data class Strum(val text: String, val strokes: List<GridStroke?>) : GridToken

    public data class Text(val text: String) : GridToken // a margin label before the first bar, a comment after the last one, or a "/" chord position
}
