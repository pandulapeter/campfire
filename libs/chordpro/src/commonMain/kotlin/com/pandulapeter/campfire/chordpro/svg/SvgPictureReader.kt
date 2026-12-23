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
 * Reads an SVG document into the [SvgPicture] it draws, or into null where it uses a part of SVG that is not drawn here
 * (gradients, masks, filters, animation, pictures of its own, anything a script or a style sheet of selectors would do):
 * a picture is shown whole or not at all, never with something silently missing. It never throws and never asks for an
 * address, and a small file cannot make a large drawing of itself ([SvgReadingBudget]).
 *
 * Black, and what the picture names no color for, is the text's color ([SvgInk.color]), so that a sign drawn in ink shows
 * on a dark page; but in a picture that draws anything in a light color it is black, as one of the two stands on the other.
 */
public object SvgPictureReader {

    /** The picture [svg], one `<svg>` element, draws. */
    public fun read(svg: String): SvgPicture? {
        if (svg.length > MAX_LENGTH) return null
        val root = parseSvgXml(svg)?.takeIf { it.name == "svg" } ?: return null
        return try {
            Reading(root).picture().takeIf { it.marks.isNotEmpty() }
        } catch (_: SvgUnsupportedException) {
            null
        }
    }

    private class Reading(private val root: SvgElement) {

        private val definitions = HashMap<String, SvgElement>()
        private val styles: SvgStyles
        private val marks = mutableListOf<SvgMark>()
        private val budget = SvgReadingBudget()
        private var hasLightInk = false

        /** The space percentages are of: the picture's own units, across and down. */
        private var spaceWidth = 0f
        private var spaceHeight = 0f

        init {
            val sheets = mutableListOf<String>()
            fun collect(element: SvgElement) {
                element.attributes["id"]?.let { if (it !in definitions) definitions[it] = element }
                if (element.name == "style") sheets += element.text else element.elements.forEach(::collect)
            }
            collect(root)
            styles = SvgStyles(sheets, budget)
        }

        fun picture(): SvgPicture {
            val viewBox = root.attributes["viewBox"]?.let { SvgNumberReader.numbersOf(it)?.takeIf { box -> box.size == 4 && box[2] > 0 && box[3] > 0 } ?: throw SvgUnsupportedException() }
            val writtenWidth = root.sizeOf("width")
            val writtenHeight = root.sizeOf("height")
            val width = writtenWidth ?: viewBox?.let { if (writtenHeight == null) it[2] else writtenHeight * it[2] / it[3] } ?: throw SvgUnsupportedException()
            val height = writtenHeight ?: viewBox?.let { if (writtenWidth == null) it[3] else writtenWidth * it[3] / it[2] } ?: throw SvgUnsupportedException()
            if (width !in SIZES || height !in SIZES) throw SvgUnsupportedException()
            spaceWidth = viewBox?.get(2) ?: width
            spaceHeight = viewBox?.get(3) ?: height
            val transform = viewBox?.let { bounded(placed(it, width, height)) } ?: SvgTransform.IDENTITY
            val style = SvgStyle().with(styles.declarationsOf(root) - "width" - "height")
            root.elements.forEach { read(it, transform, style, depth = 0) }
            return SvgPicture(width, height, if (hasLightInk) marks.map { it.withInks(UNNAMED_AS_BLACK) } else marks.map { it.withInks(BLACK_AS_TEXT) })
        }

        /** The root's [name], null where it leaves it to the page (`100%`). */
        private fun SvgElement.sizeOf(name: String): Float? = attributes[name]?.trim()?.takeIf { it.isNotEmpty() && it != "auto" && !it.endsWith('%') }
            ?.let { SvgStyle.lengthOf(it, SvgStyle().fontSize) }

        /**
         * [viewBox] fitted into [width] by [height] as `preserveAspectRatio` says, which is whole and in the middle
         * where it says nothing.
         */
        private fun placed(viewBox: List<Float>, width: Float, height: Float): SvgTransform {
            val (left, top, boxWidth, boxHeight) = viewBox
            val words = root.attributes["preserveAspectRatio"].orEmpty().trim().split(' ').filter { it.isNotEmpty() }
            var scaleX = width / boxWidth
            var scaleY = height / boxHeight
            val align = words.firstOrNull() ?: "xMidYMid"
            if (align != "none") {
                scaleX = if (words.getOrNull(1) == "slice") maxOf(scaleX, scaleY) else minOf(scaleX, scaleY)
                scaleY = scaleX
            }
            val roomX = width - boxWidth * scaleX
            val roomY = height - boxHeight * scaleY
            return SvgTransform(
                x = if ("xMax" in align) roomX else if ("xMid" in align) roomX / 2 else 0f,
                y = if ("YMax" in align) roomY else if ("YMid" in align) roomY / 2 else 0f,
            ).scaled(scaleX, scaleY).translated(-left, -top)
        }

