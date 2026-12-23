/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import kotlinx.serialization.Serializable

/**
 * What the audience screen shows: everything whoever draws it needs, and nothing else. It names no file, no tag, and no
 * link, only what the screen shows, so it can be handed to another process or another device as it is ([AudienceFrames]).
 * The names of the chords and the text are already transposed, notated, and filtered: a receiver never reads ChordPro.
 *
 * @param title The song's title, shown over its first page ([isFirstPage]), and alone on the screen where the page holds
 *   no words at all. With [artist] it also tells one song from the next: pages of one keep to one text size.
 * @param isFirstPage Whether [title] goes over the page, as it does over the song's first where whoever plays wants it there; by the
 *   section, over the first of them.
 * @param isRightToLeft The one direction the whole page is laid out in, the song's rather than the interface's.
 * @param accentColor What the headings and the chords are drawn in, as `0xRRGGBB`, legible on the page's background.
 * @param view What [sections] are shown as: at once where they are the performer's page, or the whole song's, of which only
 *   the [place] played is shown. It is what can be shown rather than what was picked: with no line known to be sung, a song
 *   to be read by the line is sent to be read by the section.
 * @param place Where in [sections] the song is, never null but on a page. The rest of the frame stays as it is while only
 *   this changes, so whoever draws it has the whole song set before it is needed.
 * @param isLight Whether the page is dark words on white. A receiver that does not know it draws light ones on black.
 */
@Serializable
data class AudienceFrame(
    val mode: AudienceMode,
    val title: String,
    val artist: String = "",
    val isFirstPage: Boolean = false,
    val isRightToLeft: Boolean = false,
    val accentColor: Int,
    val isLight: Boolean = false,
    val view: AudienceView = AudienceView.PAGE,
    val place: Place? = null,
    val sections: List<Section> = emptyList(),
) {

    /**
     * A run of the song's lines under its [heading], which a section cut by the page keeps on each of its pages.
     *
     * @param isContinued Whether it is shown with the one before it where the song is shown by the section: another stanza
     *   of the same one, or the words after the name of a solo, which has none of its own.
     */
    @Serializable
    data class Section(
        val heading: String? = null,
        val lines: List<Line> = emptyList(),
        val isContinued: Boolean = false,
    )

    /** The section of index [section] is played, its line of index [line] sung, or null where only the section is known. */
    @Serializable
    data class Place(val section: Int, val line: Int? = null)

    /** One line of the song, [text] with the [chords] over it and the [formatting] its markup gave it. */
    @Serializable
    data class Line(
        val text: String,
        val kind: LineKind = LineKind.LYRICS,
        val chords: List<Chord> = emptyList(),
        val formatting: List<Formatting> = emptyList(),
    )

    @Serializable
    enum class LineKind {

        /** Words that are sung. */
        LYRICS,

        /** Chords with no words under them: a line of them alone, or a grid's row. Always read from the left. */
        CHORDS,

        /** An instruction to the band, never sung. */
        NOTE,
    }

    /** The chord [name] over the character of the line's text at [position], which may be the text's end. */
    @Serializable
    data class Chord(val position: Int, val name: String)

    /** The characters from [start] (inclusive) to [end] (exclusive) set in [style]. */
    @Serializable
    data class Formatting(val start: Int, val end: Int, val style: Style) {

        @Serializable
        enum class Style { BOLD, ITALIC, UNDERLINE }
    }
}
