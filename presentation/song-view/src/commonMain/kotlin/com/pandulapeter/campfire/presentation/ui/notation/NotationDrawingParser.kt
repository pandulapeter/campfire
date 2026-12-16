/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import com.pandulapeter.campfire.abc.api.AbcSystem
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/**
 * Reads the systems of one rendering into a [NotationDrawing], or returns null where any of them holds something the
 * drawing does not know (an element, a transform, a music symbol the font lacks): the caller then shows the tune as its
 * text, which is better than notation with something silently missing.
 *
 * The styles, the shared shapes (`<defs>`), and the filters are gathered across the systems in order, since abc2svg writes them once,
 * into the first system that needs them, and only within this one rendering, whose class numbers are its own. A system
 * that draws nothing (the header of a tune with its title switched off still carries the styles) is left out.
 */
internal fun parseNotationDrawing(systems: List<AbcSystem>): NotationDrawing? {
    val reader = NotationSystemReader()
    return NotationDrawing(
        systems.mapNotNull { system ->
            val root = parseSvgXml(system.svg)?.takeIf { it.name == "svg" } ?: return null
            reader.read(root) ?: return null
        }.filter { it.shapes.isNotEmpty() || it.glyphs.isNotEmpty() || it.texts.isNotEmpty() },
    )
}

/**
 * What an element inherits from those around it: SVG's inheritance, as far as abc2svg relies on it, and whether it is
 * drawn as part of a shared shape ([isShared], a `<use>`'s), such as the clef that names a tab staff's strings.
 */
private data class NotationContext(
    val transform: NotationTransform,
    val font: NotationFont?,
    val strokeWidth: Float,
    val anchor: NotationAnchor,
    val isShared: Boolean = false,
)

private class NotationUnsupportedException : Exception()

/** One piece of a text's words: what it says, in what font, and how far its own baseline is moved (down). */
private class TextPiece(val text: String, val font: NotationFont, val shift: Float)

private class NotationSystemReader {

    private val classes = HashMap<String, NotationCssRule>()
    private val definitions = HashMap<String, SvgElement>()
    private val backgroundFloods = HashSet<String>()
    private var shapes = mutableListOf<NotationShape>()
    private var glyphs = mutableListOf<NotationGlyph>()
    private var texts = mutableListOf<NotationText>()
    private var barStrokes = mutableListOf<NotationUpright>()
    private var stems = mutableListOf<NotationUpright>()
    private var notes = mutableListOf<NotationNoteBox>()
    private var firstMusicX: Float? = null

    fun read(root: SvgElement): NotationSystem? = try {
        shapes = mutableListOf()
        glyphs = mutableListOf()
        texts = mutableListOf()
        barStrokes = mutableListOf()
        stems = mutableListOf()
        notes = mutableListOf()
        firstMusicX = null
        // Read first wherever they stand, since an element may come before the <style> that names its class.
        root.elements.filter { it.name == "style" }.forEach { classes += parseNotationCss(it.text) }
        root.elements.filter { it.name == "filter" }.forEach(::readFilter)
        root.elements.filter { it.name == "defs" }.forEach { defs ->
            defs.elements.forEach { definition ->
                if (definition.name == "filter") readFilter(definition) else definition.attributes["id"]?.let { definitions[it] = definition }
            }
        }
        val context = contextOf(
            element = root,
            parent = NotationContext(NotationTransform.IDENTITY, font = null, strokeWidth = DEFAULT_STROKE_WIDTH, anchor = NotationAnchor.START),
        )
        root.elements.forEach { read(it, context) }
        NotationSystem(
            width = root.attributes["width"]?.let(::parseSvgLength) ?: throw NotationUnsupportedException(),
            height = root.attributes["height"]?.let(::parseSvgLength) ?: throw NotationUnsupportedException(),
            shapes = shapes,
            glyphs = glyphs,
            texts = texts,
            bars = barCountOf(barStrokes, firstMusicX),
            notes = notes,
            staff = NotationStaff(barLines = barStrokes, stems = stems, musicStart = firstMusicX),
        )
    } catch (_: NotationUnsupportedException) {
        null
    }