        private fun read(element: SvgElement, around: SvgTransform, inherited: SvgStyle, depth: Int) {
            // Inkscape's and Illustrator's notes to themselves have names of their own (`sodipodi:namedview`).
            if (element.name in UNDRAWN || ':' in element.name) return
            if (depth > MAX_DEPTH) throw SvgUnsupportedException()
            val declarations = styles.declarationsOf(element)
            if (declarations["display"]?.trim() == "none") return
            val style = inherited.with(declarations)
            val transform = placed(declarations["transform"], around)
            when (element.name) {
                "g", "a" -> element.elements.forEach { read(it, transform, style, depth + 1) }
                "use" -> {
                    val id = (element.attributes["href"] ?: element.attributes["xlink:href"])?.trim()?.takeIf { it.startsWith('#') }?.drop(1)
                    val shared = definitions[id] ?: throw SvgUnsupportedException()
                    val moved = transform.translated(element.across("x", style), element.down("y", style))
                    if (shared.name == "symbol") {
                        if ("viewBox" in shared.attributes) throw SvgUnsupportedException()
                        val sharedStyle = style.with(styles.declarationsOf(shared))
                        shared.elements.forEach { read(it, moved, sharedStyle, depth + 1) }
                    } else {
                        read(shared, moved, style, depth + 1)
                    }
                }
                "text" -> SvgTextReader(styles, budget).read(element, transform, style).forEach(::add)
                else -> {
                    if (element.elements.any { it.name !in UNDRAWN }) throw SvgUnsupportedException()
                    outlineOf(element, style)?.let { addShape(it, transform, style) }
                }
            }
        }

        private fun placed(written: String?, around: SvgTransform): SvgTransform {
            if (written.isNullOrBlank() || written.trim() == "none") return around
            return bounded(around * (SvgTransform.parse(written) ?: throw SvgUnsupportedException()))
        }

        private fun bounded(transform: SvgTransform): SvgTransform {
            val parts = with(transform) { listOf(a, b, c, d, x, y) }
            if (parts.any { !it.isFinite() || it !in -MAX_TRANSFORM..MAX_TRANSFORM }) throw SvgUnsupportedException()
            return transform
        }

        /** The outline [element] draws as path data, or null for one with no size, which draws nothing. */
        private fun outlineOf(element: SvgElement, style: SvgStyle): String? = when (element.name) {
            "path" -> element.attributes["d"]?.let { SvgPathData.normalized(it) ?: throw SvgUnsupportedException() }?.ifEmpty { null }
            "line" -> "M ${element.across("x1", style)} ${element.down("y1", style)} L ${element.across("x2", style)} ${element.down("y2", style)}"
            "polyline", "polygon" -> {
                val points = element.attributes["points"]?.let { SvgNumberReader.numbersOf(it) ?: throw SvgUnsupportedException() }.orEmpty()
                if (points.size % 2 != 0) throw SvgUnsupportedException()
                points.chunked(2).joinToString(" ") { (x, y) -> "$x $y" }.takeIf { points.size >= 4 }
                    ?.let { "M ${points[0]} ${points[1]} L ${it.substringAfter(' ').substringAfter(' ')}" + if (element.name == "polygon") " Z" else "" }
            }
            "circle" -> element.length("r", style).let { ellipse(element, style, it, it) }
            "ellipse" -> ellipse(element, style, element.across("rx", style), element.down("ry", style))
            "rect" -> rectangle(element, style)
            else -> throw SvgUnsupportedException()
        }

        private fun ellipse(element: SvgElement, style: SvgStyle, radiusX: Float, radiusY: Float): String? {
            if (radiusX <= 0f || radiusY <= 0f) return null
            val left = element.across("cx", style) - radiusX
            return "M $left ${element.down("cy", style)} a $radiusX $radiusY 0 1 0 ${2 * radiusX} 0 a $radiusX $radiusY 0 1 0 ${-2 * radiusX} 0 z"
        }

