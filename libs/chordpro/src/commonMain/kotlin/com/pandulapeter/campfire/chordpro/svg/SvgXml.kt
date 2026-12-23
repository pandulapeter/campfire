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

/** A node of an XML document as [parseSvgXml] reads it. */
public sealed interface SvgNode

/** Character data, entities resolved. */
public data class SvgText(val text: String) : SvgNode

/** An element, attribute names as written (`xlink:href`), values with their entities resolved. */
public data class SvgElement(
    val name: String,
    val attributes: Map<String, String>,
    val children: List<SvgNode>,
) : SvgNode {
    public val elements: List<SvgElement> get() = children.filterIsInstance<SvgElement>()
    public val text: String get() = children.joinToString(separator = "") { if (it is SvgText) it.text else (it as SvgElement).text }
}

/**
 * Reads the root element of an SVG document, or returns null for anything that is not well-formed or nests elements
 * deeper than any drawing does: enough XML for what abc2svg writes and for the pictures of a song (elements, attributes in
 * either quote, character data, CDATA, the five named entities and numeric ones), skipping a declaration, comments, and
 * processing instructions. A DOCTYPE and namespaces are not read.
 */
public fun parseSvgXml(xml: String): SvgElement? = try {
    SvgXmlReader(xml).readDocument()
} catch (_: SvgXmlException) {
    null
}

private class SvgXmlException : Exception()

private class SvgXmlReader(private val xml: String) {

    private var position = 0
    private var depth = 0

    fun readDocument(): SvgElement {
        skipMisc()
        val root = readElement()
        skipMisc()
        if (position != xml.length) throw SvgXmlException()
        return root
    }

    /** Whitespace, comments, and processing instructions (the XML declaration among them), wherever they may stand. */
    private fun skipMisc() {
        while (true) {
            while (position < xml.length && xml[position].isWhitespace()) position++
            when {
                xml.startsWith("<!--", position) -> position = indexAfter("-->")
                xml.startsWith("<?", position) -> position = indexAfter("?>")
                else -> return
            }
        }
    }

    private fun readElement(): SvgElement {
        expect('<')
        val name = readName()
        val attributes = LinkedHashMap<String, String>()
        while (true) {
            skipWhitespace()
            when {
                xml.startsWith("/>", position) -> {
                    position += 2
                    return SvgElement(name, attributes, emptyList())
                }

                peek() == '>' -> {
                    position++
                    // Each level is read, and later drawn, inside the one around it, so a file must not choose how many there are.
                    if (++depth > MAX_DEPTH) throw SvgXmlException()
                    return SvgElement(name, attributes, readChildren(name)).also { depth-- }
                }

                else -> {
                    val attribute = readName()
                    skipWhitespace()
                    expect('=')
                    skipWhitespace()
                    val quote = peek()
                    if (quote != '"' && quote != '\'') throw SvgXmlException()
                    position++
                    val end = xml.indexOf(quote, position).takeIf { it >= 0 } ?: throw SvgXmlException()
                    attributes[attribute] = decodeEntities(xml.substring(position, end))
                    position = end + 1
                }
            }
        }
    }

    private fun readChildren(name: String): List<SvgNode> {
        val children = mutableListOf<SvgNode>()
        while (true) {
            if (position >= xml.length) throw SvgXmlException()
            when {
                xml.startsWith("</", position) -> {
                    position += 2
                    if (readName() != name) throw SvgXmlException()
                    skipWhitespace()
                    expect('>')
                    return children
                }

                xml.startsWith("<!--", position) -> position = indexAfter("-->")
                xml.startsWith("<?", position) -> position = indexAfter("?>")
                xml.startsWith(CDATA, position) -> {
                    val end = indexAfter(CDATA_END)
                    children += SvgText(xml.substring(position + CDATA.length, end - CDATA_END.length))
                    position = end
                }

                xml.startsWith("<!", position) -> throw SvgXmlException()
                peek() == '<' -> children += readElement()
                else -> {
                    val end = xml.indexOf('<', position).takeIf { it >= 0 } ?: throw SvgXmlException()
                    children += SvgText(decodeEntities(xml.substring(position, end)))
                    position = end
                }
            }
        }
    }

    private fun readName(): String {
        val start = position
        while (position < xml.length && (xml[position].isLetterOrDigit() || xml[position] in NAME_PUNCTUATION)) position++
        if (position == start) throw SvgXmlException()
        return xml.substring(start, position)
    }

    private fun skipWhitespace() {
        while (position < xml.length && xml[position].isWhitespace()) position++
    }

    private fun peek() = if (position < xml.length) xml[position] else throw SvgXmlException()

    private fun expect(character: Char) {
        if (peek() != character) throw SvgXmlException()
        position++
    }

    private fun indexAfter(terminator: String) = xml.indexOf(terminator, position).takeIf { it >= 0 }?.plus(terminator.length) ?: throw SvgXmlException()

    private fun decodeEntities(raw: String): String {
        if ('&' !in raw) return raw
        val decoded = StringBuilder(raw.length)
        var index = 0
        while (index < raw.length) {
            val character = raw[index]
            if (character != '&') {
                decoded.append(character)
                index++
                continue
            }
            val end = raw.indexOf(';', index).takeIf { it > index } ?: throw SvgXmlException()
            val entity = raw.substring(index + 1, end)
            when {
                entity.startsWith("#x") -> decoded.appendCodePoint(entity.drop(2).toIntOrNull(16))
                entity.startsWith("#") -> decoded.appendCodePoint(entity.drop(1).toIntOrNull())
                else -> decoded.append(NAMED_ENTITIES[entity] ?: throw SvgXmlException())
            }
            index = end + 1
        }
        return decoded.toString()
    }

    private fun StringBuilder.appendCodePoint(codePoint: Int?) {
        if (codePoint == null || codePoint !in 0..0x10FFFF) throw SvgXmlException()
        if (codePoint < 0x10000) {
            append(codePoint.toChar())
        } else {
            val offset = codePoint - 0x10000
            append((0xD800 + (offset shr 10)).toChar())
            append((0xDC00 + (offset and 0x3FF)).toChar())
        }
    }

    private companion object {
        const val MAX_DEPTH = 64
        const val CDATA = "<![CDATA["
        const val CDATA_END = "]]>"
        const val NAME_PUNCTUATION = ":-_."
        val NAMED_ENTITIES = mapOf("amp" to '&', "lt" to '<', "gt" to '>', "quot" to '"', "apos" to '\'')
    }
}
