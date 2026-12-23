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
import kotlin.math.hypot

/** How long the outline of a shape is, as far as what is drawn along it has to be counted. */
internal object SvgPathLength {

    /**
     * A length [path], whose commands and numbers are apart by single spaces, is never longer than: a curve is no longer than
     * the way through its control points, nor an arc than half of its ellipse, or the whole for a large one.
     */
    fun atMost(path: String): Double {
        val words = path.split(' ')
        var index = 0
        var command = 'M'
        var length = 0.0
        var x = 0.0
        var y = 0.0
        var startX = 0.0
        var startY = 0.0
        // The last control point of the curve before, which a smooth one goes on from, and the command that curve was.
        var controlX = 0.0
        var controlY = 0.0
        var previous = 'm'
        fun number() = words[index++].toDouble()
        fun lineTo(toX: Double, toY: Double) {
            length += hypot(toX - x, toY - y)
            x = toX
            y = toY
        }
        while (index < words.size) {
            if (words[index].first().isLetter()) command = words[index++].first()
            val kind = command.lowercaseChar()
            val originX = if (command == kind) x else 0.0
            val originY = if (command == kind) y else 0.0
            fun controlTo(toX: Double, toY: Double) {
                controlX = toX
                controlY = toY
                lineTo(toX, toY)
            }
            when (kind) {
                'm' -> {
                    x = originX + number()
                    y = originY + number()
                    startX = x
                    startY = y
                }
                'l' -> lineTo(originX + number(), originY + number())
                'h' -> lineTo(originX + number(), y)
                'v' -> lineTo(x, originY + number())
                'z' -> lineTo(startX, startY)
                'c', 'q' -> {
                    repeat(if (kind == 'c') 2 else 1) { controlTo(originX + number(), originY + number()) }
                    lineTo(originX + number(), originY + number())
                }
                's', 't' -> {
                    if (previous in if (kind == 's') "cs" else "qt") controlTo(2 * x - controlX, 2 * y - controlY) else controlTo(x, y)
                    if (kind == 's') controlTo(originX + number(), originY + number())
                    lineTo(originX + number(), originY + number())
                }
                'a' -> {
                    val radiusX = number()
                    val radiusY = number()
                    index++
                    val isLarge = words[index++] == "1"
                    index++
                    val toX = originX + number()
                    val toY = originY + number()
                    val chord = hypot(toX - x, toY - y)
                    // One too small to reach the arc's end is enlarged until it does.
                    val enlarged = if (radiusX > 0 && radiusY > 0) maxOf(1.0, chord / 2 / minOf(radiusX, radiusY)) else 0.0
                    val half = PI * maxOf(radiusX, radiusY) * enlarged
                    length += if (isLarge) 2 * half else half
                    lineTo(toX, toY)
                }
            }
            previous = kind
        }
        return length
    }
}
