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

import com.pandulapeter.campfire.chordpro.svg.SvgSource

/**
 * An `<img>` tag of a line of lyrics: a picture drawn at [position] of its text, which holds nothing in its place, so that
 * whatever counts the line's characters (its chords, its formatting, the strokes drawn on it) counts the same with it.
 *
 * It is the library file [src], or the song's own [svg], which only a picture named by [id] ever is. The song says what an
 * id names (`ChordProSongPictures`), so a line read apart from its song has the [id] alone, and so has one whose id
 * names nothing; neither is drawn.
 *
 * [width] and [height] are the size asked for, each null where the tag leaves it to the other and to the picture's own,
 * and [scaleX] and [scaleY] multiply what they make. [dx] and [dy] move it to the right and up from where it stands, its
 * foot on the baseline. [advance] is the room it takes in the line (its width and [dx] where it is null), in which
 * [alignment] places it, and [lineHeight] the room it takes above the baseline (its height and [dy]).
 *
 * [size] is what the picture itself is, null until whoever draws the line has read it: a file is none of the song's text.
 */
public data class InlinePicture(
    val position: Int,
    /** Whether the chords at [position] are written after it, and so stand over the words that follow rather than over it. */
    val isBeforeChords: Boolean = false,
    val id: String? = null,
    val src: String? = null,
    val svg: SvgSource? = null,
    val width: InlineLength? = null,
    val height: InlineLength? = null,
    val scaleX: Double = 1.0,
    val scaleY: Double = 1.0,
    val dx: InlineLength? = null,
    val dy: InlineLength? = null,
    val advance: InlineLength? = null,
    val lineHeight: InlineLength? = null,
    val alignment: ImageAlignment? = null,
    val size: Size? = null,
) {
    /** The size of a picture in its own pixels, each a point where nothing asks for another size. */
    public data class Size(val width: Float, val height: Float)
}

/** A length in a line of text, below 0 where it is an offset the other way. */
public sealed interface InlineLength {

    /** In points, of which ChordPro's text is 12 high. */
    public data class Points(val points: Double) : InlineLength

    /** In the size of the text the line is drawn in. */
    public data class Ems(val ems: Double) : InlineLength
}