    private fun read(element: SvgElement, parent: NotationContext) {
        when (element.name) {
            "style", "defs", "filter" -> Unit
            "g" -> contextOf(element, parent).let { context -> element.elements.forEach { read(it, context) } }
            "use" -> {
                val id = (element.attributes["xlink:href"] ?: element.attributes["href"])?.removePrefix("#")
                val definition = definitions[id] ?: throw NotationUnsupportedException()
                val context = contextOf(element, parent)
                read(definition, context.copy(transform = context.transform.translated(element.number("x"), element.number("y")), isShared = true))
            }

            "path" -> readPath(element, contextOf(element, parent))
            "circle", "ellipse" -> readEllipse(element, contextOf(element, parent))
            "rect" -> readRect(element, contextOf(element, parent))
            "text" -> readText(element, contextOf(element, parent))
            else -> throw NotationUnsupportedException()
        }
        // Only a text's background is flooded; a filter on anything else would change what is drawn of it.
        if (element.name != "text" && classesOf(element).any { it.filter != null }) throw NotationUnsupportedException()
    }

    /**
     * Records [filter]'s id where it only floods the background behind what it is applied to (`%%strtab`'s white box
     * behind a fret, which the page draws in its own colour); a filter of any other shape gives no drawing.
     */
    private fun readFilter(filter: SvgElement) {
        val (flood, composite) = filter.elements.takeIf { it.size == 2 } ?: throw NotationUnsupportedException()
        val id = filter.attributes["id"]
        if (id == null || flood.name != "feFlood" || composite.name != "feComposite" || composite.attributes["operator"] != "over" ||
            composite.attributes["in"] != "SourceGraphic" || flood.elements.isNotEmpty() || composite.elements.isNotEmpty()
        ) {
            throw NotationUnsupportedException()
        }
        backgroundFloods += id
    }

    /** Whether [text] is drawn over its flooded background; a filter that does not only flood it gives no drawing. */
    private fun isKnockedOut(text: SvgElement) = classesOf(text).mapNotNull { it.filter }.let { filters ->
        if (filters.any { it !in backgroundFloods }) throw NotationUnsupportedException()
        filters.isNotEmpty()
    }

    private fun contextOf(element: SvgElement, parent: NotationContext): NotationContext {
        var transform = parent.transform
        element.attributes["transform"]?.let { value ->
            TRANSFORM.findAllInOnePass(value).forEach { match ->
                val numbers = parseSvgNumbers(match.groupValues[2]) ?: throw NotationUnsupportedException()
                transform = when (match.groupValues[1]) {
                    "translate" -> transform.translated(numbers.getOrElse(0) { 0f }, numbers.getOrElse(1) { 0f })
                    "scale" -> transform.scaled(numbers.getOrElse(0) { 1f }, numbers.getOrElse(1) { numbers.getOrElse(0) { 1f } })
                    // A turn about a point of its own (`rotate(a, x, y)`) is a move there, the turn, and the move back.
                    "rotate" -> numbers.getOrElse(0) { 0f }.let { angle ->
                        val pivotX = numbers.getOrElse(1) { 0f }
                        val pivotY = numbers.getOrElse(2) { 0f }
                        transform.translated(pivotX, pivotY).rotated(angle).translated(-pivotX, -pivotY)
                    }
                    "matrix" -> if (numbers.size == 6) {
                        transform * NotationTransform(a = numbers[0], b = numbers[1], c = numbers[2], d = numbers[3], x = numbers[4], y = numbers[5])
                    } else {
                        throw NotationUnsupportedException()
                    }

                    else -> throw NotationUnsupportedException()
                }
            }
            if (value.replace(TRANSFORM, "").isNotBlank()) throw NotationUnsupportedException()
        }
        return NotationContext(
            transform = transform,
            font = classesOf(element).firstNotNullOfOrNull { it.font } ?: parent.font,
            strokeWidth = element.attributes["stroke-width"]?.let(::parseSvgLength) ?: parent.strokeWidth,
            anchor = element.attributes["text-anchor"]?.let { parseTextAnchor(it) ?: NotationAnchor.START }
                ?: classesOf(element).firstNotNullOfOrNull { it.anchor }
                ?: parent.anchor,
            isShared = parent.isShared,
        )
    }

