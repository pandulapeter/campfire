/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.chordpro.model.InlinePicture

/**
 * The markup of a lyrics line or a comment: the subset of ChordPro's Pango markup that sets text in bold (`<b>`,
 * `<strong>`), italic (`<i>`, `<em>`), underlined (`<u>`), struck through (`<s>`, `<strike>`, `<del>`), raised (`<sup>`),
 * or lowered (`<sub>`), in any letter case, and a `<span>` whose attributes say the same or name a colour
 * ([MarkupAttributes.spanStyles]). The other tags of Pango, of ChordPro (`<strut/>`), and of HTML's inline text
 * (`<big>`, `<font>`…) are markup too, read and dropped: the file keeps them, the page shows the text they wrap. An
 * `<img>` leaves nothing in the text but is a place in it ([InlinePictures]), which only a line of lyrics draws.
 * A `<br>` is a space, since the words on either side of it are two, and a `<sym flat/>` its symbol
 * ([MarkupSymbols.symbolOf]). Character references (`&lt;`, `&amp;`) are read as the characters they name. A tag may
 * carry attributes written `name=value` and close itself (`<br/>`). Anything else in angle brackets is lyrics, so a
 * `<3`, an `<intro>`, or an `a<b c>` written into a line stays as it is: a tag named only by the song's author is far
 * likelier to be a word they meant to show.
 *
 * Markup belongs to one line: a tag left open is closed at the end of it, and a closing tag with nothing open is
 * dropped, since the file is the user's and a stray tag must neither reach the page nor swallow the rest of the song.
 *
 * The parser strips it from lyrics lines into [ChordProLine.Lyrics.formatting]. A comment keeps it in its text, since
 * the chords written into a comment are rewritten in that text after parsing: whoever draws one calls [strip] on it.
 */
public object ChordProMarkup {

    private val tags = mapOf(
        "b" to Formatting.Style.BOLD,
        "strong" to Formatting.Style.BOLD,
        "i" to Formatting.Style.ITALIC,
        "em" to Formatting.Style.ITALIC,
        "u" to Formatting.Style.UNDERLINE,
        "s" to Formatting.Style.STRIKETHROUGH,
        "strike" to Formatting.Style.STRIKETHROUGH,
        "del" to Formatting.Style.STRIKETHROUGH,
        "sup" to Formatting.Style.SUPERSCRIPT,
        "sub" to Formatting.Style.SUBSCRIPT,
    )
    private val ignoredTags = setOf(
        "a", "abbr", "big", "br", "cite", "code", "div", "font", "img", "ins", "kbd", "mark", "p", "q", "samp",
        "small", "span", "strut", "sym", "tt", "var", "wbr",
    )
    internal const val IMAGE: String = "img"
    private val longestTagName = (tags.keys + ignoredTags).maxOf { it.length }

    /** A text with its markup taken out, see [strip]. */
    public class Stripped internal constructor(
        public val text: String,
        public val formatting: List<Formatting>,
        private val offsets: IntArray?,
        private val sources: IntArray?,
        private val produced: Map<Int, IntRange> = emptyMap(),
        /** The pictures its `<img>` tags draw, by where each tag begins in the text before [strip]. */
        internal val pictures: Map<Int, InlinePicture> = emptyMap(),
    ) {

        /** The characters of [text] the tag at [original] in the text before [strip] wrote (a `<br>`'s space, a symbol), or null for none. */
        internal fun producedBy(original: Int): IntRange? = produced[original]

        /**
         * Where the character at [original] in the text before [strip] stands in [text]; a tag maps to the character
         * after it, so a chord written before a tag stays with the word the tag formats.
         */
        internal fun offsetOf(original: Int) = offsets?.let { it[original.coerceIn(0, it.lastIndex)] } ?: original

        /**
         * The range of the text before [strip] that the characters from [start] until [end] of [text] were copied from, one
         * by one and with nothing between them, or null where a tag stands among them or one of them was decoded.
         */
        internal fun sourceRangeOf(start: Int, end: Int): IntRange? {
            val sources = sources ?: return start until end
            if (start >= end) return null
            for (index in start until end) {
                if (sources[index] < 0 || (index > start && sources[index] != sources[index - 1] + 1)) return null
            }
            return sources[start]..sources[end - 1]
        }
    }

