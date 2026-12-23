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

import com.pandulapeter.campfire.chordpro.syntax.ChordProColors

/**
 * How a mark of a picture is drawn, each property as its element says it or as the elements around it do. A paint is a
 * color as `0xRRGGBB`, [UNNAMED] where the picture names none, and null for nothing drawn.
 */
internal data class SvgStyle(
    val fill: Int? = UNNAMED,
    val stroke: Int? = null,
    val color: Int = UNNAMED,
    val opacity: Float = 1f,
    val fillOpacity: Float = 1f,
    val strokeOpacity: Float = 1f,
    val isEvenOdd: Boolean = false,
    val strokeWidth: Float = 1f,
    val cap: SvgStroke.Cap = SvgStroke.Cap.BUTT,
    val join: SvgStroke.Join = SvgStroke.Join.MITER,
    val miterLimit: Float = 4f,
    val dashes: List<Float> = emptyList(),
    val dashOffset: Float = 0f,
    val fontSize: Float = 16f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val anchor: SvgAnchor = SvgAnchor.START,
    val isVisible: Boolean = true,
) {

    /** This style inside an element that says [declarations]; throws for one that asks for what the drawing cannot show. */
    fun with(declarations: Map<String, String>): SvgStyle {
        if (declarations.isEmpty()) return this
        UNSUPPORTED.forEach { name -> declarations[name]?.let { if (it.trim().lowercase() !in WITHOUT_EFFECT) throw SvgUnsupportedException() } }
        fun <T> read(name: String, inherited: T, reader: (String) -> T): T {
            val value = declarations[name]?.trim()?.takeIf { it.isNotEmpty() && it != "inherit" } ?: return inherited
            return reader(value)
        }
        val color = read("color", color) { paintOf(it, UNNAMED) ?: UNNAMED }
        val fontSize = read("font-size", fontSize) { lengthOf(it, fontSize, relativeTo = fontSize) }
        return SvgStyle(
            fill = read("fill", fill) { paintOf(it, color) },
            stroke = read("stroke", stroke) { paintOf(it, color) },
            color = color,
            // Not inherited but applied to all an element holds, which for marks that do not overlap is each of them fainter.
            opacity = opacity * (declarations["opacity"]?.let(::opacityOf) ?: 1f),
            fillOpacity = read("fill-opacity", fillOpacity, ::opacityOf),
            strokeOpacity = read("stroke-opacity", strokeOpacity, ::opacityOf),
            isEvenOdd = read("fill-rule", isEvenOdd) { it == "evenodd" },
            strokeWidth = read("stroke-width", strokeWidth) { lengthOf(it, fontSize) },
            cap = read("stroke-linecap", cap) { written -> SvgStroke.Cap.entries.firstOrNull { it.name.lowercase() == written } ?: SvgStroke.Cap.BUTT },
            join = read("stroke-linejoin", join) { written -> SvgStroke.Join.entries.firstOrNull { it.name.lowercase() == written } ?: SvgStroke.Join.MITER },
            miterLimit = read("stroke-miterlimit", miterLimit) { lengthOf(it, fontSize).coerceAtLeast(1f) },
            dashes = read("stroke-dasharray", dashes) { written -> if (written == "none") emptyList() else dashesOf(written) },
            dashOffset = read("stroke-dashoffset", dashOffset) { lengthOf(it, fontSize) },
            fontSize = fontSize,
            isBold = read("font-weight", isBold) { it == "bold" || it == "bolder" || (it.toIntOrNull() ?: 0) >= SEMIBOLD },
            isItalic = read("font-style", isItalic) { it == "italic" || it.startsWith("oblique") },
            anchor = read("text-anchor", anchor) { written -> SvgAnchor.entries.firstOrNull { it.name.lowercase() == written } ?: SvgAnchor.START },
            isVisible = read("visibility", isVisible) { it == "visible" },
        )
    }

    private fun paintOf(value: String, current: Int): Int? {
        val written = value.lowercase()
        return when {
            written == "none" || written == "transparent" -> null
            written == "currentcolor" -> current
            written.startsWith("rgb(") && written.endsWith(')') -> channelsOf(written.substring(4, written.length - 1))
            else -> ChordProColors.parse(written) ?: throw SvgUnsupportedException()
        }
    }

    private fun channelsOf(written: String): Int {
        val channels = written.split(',', ' ').filter { it.isNotEmpty() }.map { channel ->
            val number = channel.removeSuffix("%").toFloatOrNull()?.takeIf { it.isFinite() } ?: throw SvgUnsupportedException()
            (if (channel.endsWith('%')) number * 2.55f else number).toInt().coerceIn(0, 255)
        }
        if (channels.size != 3) throw SvgUnsupportedException()
        return channels.fold(0) { color, channel -> (color shl 8) or channel }
    }

    private fun opacityOf(written: String): Float {
        val value = written.trim()
        val number = value.removeSuffix("%").toFloatOrNull()?.takeIf { it.isFinite() } ?: throw SvgUnsupportedException()
        return (if (value.endsWith('%')) number / 100 else number).coerceIn(0f, 1f)
    }

    private fun dashesOf(written: String): List<Float> {
        val lengths = SvgNumberReader.numbersOf(written.replace("px", "")) ?: throw SvgUnsupportedException()
        // An odd list is gone through twice, and one of nothing but zeros is an unbroken line.
        val dashes = if (lengths.size % 2 == 0) lengths else lengths + lengths
        if (lengths.any { it < 0 } || dashes.size > MAX_DASHES) throw SvgUnsupportedException()
        return if (dashes.all { it == 0f }) emptyList() else dashes
    }

    companion object {
        /** The paint of what the picture gives no color: no `0xRRGGBB`, and not nothing either. */
        const val UNNAMED = -1

        private const val SEMIBOLD = 600
        private const val MAX_DASHES = 32

        /** What changes a picture in a way that is not drawn, unless it is set to one of [WITHOUT_EFFECT]. */
        private val UNSUPPORTED = listOf(
            "filter", "mask", "clip-path", "clip", "marker", "marker-start", "marker-mid", "marker-end", "mix-blend-mode", "font",
            "letter-spacing", "word-spacing", "text-decoration", "baseline-shift", "dominant-baseline", "alignment-baseline",
            "writing-mode", "textLength", "transform-origin", "vector-effect", "paint-order", "stroke-alignment", "animation",
        )
        private val WITHOUT_EFFECT = setOf(
            "", "none", "normal", "auto", "baseline", "alphabetic", "0", "0px", "0em", "inherit",
            // What Inkscape writes out for words that run as any do, and for a fill under its line.
            "lr", "lr-tb", "horizontal-tb", "fill markers stroke", "fill stroke markers", "markers fill stroke",
        )

        /**
         * [value] in pixels, an `em` being [fontSize] and a percentage a part of [relativeTo], which not every length has. What
         * comes of the two is held to the limit of a number written out ([SvgNumberReader.isReadable]).
         */
        fun lengthOf(value: String, fontSize: Float, relativeTo: Float? = null): Float {
            val reader = SvgNumberReader(value.trim())
            val number = reader.number() ?: throw SvgUnsupportedException()
            val unit = value.trim().substring(reader.position).trim().lowercase()
            val length = when (unit) {
                "", "px" -> number
                "pt" -> number * PIXELS_PER_INCH / 72
                "pc" -> number * PIXELS_PER_INCH / 6
                "in" -> number * PIXELS_PER_INCH
                "cm" -> number * PIXELS_PER_INCH / 2.54f
                "mm" -> number * PIXELS_PER_INCH / 25.4f
                "em" -> number * fontSize
                "ex" -> number * fontSize / 2
                "%" -> number / 100 * (relativeTo ?: throw SvgUnsupportedException())
                else -> throw SvgUnsupportedException()
            }
            return if (SvgNumberReader.isReadable(length)) length else throw SvgUnsupportedException()
        }

        private const val PIXELS_PER_INCH = 96f
    }
}