    /** The rules [element] is styled by, its own `style` first, since it beats its classes as it does in CSS. */
    private fun classesOf(element: SvgElement) =
        listOfNotNull(element.attributes["style"]?.let(::parseNotationStyle)) + element.classNames.mapNotNull { classes[it] }

    private fun readPath(element: SvgElement, context: NotationContext) {
        val path = element.attributes["d"] ?: throw NotationUnsupportedException()
        // abc2svg draws every bar line of a system as a stroke of one of these two paths, once per staff.
        if (element.classNames.any { it == BAR_CLASS || it == THICK_BAR_CLASS }) {
            barStrokes += uprightsOf(path).map { it.placedBy(context.transform) }
        }
        if (STEM_CLASS in element.classNames) stems += uprightsOf(path).map { it.placedBy(context.transform) }
        addShape(element, context, path)
    }

    private fun NotationUpright.placedBy(transform: NotationTransform) =
        NotationUpright(x = transform.mapX(x, y), y = transform.mapY(x, y), endY = transform.mapY(x, endY))

    /** A circle or an ellipse (a chord diagram's dots, a Clairnote note head) as the path of its two halves. */
    private fun readEllipse(element: SvgElement, context: NotationContext) {
        val radiusX = element.attributes["rx"]?.let(::parseSvgLength) ?: element.attributes["r"]?.let(::parseSvgLength) ?: throw NotationUnsupportedException()
        val radiusY = element.attributes["ry"]?.let(::parseSvgLength) ?: radiusX
        val left = element.number("cx") - radiusX
        val centerY = element.number("cy")
        addShape(element, context, path = "M$left ${centerY}a$radiusX $radiusY 0 1 0 ${2 * radiusX} 0a$radiusX $radiusY 0 1 0 ${-2 * radiusX} 0z")
    }

    /**
     * A rectangle (a boxed tempo) as its path. One as wide or tall as a percentage of the page is `%%bgcolor`'s
     * background, which the page draws itself, as it gives every colour.
     */
    private fun readRect(element: SvgElement, context: NotationContext) {
        if (AbcSystem.NOTE_CLASS in element.classNames) return readNoteBox(element, context)
        val width = element.attributes["width"] ?: throw NotationUnsupportedException()
        val height = element.attributes["height"] ?: throw NotationUnsupportedException()
        if (width.endsWith('%') || height.endsWith('%')) return
        val left = element.number("x")
        val top = element.number("y")
        val right = left + (parseSvgLength(width) ?: throw NotationUnsupportedException())
        val bottom = top + (parseSvgLength(height) ?: throw NotationUnsupportedException())
        addShape(element, context, path = "M$left ${top}H${right}V${bottom}H${left}Z")
    }

    /** A note's box ([AbcSystem.NOTE_CLASS]), kept apart from what is drawn; one naming no place in the tune is dropped. */
    private fun readNoteBox(element: SvgElement, context: NotationContext) {
        val offset = element.attributes[AbcSystem.NOTE_START_ATTRIBUTE]?.toIntOrNull() ?: return
        val left = element.number("x")
        val top = element.number("y")
        val right = left + (element.attributes["width"]?.let(::parseSvgLength) ?: return)
        val bottom = top + (element.attributes["height"]?.let(::parseSvgLength) ?: return)
        val transform = context.transform
        notes += NotationNoteBox(
            offset = offset,
            left = minOf(transform.mapX(left, top), transform.mapX(right, bottom)),
            top = minOf(transform.mapY(left, top), transform.mapY(right, bottom)),
            right = maxOf(transform.mapX(left, top), transform.mapX(right, bottom)),
            bottom = maxOf(transform.mapY(left, top), transform.mapY(right, bottom)),
        )
    }

