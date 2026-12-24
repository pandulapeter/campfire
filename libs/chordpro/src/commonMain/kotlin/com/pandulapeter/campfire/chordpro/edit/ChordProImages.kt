/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.model.ChordProSummary
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageTags
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * The pictures a song's text names in its `{image}` directives and its `<img>` tags, read and rewritten in the text
 * itself, every other byte of it left as it was, since what comes out of here is written back to the user's own file.
 *
 * Both read every directive and tag generously, wherever it stands: one the song draws, an asset definition
 * (`{image: id=a src=x.png}`), one with a selector (`{image-piano: …}`), one inside an environment handed to another
 * program, and one on a `#` line. What they find decides which of the library's pictures are kept, exported, and
 * guarded from a sync deletion, so a picture is never lost because the line naming it was commented out for a moment or
 * is not drawn on this device. [ChordProSummary.imageSources] holds the same set.
 */
public object ChordProImages {

    /**
     * Every file an image directive or an `<img>` tag in [text] names, never an empty one: a quoted name both as drawn, a backslash
     * escaping the character after it, and as written up to its first closing quote, so that a picture is kept whichever
     * of the two it was saved under.
     */
    public fun referencedSources(text: String): Set<String> = linesOf(text)
        .flatMapTo(mutableSetOf()) { line -> ChordProImageDirectives.keptSourcesOn(line) }

    /**
     * Every file an image directive or an `<img>` tag in [text] names as written, a backslash being text like any other: the ones
     * [withSourcesRewritten] rewrites, and so the ones an import looks for (a Windows path in quotes, `"art\chart.png"`,
     * is a path to it, never the `artchart.png` its escapes would make). A part of [referencedSources].
     */
    public fun writtenSources(text: String): Set<String> = linesOf(text)
        .flatMapTo(mutableSetOf()) { line -> ChordProImageDirectives.sourcesOn(line).ifEmpty { ChordProImageTags.sourcesOn(line) }.map { it.value } }

    /**
     * [text] with the file of every image directive and tag [referencedSources] reads replaced by what [rewrite] makes of it,
     * or left as it is where [rewrite] returns null or a value holding a line break. Only the value changes: it is
     * quoted where the new one needs quotes and nowhere else, and the short form `{image: x.png}` stays short. A text
     * with nothing to rewrite returns unchanged.
     */
    public fun withSourcesRewritten(text: String, rewrite: (String) -> String?): String {
        val lines = linesOf(text)
        var isChanged = false
        val rewritten = lines.map { line ->
            val directives = ChordProImageDirectives.sourcesOn(line)
            val sources = directives.ifEmpty { ChordProImageTags.sourcesOn(line) }
            if (sources.isEmpty()) return@map line
            val builder = StringBuilder(line)
            // From the last one back, so the ranges of the ones before it still point where they did.
            sources.asReversed().forEach { source ->
                // A line break would carry the rest of the directive onto a line of its own.
                val replacement = rewrite(source.value)?.takeIf { it != source.value && it.none(::isLineBreak) } ?: return@forEach
                builder.setRange(source.writtenRange.first, source.writtenRange.last + 1, if (directives.isEmpty()) ChordProImageTags.written(replacement) else ChordProImageDirectives.written(replacement))
                isChanged = true
            }
            builder.toString()
        }
        return if (isChanged) ChordProLines.joinLines(rewritten, text) else text
    }

    /**
     * [text] without the image directives and the `<img>` tags whose file is [source], commented-out ones included, so that
     * nothing in it names the file any more: a directive goes with its line, a tag from among the words, which stay. A text
     * naming it nowhere returns unchanged.
     */
    public fun withoutImage(text: String, source: String): String {
        val lines = linesOf(text)
        var isChanged = false
        val kept = lines.mapNotNull { line ->
            if (source !in ChordProImageDirectives.keptSourcesOn(line)) return@mapNotNull line
            isChanged = true
            ChordProImageTags.withoutTagsNaming(line, source)?.takeIf { it.isNotBlank() }
        }
        return if (!isChanged) text else ChordProLines.joinLines(kept, text)
    }

    /**
     * The line that draws the picture in [src], quoted where it needs to be: what the editor inserts. A line break in
     * [src] is written as a space, so the directive stays one line.
     */
    public fun directive(src: String): String {
        val value = ChordProImageDirectives.written(src.map { if (isLineBreak(it)) ' ' else it }.joinToString(""))
        return "{${ChordProImageDirectives.IMAGE}: ${ChordProImageDirectives.SRC}=$value}"
    }

