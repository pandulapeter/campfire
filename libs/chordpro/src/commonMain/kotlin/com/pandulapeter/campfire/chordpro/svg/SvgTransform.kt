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

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * An SVG transform: a point p lands on (a·pₓ + c·pᵧ + x, b·pₓ + d·pᵧ + y). abc2svg stretches the brace of a grand
 * staff, mirrors inverted decorations and note heads, and turns arpeggios, glissandi, and some decorations, so shapes
 * and music symbols take any; words, which are laid out upright, take only an [isUpright] one.
 */
public data class SvgTransform(
    public val a: Float = 1f,
    public val b: Float = 0f,
    public val c: Float = 0f,
    public val d: Float = 1f,
    public val x: Float = 0f,
    public val y: Float = 0f,
) {
    /** How much it enlarges a length on average, which a stroke's width and a font's size are scaled by. */
    public val scale: Float get() = sqrt(abs(a * d - b * c))

    /** Whether it only moves and enlarges, the one way words can be drawn. */
    public val isUpright: Boolean get() = b == 0f && c == 0f && a == d && a > 0f

    /** This transform applied after [inner], as SVG applies the transforms of nested elements and of one list. */
    public operator fun times(inner: SvgTransform): SvgTransform = SvgTransform(
        a = a * inner.a + c * inner.b,
        b = b * inner.a + d * inner.b,
        c = a * inner.c + c * inner.d,
        d = b * inner.c + d * inner.d,
        x = a * inner.x + c * inner.y + x,
        y = b * inner.x + d * inner.y + y,
    )

    public fun translated(dx: Float, dy: Float): SvgTransform = this * SvgTransform(x = dx, y = dy)

    public fun scaled(sx: Float, sy: Float = sx): SvgTransform = this * SvgTransform(a = sx, d = sy)

    public fun rotated(degrees: Float): SvgTransform {
        val radians = degrees * PI.toFloat() / 180f
        return this * SvgTransform(a = cos(radians), b = sin(radians), c = -sin(radians), d = cos(radians))
    }

    public fun mapX(px: Float, py: Float): Float = a * px + c * py + x

    public fun mapY(px: Float, py: Float): Float = b * px + d * py + y

    public companion object {
        public val IDENTITY: SvgTransform = SvgTransform()

        /**
         * The transforms [list] writes (`translate(10,20) scale(2)`) as the one they make together, or null where it is no such list.
         * Read by hand, since a pattern tries `scale(scale(scale(` again from each of its names.
         */
        public fun parse(list: String): SvgTransform? {
            var transform = IDENTITY
            var position = 0
            while (true) {
                while (position < list.length && (list[position] == ',' || list[position].isWhitespace())) position++
                if (position == list.length) return transform
                val open = list.indexOf('(', position)
                val close = if (open < 0) -1 else list.indexOf(')', open)
                if (close < 0) return null
                val numbers = SvgNumberReader.numbersOf(list.substring(open + 1, close)) ?: return null
                transform *= listed(list.substring(position, open).trimEnd(), numbers) ?: return null
                position = close + 1
            }
        }

        private fun listed(name: String, numbers: List<Float>): SvgTransform? {
            val first = numbers.getOrNull(0) ?: return null
            return when (name) {
                "translate" -> SvgTransform(x = first, y = numbers.getOrElse(1) { 0f })
                "scale" -> SvgTransform(a = first, d = numbers.getOrElse(1) { first })
                // A turn about a point of its own (`rotate(a, x, y)`) is a move there, the turn, and the move back.
                "rotate" -> {
                    val pivotX = numbers.getOrElse(1) { 0f }
                    val pivotY = numbers.getOrElse(2) { 0f }
                    IDENTITY.translated(pivotX, pivotY).rotated(first).translated(-pivotX, -pivotY)
                }
                "skewX" -> SvgTransform(c = tan(first * PI.toFloat() / 180f))
                "skewY" -> SvgTransform(b = tan(first * PI.toFloat() / 180f))
                "matrix" -> if (numbers.size == 6) SvgTransform(first, numbers[1], numbers[2], numbers[3], numbers[4], numbers[5]) else null
                else -> null
            }
        }
    }
}
