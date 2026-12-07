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

import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_STYLE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.META
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.SOURCE_COMMENT

/**
 * A song's backing style, read and written: the `{x_campfire_backing: <id or name>}` directive naming the one it plays,
 * and the styles of its own, each an `{x_campfire_style: name="…"}` line and the `{x_campfire_track: …}` lines after it
 * up to the next style line, wherever they stand. They are `x_` directives, which every other ChordPro program ignores
 * and the parser keeps out of the song, so nothing of them is drawn. Reading is total; writing edits the text, keeping
 * every byte of a style that did not change, and normalizes the style first ([BackingStyle.normalized]).
 */
public object ChordProBacking {

    /**
     * The style [metadata]'s song names, or null for none: the name of a style of the song's own, which wins where a
     * built-in has the same id, else a built-in's id, which whoever plays it resolves.
     */
    public fun styleNameOf(metadata: ChordProMetadata): String? = metadata.custom[BACKING]?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    /** Every style of [text], in the order written, a style with no track or no name among them. */
    public fun stylesIn(text: String): List<BackingStyle> = blocksIn(text).map { it.style }

    /** The first style of [text] named [name] (as [BackingStyle.normalized] writes it), or null where none is. */
    public fun styleIn(text: String, name: String): BackingStyle? = BackingNormalization.name(name).let { normalized ->
        stylesIn(text).firstOrNull { it.name == normalized }
    }

    /** [style] as the lines of a new style, normalized, its steps aligned in one column. */
    public fun linesOf(style: BackingStyle): List<String> {
        val normalized = style.normalized()
        val column = (normalized.tracks.maxOfOrNull(BackingTrackLines::headerEnd) ?: 0) + 1
        return listOf(BackingStyleLines.write(normalized, written = null)) + normalized.tracks.map { BackingTrackLines.write(it, column) }
    }

    /**
     * [text] with [style], normalized, written over the first style of its name, or as a new one where it has none:
     * directly after the `{x_campfire_backing}` line, else at the end of the directives the song opens with.
     *
     * Each track line of the style is matched to the first unused track with the same name and instrument, the rest in
     * order to the tracks left; a line still reading as its track is kept as written, one that does not is rewritten in
     * its own column, one left unmatched is dropped, and tracks left over are added after the last track line, in its
     * column. Every other line is kept, so a style that did not change leaves the text as it was, byte for byte. The
     * order of the tracks already written is the file's: a style that only reorders them changes nothing.
     */
    public fun withStyle(text: String, style: BackingStyle): String {
        val normalized = style.normalized()
        val blocks = blocksIn(text)
        val block = blocks.firstOrNull { it.header.name == normalized.name } ?: return withNewStyle(text, normalized, blocks)
        if (block.style == normalized) return text
        val edit = BackingEdit()
        if (block.header.beats != normalized.beats || block.header.unit != normalized.unit) {
            edit.replace(block.styleLine, BackingStyleLines.write(normalized, block.header))
        }
        val written = block.trackLines.mapNotNull { line -> BackingTrackLines.read(line.directive?.value)?.let { line to it } }
        val matches = matchTracks(written.map { it.second }, normalized.tracks)
        val column = written.asReversed().firstNotNullOfOrNull { BackingTrackLines.stepsColumn(it.first.raw) }
            ?: ((normalized.tracks.maxOfOrNull(BackingTrackLines::headerEnd) ?: 0) + 1)
        var lastKept: ChordProLineScanner.ScannedLine? = null
        written.forEachIndexed { index, (line, track) ->
            val match = matches[index]
            when {
                match == null -> edit.replace(line, null)
                normalized.tracks[match] == track -> lastKept = line
                else -> {
                    edit.replace(line, BackingTrackLines.write(normalized.tracks[match], BackingTrackLines.stepsColumn(line.raw) ?: column))
                    lastKept = line
                }
            }
        }
        val after = lastKept ?: block.styleLine
        val added = normalized.tracks.indices.filter { it !in matches }
        edit.insert(after.index + after.writtenLines.size, added.map { BackingTrackLines.write(normalized.tracks[it], column) })
        return edit.applyTo(text)
    }