        private fun rectangle(element: SvgElement, style: SvgStyle): String? {
            val width = element.across("width", style)
            val height = element.down("height", style)
            if (width <= 0f || height <= 0f) return null
            val left = element.across("x", style)
            val top = element.down("y", style)
            val writtenX = if ("rx" in element.attributes) element.across("rx", style) else null
            val writtenY = if ("ry" in element.attributes) element.down("ry", style) else null
            val radiusX = (writtenX ?: writtenY ?: 0f).coerceIn(0f, width / 2)
            val radiusY = (writtenY ?: writtenX ?: 0f).coerceIn(0f, height / 2)
            if (radiusX == 0f || radiusY == 0f) return "M $left $top h $width v $height h ${-width} z"
            val corner = "a $radiusX $radiusY 0 0 1"
            return "M ${left + radiusX} $top h ${width - 2 * radiusX} $corner $radiusX $radiusY v ${height - 2 * radiusY} $corner ${-radiusX} $radiusY " +
                "h ${2 * radiusX - width} $corner ${-radiusX} ${-radiusY} v ${2 * radiusY - height} $corner $radiusX ${-radiusY} z"
        }

        private fun addShape(path: String, transform: SvgTransform, style: SvgStyle) {
            budget.read(path.length)
            // Dashes too fine to be told apart are a line, and thousands of them a page that never gets drawn.
            val dashes = style.dashes.takeIf { it.sum() * transform.scale * MAX_DASHES_ACROSS >= maxOf(spaceWidth, spaceHeight) }.orEmpty()
            val fill = style.fill?.let { SvgInk(it, style.opacity * style.fillOpacity) }
            val stroke = style.stroke?.takeIf { style.strokeWidth > 0f }?.let {
                SvgStroke(
                    ink = SvgInk(it, style.opacity * style.strokeOpacity),
                    width = style.strokeWidth,
                    cap = style.cap,
                    join = style.join,
                    miterLimit = style.miterLimit,
                    dashes = dashes,
                    dashOffset = style.dashOffset,
                    // Those past the picture's edges too, which take as long to lay along the outline.
                    dashCount = if (dashes.isEmpty()) 0 else budget.drawDashes(SvgPathLength.atMost(path) / dashes.sum() * dashes.size / 2),
                )
            }
            if (style.isVisible && (fill != null || stroke != null)) add(SvgMark.Shape(path, transform, fill, style.isEvenOdd, stroke))
        }

        private fun add(mark: SvgMark) {
            val inks = when (mark) {
                is SvgMark.Shape -> listOfNotNull(mark.fill, mark.stroke?.ink)
                is SvgMark.Words -> mark.runs.map { it.ink }
            }
            if (inks.any { ink -> ink.color?.let(::isLight) == true }) hasLightInk = true
            marks += mark
        }

        private fun SvgElement.across(name: String, style: SvgStyle) = attributes[name]?.let { SvgStyle.lengthOf(it, style.fontSize, spaceWidth) } ?: 0f

        private fun SvgElement.down(name: String, style: SvgStyle) = attributes[name]?.let { SvgStyle.lengthOf(it, style.fontSize, spaceHeight) } ?: 0f

        private fun SvgElement.length(name: String, style: SvgStyle) = attributes[name]?.let { SvgStyle.lengthOf(it, style.fontSize) } ?: 0f
    }

    private fun SvgMark.withInks(colorOf: (Int?) -> Int?): SvgMark {
        fun SvgInk.read() = copy(color = colorOf(color))
        return when (this) {
            is SvgMark.Shape -> SvgMark.Shape(path, transform, fill?.read(), isEvenOdd, stroke?.run { SvgStroke(ink.read(), width, cap, join, miterLimit, dashes, dashOffset, dashCount) })
            is SvgMark.Words -> SvgMark.Words(runs.map { it.run { SvgWordRun(text, size, isBold, isItalic, ink.read(), dx, dy) } }, x, y, anchor, transform)
        }
    }

    /** Whether black stands out on [color] better than white does. */
    private fun isLight(color: Int) = color != SvgStyle.UNNAMED &&
        299 * (color shr 16 and 0xFF) + 587 * (color shr 8 and 0xFF) + 114 * (color and 0xFF) > 128_000

    private val UNNAMED_AS_BLACK = { color: Int? -> if (color == SvgStyle.UNNAMED) 0 else color }
    private val BLACK_AS_TEXT = { color: Int? -> color.takeIf { it != SvgStyle.UNNAMED && it != 0 } }

    /** What is never drawn where it stands: what only something else refers to, and what is said about the picture. */
    private val UNDRAWN = setOf(
        "style", "defs", "symbol", "title", "desc", "metadata", "clipPath", "mask", "filter", "marker", "linearGradient", "radialGradient", "pattern",
    )
    private val SIZES = 0.1f..10_000f
    private const val MAX_LENGTH = 1_000_000
    private const val MAX_DEPTH = 64
    private const val MAX_TRANSFORM = 1_000_000f
    private const val MAX_DASHES_ACROSS = 1_000
}
