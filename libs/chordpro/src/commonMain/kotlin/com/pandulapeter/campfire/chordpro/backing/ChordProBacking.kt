/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING

/**
 * A song's backing style: the `{x_campfire_backing: <id or name>}` directive naming the one it plays, and the
 * `{start_of_x_campfire_backing: name="…"}` environments writing the styles of its own, read and written. The parser
 * leaves both out of the song, so nothing of them is drawn. Reading is total; writing edits the text, keeping every byte
 * of a style that did not change.
 */
public object ChordProBacking {

    private const val START = "{start_of_$BACKING: "
    private const val END = "{end_of_$BACKING}"
    private val nameAttributeRegex = Regex("(?:^|[ \\t])name[ \\t]*=[ \\t]*(?:\"([^\"]*)\"|'([^']*)')")

    /** The style [metadata]'s song names (a built-in's id, or the name of a style environment), or null for none. */
    public fun styleNameOf(metadata: ChordProMetadata): String? = metadata.custom[BACKING]?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    /** Every style environment of [text], in the order written, a style with no track or no name among them. */
    public fun stylesIn(text: String): List<BackingStyle> {
        val lines = ChordProLines.splitLines(text)
        return environmentsIn(lines).map { it.styleOf(lines) }
    }

    /** The first style environment of [text] named [name], or null where none is. */
    public fun styleIn(text: String, name: String): BackingStyle? = stylesIn(text).firstOrNull { it.name == name.trim() }

    /** [style] as an environment of its own, its steps aligned in one column. */
    public fun linesOf(style: BackingStyle): List<String> {
        val column = (style.tracks.maxOfOrNull { BackingTrackLines.header(it).length } ?: 0) + 1
        return listOf(startLine(style.name)) + style.tracks.map { BackingTrackLines.write(it, column) } + END
    }

    /**
     * [text] with [style] written into the first environment of its name, or appended at the end of the song where it has
     * none. A track line that still reads as the track it stands for is kept as written, and so is every line that is no
     * track (a comment, a blank line), so a style that did not change leaves the text as it was, byte for byte.
     */
    public fun withStyle(text: String, style: BackingStyle): String {
        val lines = ChordProLines.splitLines(text)
        val environment = environmentsIn(lines).firstOrNull { it.name == style.name }
        if (environment == null) {
            val existing = if (text.isEmpty()) emptyList() else lines
            val separator = if (existing.lastOrNull()?.isNotBlank() == true) listOf("") else emptyList()
            return ChordProLines.joinLines(existing + separator + linesOf(style), text)
        }
        if (environment.styleOf(lines) == style) return text
        val body = lines.subList(environment.start + 1, environment.end)
        val newBody = mutableListOf<String>()
        var trackIndex = 0
        var insertionIndex = -1
        var column = 0
        body.forEach { line ->
            if (BackingTrackLines.read(line) == null) {
                newBody += line
                return@forEach
            }
            column = BackingTrackLines.stepsColumn(line) ?: column
            val track = style.tracks.getOrNull(trackIndex++) ?: return@forEach
            newBody += if (BackingTrackLines.read(line) == track) line else BackingTrackLines.write(track, column)
            insertionIndex = newBody.size
        }
        val added = style.tracks.drop(trackIndex).map { BackingTrackLines.write(it, column) }
        newBody.addAll(if (insertionIndex < 0) newBody.size else insertionIndex, added)
        return ChordProLines.joinLines(lines.subList(0, environment.start + 1) + newBody + lines.subList(environment.end, lines.size), text)
    }

    /**
     * [text] naming [name] as the style it plays, in its first `{x_campfire_backing}` line, else one added at the end of
     * the directives the song opens with; null takes every such line out.
     */
    public fun withStyleName(text: String, name: String?): String {
        val lines = ChordProLines.splitLines(text).toMutableList()
        val indexes = ChordProLineScanner.scan(lines).filter { !it.isDelegated && it.directive?.name == BACKING }.map { it.index }.toList()
        val typed = name?.let(ChordProDirectiveValues::typed)?.trim()?.takeIf { it.isNotEmpty() }
        if (typed == null) {
            indexes.reversed().forEach { lines.removeAt(it) }
        } else {
            val line = "{$BACKING: $typed}"
            val first = indexes.firstOrNull()
            when {
                first == null -> lines.add(ChordProHeaderLayout.headerEndIndex(lines), line)
                lines[first].trim() != line -> lines[first] = line
                else -> return text
            }
        }
        return ChordProLines.joinLines(lines, text)
    }

    /** A style environment: its start line, the index after its body (its end line, or the text's end), and its name. */
    private class Environment(val start: Int, val end: Int, val name: String) {

        fun styleOf(lines: List<String>) = BackingStyle(name = name, tracks = lines.subList(start + 1, end).mapNotNull(BackingTrackLines::read))
    }

    private fun environmentsIn(lines: List<String>): List<Environment> {
        val environments = mutableListOf<Environment>()
        var start = -1
        var name = ""
        ChordProLineScanner.scan(lines).forEach { line ->
            if (line.environment != BACKING && line.environmentAfter == BACKING) {
                start = line.index
                name = nameOf(line.directive?.value)
            } else if (line.environment == BACKING && line.environmentAfter != BACKING && start >= 0) {
                environments += Environment(start, line.index, name)
                start = -1
            }
        }
        if (start >= 0) environments += Environment(start, lines.size, name)
        return environments
    }

    /** The `name` attribute of an environment's [value], or the whole value where it is written as no attributes. */
    private fun nameOf(value: String?): String {
        val trimmed = value?.trim().orEmpty()
        val match = nameAttributeRegex.find(trimmed) ?: return if ('=' in trimmed) "" else trimmed
        return match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
    }

    private fun startLine(name: String): String {
        val typed = ChordProDirectiveValues.typed(name).trim()
        val quoted = when {
            '"' !in typed -> "\"$typed\""
            '\'' !in typed -> "'$typed'"
            else -> "\"${typed.filterNot { it == '"' }}\""
        }
        return "${START}name=$quoted}"
    }
}
