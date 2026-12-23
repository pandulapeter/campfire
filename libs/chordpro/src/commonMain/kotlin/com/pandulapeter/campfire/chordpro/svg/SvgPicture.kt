/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

/**
 * A picture written as SVG, [width] by [height] pixels large, as plain data: its [marks] in the order they are drawn, each
 * placed in the picture by its own transform, and nothing shown past the picture's edges. Read by [SvgPictureReader],
 * which knows a part of SVG and reads nothing of a picture that uses any other.
 */
public class SvgPicture internal constructor(public val width: Float, public val height: Float, public val marks: List<SvgMark>) {

    /**
     * What it takes to draw it, in characters of text: a letter is an outline too, of about [PATH_CHARACTERS] of its
     * path, and so is a dash.
     */
    public val textLength: Int = marks.sumOf { mark ->
        when (mark) {
            is SvgMark.Shape -> MARK_LENGTH + mark.path.length / PATH_CHARACTERS + (mark.stroke?.dashCount ?: 0)
            is SvgMark.Words -> mark.runs.sumOf { MARK_LENGTH + it.text.length }
        }
    }

    private companion object {
        const val PATH_CHARACTERS = 20

        /** What a mark takes apart from its outline: it is placed, colored, and drawn on its own, as a word is measured on its own. */
        const val MARK_LENGTH = 10
    }
}

/** One thing an [SvgPicture] draws, in units of its own that [transform] places in the picture. */
public sealed interface SvgMark {
    public val transform: SvgTransform

    /** An outline ([path], SVG path data with every command and separator written), filled and then stroked. */
    public class Shape internal constructor(
        public val path: String,
        override val transform: SvgTransform,
        public val fill: SvgInk?,
        public val isEvenOdd: Boolean,
        public val stroke: SvgStroke?,
    ) : SvgMark

    /** Words on one baseline from ([x], [y]), placed by [anchor] once they are measured in the typeface they are drawn in. */
    public class Words internal constructor(
        public val runs: List<SvgWordRun>,
        public val x: Float,
        public val y: Float,
        public val anchor: SvgAnchor,
        override val transform: SvgTransform,
    ) : SvgMark
}

/** Words of one look, [dx] units after the run before them and their baseline [dy] units under the text's. */
public class SvgWordRun internal constructor(
    public val text: String,
    public val size: Float,
    public val isBold: Boolean,
    public val isItalic: Boolean,
    public val ink: SvgInk,
    public val dx: Float,
    public val dy: Float,
)

public enum class SvgAnchor { START, MIDDLE, END }

/** What a mark is drawn in: [color] as `0xRRGGBB`, null for the color of the text the picture stands in, [opacity] from 0 to 1. */
public data class SvgInk(val color: Int?, val opacity: Float)

/** The line drawn along an outline, its lengths in the outline's units; [dashes] is empty for an unbroken one. */
public class SvgStroke internal constructor(
    public val ink: SvgInk,
    public val width: Float,
    public val cap: Cap,
    public val join: Join,
    public val miterLimit: Float,
    public val dashes: List<Float>,
    public val dashOffset: Float,
    /** About how many dashes there are along the whole outline, never fewer than are drawn. */
    internal val dashCount: Int = 0,
) {
    public enum class Cap { BUTT, ROUND, SQUARE }

    public enum class Join { MITER, ROUND, BEVEL }
}
