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
 * Reads a `<text>` and the `<tspan>`s in it into the words they draw: each piece with a place of its own (`x`) is words of
 * its own, and any other goes on after the one before it. Letters placed one by one, turned, or set along a path are not
 * read.
 */
internal class SvgTextReader(private val styles: SvgStyles, private val budget: SvgReadingBudget) {

    private val words = mutableListOf<SvgMark.Words>()
    private var runs = mutableListOf<SvgWordRun>()
    private var x = 0f
    private var y = 0f
    private var dx = 0f
    private var dy = 0f
    private var anchor = SvgAnchor.START
    private var isAfterSpace = true

    fun read(text: SvgElement, transform: SvgTransform, style: SvgStyle): List<SvgMark.Words> {
        read(text, transform, style, isText = true)
        end(transform)
        return words
    }

    private fun read(element: SvgElement, transform: SvgTransform, style: SvgStyle, isText: Boolean) {
        if (element.name != (if (isText) "text" else "tspan") || "rotate" in element.attributes) throw SvgUnsupportedException()
        val ownX = element.length("x", style)
        val ownY = element.length("y", style)
        if (isText || ownX != null) {
            end(transform)
            x = ownX ?: 0f
            y = ownY ?: if (isText) 0f else y + dy
            dy = 0f
            anchor = style.anchor
        } else if (ownY != null) {
            // Moved down in the middle of a line, which is where the words before it end.
            dy = ownY - y
        }
        element.length("dx", style)?.let { dx += it }
        element.length("dy", style)?.let { dy += it }
        element.children.forEach { child ->
            when (child) {
                is SvgText -> add(child.text, style)
                is SvgElement -> if (child.name != "title" && child.name != "desc") {
                    val declarations = styles.declarationsOf(child)
                    if (declarations["display"]?.trim() != "none") read(child, transform, style.with(declarations), isText = false)
                }
            }
        }
    }

    /** Adds [written] with each run of whitespace as one space, none where the words begin. */
    private fun add(written: String, style: SvgStyle) {
        budget.read(written.length)
        val text = StringBuilder(written.length)
        written.forEach { character ->
            if (!character.isWhitespace()) text.append(character) else if (!isAfterSpace) text.append(' ')
            isAfterSpace = character.isWhitespace()
        }
        val paint = style.fill
        if (text.isEmpty()) return
        if (!style.isVisible || paint == null || style.stroke != null || style.fontSize !in SIZES) throw SvgUnsupportedException()
        budget.drawWords(text.length)
        runs += SvgWordRun(text.toString(), style.fontSize, style.isBold, style.isItalic, SvgInk(paint, style.opacity * style.fillOpacity), dx, dy)
        dx = 0f
    }

    private fun end(transform: SvgTransform) {
        if (runs.isNotEmpty()) words += SvgMark.Words(runs, x, y, anchor, transform)
        runs = mutableListOf()
        dx = 0f
        isAfterSpace = true
    }

    private fun SvgElement.length(name: String, style: SvgStyle): Float? = attributes[name]?.let { SvgStyle.lengthOf(it, style.fontSize) }

    private companion object {
        val SIZES = 0.1f..1_000f
    }
}