    private fun addShape(element: SvgElement, context: NotationContext, path: String) {
        val rule = classesOf(element).firstOrNull { it.isStroke }
        shapes += NotationShape(
            path = path,
            transform = context.transform,
            stroke = rule?.let {
                NotationStroke(
                    // An element's own stroke-width beats its class's, which beats the one inherited from around it.
                    width = element.attributes["stroke-width"]?.let(::parseSvgLength) ?: rule.strokeWidth ?: context.strokeWidth,
                    dashes = element.attributes["stroke-dasharray"]?.let(::parseSvgNumbers) ?: rule.dashes,
                )
            },
        )
    }

    private fun readText(element: SvgElement, context: NotationContext) {
        val font = (context.font ?: throw NotationUnsupportedException()).let { inherited ->
            element.attributes["font-size"]?.let(::parseSvgLength)?.let { inherited.copy(size = it) } ?: inherited
        }
        val role = when {
            AbcSystem.CHORD_SYMBOL_CLASS in element.classNames -> NotationTextRole.CHORD
            AbcSystem.LYRICS_CLASS in element.classNames -> NotationTextRole.LYRIC
            else -> NotationTextRole.OTHER
        }
        val xs = element.attributes["x"]?.let { parseSvgNumbers(it) ?: throw NotationUnsupportedException() }.orEmpty()
        val ys = element.attributes["y"]?.let { parseSvgNumbers(it) ?: throw NotationUnsupportedException() }.orEmpty()
        val transform = context.transform
        val isKnockedOut = isKnockedOut(element)
        if (font.isMusic && element.children.none { it is SvgElement }) {
            if (isKnockedOut) throw NotationUnsupportedException()
            // A line of music symbols, each placed by its own coordinate pair where the lists have one.
            var x = xs.firstOrNull() ?: 0f
            var y = ys.firstOrNull() ?: 0f
            element.text.textContent().codePointList().forEachIndexed { index, codePoint ->
                xs.getOrNull(index)?.let { x = it }
                ys.getOrNull(index)?.let { y = it }
                if (codePoint == ' '.code) return@forEachIndexed
                val glyph = abcMusicGlyphs[codePoint] ?: throw NotationUnsupportedException()
                val offset = when (context.anchor) {
                    NotationAnchor.START -> 0f
                    NotationAnchor.MIDDLE -> glyph.advance * font.size / AbcMusicGlyph.UNITS_PER_EM / 2
                    NotationAnchor.END -> glyph.advance * font.size / AbcMusicGlyph.UNITS_PER_EM
                }
                glyphs += NotationGlyph(glyph = glyph, transform = transform.translated(x - offset, y).scaled(font.size / AbcMusicGlyph.UNITS_PER_EM))
                if (isMusicGlyph(codePoint)) firstMusicX = minOf(firstMusicX ?: Float.MAX_VALUE, transform.mapX(x - offset, y))
                x += glyph.advance * font.size / AbcMusicGlyph.UNITS_PER_EM
            }
            return
        }
        if (!transform.isUpright) throw NotationUnsupportedException()
        // A tablature's frets are its notes, which a system of tablature alone (a part with no staff) plays no bar without;
        // the string names of its clef are knocked out of the strings as well, and are no notes.
        if (isKnockedOut && !context.isShared) firstMusicX = minOf(firstMusicX ?: Float.MAX_VALUE, transform.mapX(xs.firstOrNull() ?: 0f, 0f))
        if (xs.size > 1 || ys.size > 1) {
            // Words placed a character at a time (a chord diagram's fingerings over its strings), each its own text.
            if (element.children.any { it is SvgElement }) throw NotationUnsupportedException()
            element.text.textContent().forEachIndexed { index, character ->
                if (character == ' ') return@forEachIndexed
                texts += NotationText(
                    x = transform.mapX(xs.getOrElse(index) { xs.last() }, 0f),
                    y = transform.mapY(0f, ys.getOrElse(index) { ys.last() }),
                    anchor = context.anchor,
                    runs = listOf(NotationTextRun.Words(text = character.toString(), font = font.scaled(transform.scale), role = role, dy = 0f)),
                    isKnockedOut = isKnockedOut,
                )
            }
            return
        }
        val runs = mutableListOf<NotationTextRun>()
        var dy = 0f
        element.children.forEach { child ->
            val piece = when (child) {
                is SvgText -> TextPiece(child.text, font, shift = 0f)
                is SvgElement -> {
                    if (child.name != "tspan" || child.children.any { it is SvgElement }) throw NotationUnsupportedException()
                    child.attributes["dy"]?.let { dy += parseSvgLength(it) ?: throw NotationUnsupportedException() }
                    tspanPiece(child, font)
                }
            }
            val content = piece.text.textContent()
            if (content.isEmpty()) return@forEach
            val runDy = (dy + piece.shift) * transform.scale
            runs += if (piece.font.isMusic) {
                NotationTextRun.Glyphs(
                    glyphs = content.codePointList().filter { it != ' '.code }.map { abcMusicGlyphs[it] ?: throw NotationUnsupportedException() },
                    size = piece.font.size * transform.scale,
                    dy = runDy,
                )
            } else {
                NotationTextRun.Words(text = content, font = piece.font.scaled(transform.scale), role = role, dy = runDy)
            }
        }
        if (runs.isNotEmpty()) {
            texts += NotationText(
                x = transform.mapX(xs.firstOrNull() ?: 0f, 0f),
                y = transform.mapY(0f, ys.firstOrNull() ?: 0f),
                anchor = context.anchor,
                runs = runs,
                isBoxed = classesOf(element).any { it.isOutlined },
                isKnockedOut = isKnockedOut,
            )
        }
    }