    /**
     * The attributes of the `{image}` directive written on [line] alone, as the song view reads them (keys lowercase, the
     * short form's file as `src`, a flag with an empty value), or null where [line] is no image directive.
     */
    public fun attributesOn(line: String): Map<String, String>? =
        imageValueOf(line)?.let { (_, value) -> ChordProImageDirectives.attributeMap(ChordProImageDirectives.attributes(value)) }

    /**
     * [text] with the `{image}` directive on its line [line] given the attributes [changes] names: each written where it
     * stands (the first of a repeated key), quoted only where it needs to be, added at the directive's end where it is not
     * there, or taken out where its value is null. Everything else on the line stays as written; a line that is no image
     * directive is left alone.
     */
    public fun withAttributes(text: String, line: Int, changes: Map<String, String?>): String {
        val lines = ChordProLines.splitLines(text)
        val written = lines.getOrNull(line) ?: return text
        val (start, value) = imageValueOf(written) ?: return text
        val attributes = ChordProImageDirectives.attributes(value)
        val edits = mutableListOf<Pair<IntRange, String>>()
        val end = value.trimEnd().length
        val added = StringBuilder()
        changes.forEach { (key, changed) ->
            val attribute = attributes.firstOrNull { it.key == key }
            when {
                attribute != null && changed != null -> edits += attribute.writtenRange to ChordProImageDirectives.written(changed)
                attribute != null -> edits += removalOf(value, attribute.writtenRange.first - key.length - 1, attribute.writtenRange.last + 1) to ""
                changed != null -> added.append(" $key=${ChordProImageDirectives.written(changed)}")
            }
        }
        if (added.isNotEmpty()) edits += end until end to added.toString()
        if (edits.isEmpty()) return text
        val edited = StringBuilder(value)
        edits.sortedByDescending { it.first.first }.forEach { (range, replacement) -> edited.setRange(range.first, range.last + 1, replacement) }
        val rewritten = written.substring(0, start) + edited + written.substring(start + value.length)
        return ChordProLines.joinLines(lines.toMutableList().also { it[line] = rewritten }, text)
    }

    /**
     * [text] with the `{image}` directive on its line [line] drawing the picture in [src] instead, every other attribute
     * kept as written, as [withSourcesRewritten] rewrites one.
     */
    public fun withSourceOn(text: String, line: Int, src: String): String {
        val lines = ChordProLines.splitLines(text)
        val written = lines.getOrNull(line) ?: return text
        val rewritten = withSourcesRewritten(written) { src }
        return if (rewritten == written) text else ChordProLines.joinLines(lines.toMutableList().also { it[line] = rewritten }, text)
    }

    /**
     * What of [value] goes with the attribute written from [start] (its key, which its `=` and value follow) until [end]:
     * the space before it, or where nothing stands before it, the space after it, so that the rest keeps its spacing.
     */
    private fun removalOf(value: String, start: Int, end: Int): IntRange {
        val before = (start downTo 1).firstOrNull { !value[it - 1].isWhitespace() } ?: 0
        if (before > 0) return before until end
        val after = (end until value.length).firstOrNull { !value[it].isWhitespace() } ?: value.length
        return start until after
    }

    /** Where the value of the `{image}` directive on [line] starts in it, and the value; null for any other line. */
    private fun imageValueOf(line: String): Pair<Int, String>? {
        val start = line.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val directiveLine = line.substring(start).trimEnd()
        if (!directiveLine.startsWith('{') || !directiveLine.endsWith('}')) return null
        val directive = ChordProDirectives.matchDirective(directiveLine) ?: return null
        if (!ChordProImageDirectives.isImageName(directive.name)) return null
        val valueStart = ChordProDirectives.directiveValueStart(directiveLine) ?: return null
        return start + valueStart to directiveLine.substring(valueStart, directiveLine.length - 1)
    }

    private fun isLineBreak(character: Char) = character == '\n' || character == '\r'

    private fun linesOf(text: String) =
        ChordProImageTags.withSplitTagsJoined(ChordProContinuations.withDirectivesJoined(ChordProLines.splitLines(text)) { ChordProImageDirectives.isImageName(it.name) })
}