    /**
     * [text] naming [name] as the style it plays, in its first `{x_campfire_backing}` line (or `{meta: x_campfire_backing …}`,
     * one written over several lines included), the others taken out, else in one added at the end of the directives the
     * song opens with; null takes every such line out. The name is written as [BackingStyle.normalized] writes a style's.
     */
    public fun withStyleName(text: String, name: String?): String {
        val typed = name?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val lines = ChordProContinuations.withDirectivesJoined(ChordProLines.splitLines(text), ::isStyleName)
        val newLine = "{$BACKING: $typed}"
        val kept = mutableListOf<String>()
        var hasWritten = false
        lines.forEach { line ->
            val directive = line.trim().takeUnless { it.startsWith(SOURCE_COMMENT) }?.let(ChordProDirectives::matchDirective)
            if (directive == null || !isStyleName(directive)) {
                kept += line
            } else if (typed != null && !hasWritten) {
                kept += if (styleNameOn(directive) == typed) line else newLine
                hasWritten = true
            }
        }
        if (typed != null && !hasWritten) kept.add(ChordProHeaderLayout.headerEndIndex(kept), newLine)
        return if (kept == lines) text else ChordProLines.joinLines(kept, text)
    }

    /** Whether [directive] names the style a song plays, read as the parser reads it into [ChordProMetadata.custom]. */
    private fun isStyleName(directive: ChordProDirectives.Directive) =
        directive.name == BACKING || (directive.name == META && directive.value?.trim()?.substringBefore(' ')?.trim() == BACKING)

    private fun styleNameOn(directive: ChordProDirectives.Directive): String {
        val value = directive.value?.trim().orEmpty()
        return (if (directive.name == META) value.substringAfter(' ', missingDelimiterValue = "") else value).trim()
    }

    private fun withNewStyle(text: String, style: BackingStyle, blocks: List<Block>): String {
        if (text.isEmpty()) return linesOf(style).joinToString("\n")
        val lines = ChordProLines.splitLines(text)
        val named = ChordProLineScanner.read(text).firstOrNull { line -> line.directive?.let(::isStyleName) == true }
        val wanted = named?.let { it.index + it.writtenLines.size } ?: ChordProHeaderLayout.headerEndIndex(lines)
        val edit = BackingEdit()
        edit.insert(safeIndex(text, wanted, blocks), linesOf(style))
        return edit.applyTo(text)
    }

    /**
     * [index], or the nearest place a new style's line can go without taking the track lines after it: one standing in
     * a style moves before its style line, one before track lines of no style after them.
     */
    private fun safeIndex(text: String, index: Int, blocks: List<Block>): Int {
        val backingLines = ChordProLineScanner.read(text).filter { it.directive?.name == BACKING_STYLE || it.directive?.name == BACKING_TRACK }.toList()
        val next = backingLines.firstOrNull { it.index >= index } ?: return index
        if (next.directive?.name == BACKING_STYLE) return index
        blocks.firstOrNull { block -> block.trackLines.any { it.index == next.index } }?.let { return it.styleLine.index }
        val lastOrphan = backingLines.dropWhile { it !== next }.takeWhile { it.directive?.name == BACKING_TRACK }.last()
        return lastOrphan.index + lastOrphan.writtenLines.size
    }

    /**
     * The index in [tracks] each of [written] is matched to, null for one left unmatched: the first unused track with
     * the same name and instrument, else the first unused one in order.
     */
    private fun matchTracks(written: List<BackingTrack>, tracks: List<BackingTrack>): List<Int?> {
        val isUsed = BooleanArray(tracks.size)
        val matches = written.map { track ->
            tracks.indices.firstOrNull { !isUsed[it] && tracks[it].name == track.name && tracks[it].instrument == track.instrument }?.also { isUsed[it] = true }
        }
        return matches.map { match -> match ?: tracks.indices.firstOrNull { !isUsed[it] }?.also { isUsed[it] = true } }
    }

    /** A style as written: its style line, what that says, and the track directives after it up to the next style line. */
    private class Block(val styleLine: ChordProLineScanner.ScannedLine, val trackLines: List<ChordProLineScanner.ScannedLine>) {

        val header = BackingStyleLines.read(styleLine.directive?.value)

        val style = BackingStyle(
            name = header.name,
            tracks = trackLines.mapNotNull { BackingTrackLines.read(it.directive?.value) },
            beats = header.beats,
            unit = header.unit,
        )
    }

    private fun blocksIn(text: String): List<Block> {
        val blocks = mutableListOf<Block>()
        var styleLine: ChordProLineScanner.ScannedLine? = null
        var trackLines = mutableListOf<ChordProLineScanner.ScannedLine>()
        ChordProLineScanner.read(text).forEach { line ->
            when (line.directive?.name) {
                BACKING_STYLE -> {
                    styleLine?.let { blocks += Block(it, trackLines) }
                    styleLine = line
                    trackLines = mutableListOf()
                }
                // One before every style line belongs to none.
                BACKING_TRACK -> if (styleLine != null) trackLines += line
            }
        }
        styleLine?.let { blocks += Block(it, trackLines) }
        return blocks
    }
}