    /** The text a chord's brackets hold as the parser reads it: without markup, trimmed. */
    internal fun bracketText(content: String): String = strip(content).text.trim()

    /** [text] without its markup tags, with the ranges they formatted, in the order of [ChordProLine.Lyrics.formatting]. */
    public fun strip(text: String): Stripped {
        if ('<' !in text && '&' !in text) return Stripped(text = text, formatting = emptyList(), offsets = null, sources = null)
        val result = StringBuilder(text.length)
        val offsets = IntArray(text.length + 1)
        // A decoded or produced character is never longer than what it was read from, so the text's length is enough.
        val sources = IntArray(text.length)
        val depths = IntArray(Formatting.Style.entries.size)
        val starts = IntArray(Formatting.Style.entries.size)
        val formatting = mutableListOf<Formatting>()
        val spans = mutableListOf<Set<Formatting.Style>>()
        val colors = mutableListOf<Int?>()
        val produced = mutableMapOf<Int, IntRange>()
        val pictures = LinkedHashMap<Int, InlinePicture>()
        var index = 0
        while (index < text.length) {
            val entity = if (text[index] == '&') MarkupSymbols.entityAt(text, index) else null
            if (entity != null) {
                for (entityIndex in index until index + entity.second) offsets[entityIndex] = result.length
                for (decodedIndex in result.length until result.length + entity.first.length) sources[decodedIndex] = -1
                result.append(entity.first)
                index += entity.second
                continue
            }
            val tag = if (text[index] == '<') tagAt(text, index) else null
            if (tag == null) {
                offsets[index] = result.length
                sources[result.length] = index
                result.append(text[index])
                index++
                continue
            }
            if (tag.name == "br" && !tag.isClosing && tag.separatesWords(result, text, index)) {
                sources[result.length] = -1
                produced[index] = result.length until result.length + 1
                result.append(' ')
            }
            if (tag.name == IMAGE && tag.attributes != null) InlinePictures.read(tag.attributes, position = result.length)?.let { pictures[index] = it }
            for (tagIndex in index until index + tag.length) offsets[tagIndex] = result.length
            tag.symbol?.let { symbol ->
                for (symbolIndex in result.length until result.length + symbol.length) sources[symbolIndex] = -1
                produced[index] = result.length until result.length + symbol.length
                result.append(symbol)
            }
            index += tag.length
            val styles = when {
                tag.name != "span" -> tag.styles
                // A span closes the innermost one open, whatever styles it set, so it has to remember them.
                tag.isClosing -> spans.removeLastOrNull() ?: continue
                tag.isSelfClosing -> continue
                else -> tag.styles.also { spans.add(it) }
            }
            styles.forEach { style ->
                val styleIndex = style.ordinal
                if (style == Formatting.Style.COLOR) {
                    // A colour inside another takes its place until it ends, so the one around it is cut in two.
                    if (colors.isNotEmpty()) formatting.addRange(starts[styleIndex], result.length, style, colors.last())
                    if (tag.isClosing) colors.removeLastOrNull() else colors.add(tag.color)
                    starts[styleIndex] = result.length
                } else if (tag.isClosing) {
                    // Nested tags of one style (`<b><strong>`) are one range, ending with the outermost.
                    if (depths[styleIndex] > 0 && --depths[styleIndex] == 0) formatting.addRange(starts[styleIndex], result.length, style)
                } else if (!tag.isSelfClosing && depths[styleIndex]++ == 0) {
                    starts[styleIndex] = result.length
                }
            }
        }
        offsets[text.length] = result.length
        Formatting.Style.entries.forEach { style ->
            if (depths[style.ordinal] > 0) formatting.addRange(starts[style.ordinal], result.length, style)
        }
        if (colors.isNotEmpty()) formatting.addRange(starts[Formatting.Style.COLOR.ordinal], result.length, Formatting.Style.COLOR, colors.last())
        return Stripped(text = result.toString(), formatting = formatting.sortedWith(compareBy({ it.start }, { it.style })), offsets = offsets, sources = sources, produced = produced, pictures = pictures)
    }

