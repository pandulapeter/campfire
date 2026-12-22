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
 * One stroke the reader drew on a line of lyrics (`{x_campfire_mark}`), kept in the song's file above the line.
 *
 * @param position The character of the line's words ([ChordProLine.Lyrics.text]) it hangs from, so that it follows the
 *   words wherever they wrap; past the end of a line cut shorter since is its end.
 * @param path The stroke's points, an x and a y each in turn, in hundredths of the size of the lyrics' font: from where the
 *   character starts, x growing rightwards whatever the line's direction, and from the baseline of its words, y growing
 *   downwards. Never empty; a single point is a dot.
 */
public data class LyricMark(
    val tool: Tool,
    val color: Color,
    val position: Int,
    val path: List<Int>,
) {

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
}