    /**
     * A `<tspan>`'s text in the font it sets: its class's or the text's, at the size its style or attribute gives or its
     * class's proportion of the text's (a jazz chord's superscript), its baseline raised by its class's shift, which
     * holds for its own text alone, unlike a `dy`.
     */
    private fun tspanPiece(tspan: SvgElement, font: NotationFont): TextPiece {
        val rules = classesOf(tspan)
        val classFont = rules.firstNotNullOfOrNull { it.font } ?: font
        val size = tspan.attributes["style"]?.let { FONT_SIZE.find(it)?.groupValues?.get(1)?.toFloatOrNull() }
            ?: tspan.attributes["font-size"]?.let(::parseSvgLength)
            ?: rules.firstNotNullOfOrNull { it.relativeSize }?.let { classFont.size * it }
            ?: classFont.size
        val shift = rules.firstNotNullOfOrNull { it.baselineShift }?.let { -it * font.size } ?: 0f
        return TextPiece(tspan.text, classFont.copy(size = size), shift)
    }

    private companion object {
        /** SVG's initial stroke width, which abc2svg's root element replaces with its own. */
        const val DEFAULT_STROKE_WIDTH = 1f
        val TRANSFORM = Regex("""(translate|scale|rotate|matrix|skewX|skewY)\s*\(([^)]*)\)""")
        val FONT_SIZE = Regex("""font-size:\s*([\d.]+)px""")

        /** abc2svg's classes of the paths it draws a system's thin and thick bar lines with. */
        const val BAR_CLASS = "bW"
        const val THICK_BAR_CLASS = "bthW"

        /** The path of every stem of a system. */
        const val STEM_CLASS = "sW"
    }
}

private val SvgElement.classNames get() = attributes["class"]?.split(' ')?.filter { it.isNotEmpty() }.orEmpty()

private fun SvgElement.number(attribute: String) = attributes[attribute]?.let(::parseSvgLength) ?: 0f

/**
 * Character data as abc2svg means it: its line breaks fall between attributes and content rather than in the words,
 * and its spaces are kept as written (its music text is `white-space: pre`, and a tempo's spaces separate its pieces).
 */
private fun String.textContent() = replace("\n", "").replace("\r", "")

/** The Unicode code points of the text, the music font's private use characters among them. */
private fun String.codePointList(): List<Int> {
    val codePoints = ArrayList<Int>(length)
    var index = 0
    while (index < length) {
        val high = this[index]
        if (high.isHighSurrogate() && index + 1 < length && this[index + 1].isLowSurrogate()) {
            codePoints += ((high.code - 0xD800) shl 10) + (this[index + 1].code - 0xDC00) + 0x10000
            index += 2
        } else {
            codePoints += high.code
            index++
        }
    }
    return codePoints
}