    /** The tag that writes [style], without its angle brackets or attributes: `b`, `i`, `u`… */
    public fun tagOf(style: Formatting.Style): String = when (style) {
        Formatting.Style.BOLD -> "b"
        Formatting.Style.ITALIC -> "i"
        Formatting.Style.UNDERLINE -> "u"
        Formatting.Style.STRIKETHROUGH -> "s"
        Formatting.Style.SUPERSCRIPT -> "sup"
        Formatting.Style.SUBSCRIPT -> "sub"
        Formatting.Style.COLOR -> "span"
    }

    /** Adds the range, joined onto one of the same style it continues (`<b>a</b><b>b</b>`), unless it is empty. */
    private fun MutableList<Formatting>.addRange(start: Int, end: Int, style: Formatting.Style, color: Int? = null) {
        if (end <= start) return
        val previous = indexOfLast { it.style == style }
        val isContinued = previous >= 0 && this[previous].end == start && this[previous].color == color
        if (isContinued) this[previous] = this[previous].copy(end = end) else add(Formatting(start, end, style, color))
    }

    /** Whether a line break read at [index] stands between words, which a space then keeps apart, rather than beside a space. */
    private fun Tag.separatesWords(result: StringBuilder, text: String, index: Int) =
        result.isNotEmpty() && !result.last().isWhitespace() && text.getOrNull(index + length)?.isWhitespace() == false

    /**
     * A tag read at a `<`, with the styles it opens or closes; none for one that is read only to be dropped. A closing
     * tag has no [attributes].
     */
    internal class Tag(
        val name: String,
        val styles: Set<Formatting.Style>,
        val isClosing: Boolean,
        val isSelfClosing: Boolean,
        val length: Int,
        val attributes: MarkupAttributes.Read?,
        val symbol: String?,
    ) {
        /** The colour an opening tag with [Formatting.Style.COLOR] sets. */
        val color get() = attributes?.let { MarkupAttributes.colorOf(it.attributes) }
    }

    /** The tag starting at [start] of [text], or null where none does. */
    internal fun tagAt(text: String, start: Int): Tag? {
        var index = start + 1
        val isClosing = text.getOrNull(index) == '/'
        if (isClosing) index++
        val nameStart = index
        if (text.getOrNull(index)?.isLetter() != true) return null
        while (index < text.length && index - nameStart <= longestTagName && text[index].isLetterOrDigit()) index++
        val name = text.substring(nameStart, index).lowercase()
        val style = tags[name]
        if (style == null && name !in ignoredTags) return null
        val attributes = if (isClosing) null else MarkupAttributes.read(text, index, allowsBareNames = name == "sym" || name == IMAGE) ?: return null
        if (attributes != null) index = attributes.end
        val isSelfClosing = !isClosing && text.getOrNull(index) == '/'
        if (isSelfClosing) index++
        if (text.getOrNull(index) != '>') return null
        return Tag(
            name = name,
            styles = style?.let(::setOf) ?: if (name == "span" && attributes != null) MarkupAttributes.spanStyles(attributes.attributes) else emptySet(),
            isClosing = isClosing,
            isSelfClosing = isSelfClosing,
            length = index + 1 - start,
            attributes = attributes,
            symbol = if (name == "sym") attributes?.attributes?.firstNotNullOfOrNull { if (it.value.isEmpty()) MarkupSymbols.symbolOf(it.name) else null } else null,
        )
    }
}
