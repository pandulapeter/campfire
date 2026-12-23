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

/**
 * One stroke the reader drew on a line of lyrics, or on a tab, a grid, or notation ([DrawnRun]) (`{x_campfire_mark}`), kept
 * in the song's file above the line, or right above the start line of the run (`documentation/DRAWING_FORMAT.md`).
 *
 * @param position What it hangs from, counted from 0 in what [anchor] says, so that it follows the words or the music
 *   wherever they are laid out; past the end of what was cut shorter since is its end.
 * @param path The stroke's points, an x and a y each in turn, in hundredths of the size of the lyrics' font, from the point
 *   [anchor] says, x growing rightwards whatever the line's direction, and y downwards. Never empty; a single point is a dot.
 * @param reach Where a stroke drawn along several of them ends, null for one that keeps its shape wherever it is drawn.
 * @param fall Where a stroke drawn over several lines of lyrics ends, null for one that keeps its height wherever it is drawn.
 *   With one that names no character, y is counted from the baseline of the first row of its line, whichever its own is in.
 * @param isOnChord Whether the stroke marks the name of the chord at [position]: y is counted from what the chords' names stand
 *   on, and it is drawn only where they are.
 */
public data class LyricMark(
    val tool: Tool,
    val color: Color,
    val position: Int,
    val path: List<Int>,
    val reach: Reach? = null,
    val anchor: Anchor = Anchor.CHARACTER,
    val fall: Fall? = null,
    val isOnChord: Boolean = false,
) {

    /** What a stroke hangs from, by the attribute ([id]) its place is written in, a stored value. */
    public enum class Anchor(public val id: String) {

        /** A character of a line's words ([ChordProLine.Lyrics.text]), its path counted from where it starts, on the words' baseline. */
        CHARACTER("at"),

        /**
         * A note of a tab or of notation, in the order they are written ([DrawnRunPlaces]), notes sounded together being one:
         * the path is counted from its centre, that of the topmost of a tab's.
         */
        NOTE("note"),

        /** A bar of a grid, in the order they are written, empty ones and a strum row's too: from the centre of its box. */
        BAR("bar"),

        /**
         * A written line of a tab, a grid, or notation that has none of the above (chord names over words in a tab, LilyPond),
         * blank ones not counted: from the start of the line, halfway up it.
         */
        LINE("line"),
    }

    /**
     * What a stroke was drawn along, a line under some words, a highlighter's over them, or a circle around some notes: from
     * [LyricMark.position] to the one of its [anchor] at [position], which was [distance] hundredths of the font's size to the
     * right of it (to the left where negative) as it was drawn. Wherever the two stand now, the stroke is stretched between
     * them and broken where the line is.
     */
    public data class Reach(
        val position: Int,
        val distance: Int,
    )

    /**
     * What a stroke was drawn down over, a circle around some lines of lyrics or a bracket beside a verse: from the line it
     * hangs from to the one [lines] lines of lyrics further down in its section, blank ones not counted, whose last row stood
     * [distance] hundredths of the font's size under the first row of its own as it was drawn, baseline to baseline. One around
     * words of both lines goes from the row of its own character to that of the one [position] characters into the last line
     * instead, so that it stays around them where the lines wrap. Wherever the rows are now, the stroke is stretched between the
     * two and drawn on each line it is over.
     */
    public data class Fall(
        val lines: Int,
        val distance: Int,
        val position: Int? = null,
    )

    /** What drew the stroke, by the [id] the file names it by, a stored value. */
    public enum class Tool(public val id: String) {
        PEN("pen"),
        HIGHLIGHTER("highlighter"),
    }

    /** The stroke's colour by name rather than by value, so that whoever draws it picks one that reads on their background. */
    public enum class Color(public val id: String) {
        RED("red"),
        YELLOW("yellow"),
        GREEN("green"),
        BLUE("blue"),
    }

    public companion object {
        /** The most points a stroke is read with, so that a damaged file cannot make a page draw forever: a longer one is none. */
        public const val MAX_POINT_COUNT: Int = 2_000

        /** The most lines of lyrics a stroke is read as going down over, more than any page shows, for the same reason. */
        public const val MAX_FALL_LINES: Int = 200
    }
}
