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

import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.GridSectionGrooves
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GROOVE_END
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GROOVE_START
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.META
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.SOURCE_COMMENT

/**
 * A song's backing style, read and written: the `{x_campfire_backing: <id or name>}` directive naming the one it plays,
 * and the styles of its own, each a block wherever it stands: an `{x_campfire_start_of_groove: label="…"}` line, the
 * `{x_campfire_track: …}` and `{x_campfire_fill: …}` lines after it, and an `{x_campfire_end_of_groove}` line (a block
 * left open ends at the next start line or the text's end). They are `x_` directives, which every other ChordPro program ignores
 * and the parser keeps out of the song, so nothing of them is drawn. Reading is total; writing edits the text, keeping
 * every byte of a style that did not change, and normalizes the style first ([BackingStyle.normalized]).
 */
public object ChordProBacking {

    /**
     * The style [metadata]'s song names, or null for none: the name of a style of the song's own, which wins where a
     * built-in has the same id, else a built-in's id, which whoever plays it resolves. A line naming nothing is passed
     * over for the next that does.
     */
    public fun styleNameOf(metadata: ChordProMetadata): String? = metadata.custom[BACKING]?.firstNotNullOfOrNull { name -> name.trim().takeIf { it.isNotEmpty() } }

    /**
     * Whether [text] may define a groove of its own, found by a case-blind search for the directive opening one, so that a
     * caller walking many files walks [stylesIn] only for those that may.
     */
    public fun mayDefineStyles(text: String): Boolean = ChordProVocabulary.mayHold(text, GROOVE_START)

    /**
     * Every groove [text] references, each once, as [BackingStyle.normalized] writes a name: the one its
     * `{x_campfire_backing}` line names, and every one a section or any later directive names by an `x_campfire_backing`
     * attribute, or an `x_campfire_` directive by a `backing` one (`documentation/BACKING_FORMAT.md`). A groove none of them
     * names is one nothing plays.
     */
    public fun grooveReferencesIn(text: String): Set<String> = setOfNotNull(playedStyleName(text)) + GridSectionGrooves.referencesIn(text)

    /** Every style of [text], in the order written, a style with no track or no name among them. */
    public fun stylesIn(text: String): List<BackingStyle> = blocksIn(text).map { it.style }

    /**
     * The first style of [text] named [name], or null where none is. Both names are compared as [BackingStyle.normalized]
     * writes one, so a style line typed by hand (`name="Rock [live]"`) is found by the name it is read back with.
     */
    public fun styleIn(text: String, name: String): BackingStyle? = BackingNormalization.name(name).let { normalized ->
        blocksIn(text).firstOrNull { it.name == normalized }?.style
    }

    /**
     * Every line of [text] outside its styles (their start, track, and end lines), trimmed, blank ones left out: what tells
     * apart two files of equal styles, a line a later version wrote among them included.
     */
    public fun linesBesideStyles(text: String): List<String> {
        val inStyles = blocksIn(text).flatMap { block -> block.lines.map { it.index } }.toSet()
        return ChordProLineScanner.read(text).filter { it.index !in inStyles }.flatMap { it.writtenLines }.map { it.trim() }.filter { it.isNotEmpty() }.toList()
    }

    /**
     * [style] as the lines of a new style, normalized: its start line, its tracks with their steps aligned in one column,
     * and its end line; a style read only ([BackingStyle.needsNewerVersion]) as the lines it was read from, its start line
     * renamed where its name changed.
     */
    public fun linesOf(style: BackingStyle): List<String> {
        val normalized = style.normalized()
        normalized.writtenLines?.takeIf { it.isNotEmpty() }?.let { written -> return writtenLinesOf(written, normalized.name) }
        val column = (normalized.tracks.maxOfOrNull(BackingTrackLines::headerEnd) ?: 0) + 1
        return listOf(BackingStyleLines.write(normalized)) + normalized.tracks.map { BackingTrackLines.write(it, column) } + BackingStyleLines.END_LINE
    }

    /**
     * [text] with [style], normalized, written over the first style of its name where it stands, or as a new one where it
     * has none: at the top, after the directives the song opens with (its metadata, and the grooves written there), before
     * its first section, a comment or a hidden grid among them ([ChordProHeaderLayout.headerEndIndex]), or before the
     * block that place stands inside, so that a new block never takes another's lines.
     *
     * Each track line of the style is matched to the first unused track with the same name and instrument, the rest in
     * order to the tracks left; a line still reading as its track is kept as written, one that does not is rewritten in
     * its own column, and one left unmatched is dropped. The track lines kept are then put in the style's order among
     * the places they stand in, and a track left over goes in its column right after the line of the track before it
     * in the style (before the first track line, or after the start line, where none is before it). Every other line is
     * kept, the end line and its absence included, so a style that did not change leaves the text as it was, byte for
     * byte.
     */
    public fun withStyle(text: String, style: BackingStyle): String {
        val normalized = style.normalized()
        val blocks = blocksIn(text)
        val block = blocks.firstOrNull { it.name == normalized.name } ?: return withNewStyle(text, normalized, blocks)
        if (block.style == normalized) return text
        // A style this version cannot read is never rewritten by it; one written in its place goes in whole, as written.
        if (block.style.needsNewerVersion) return text
        val edit = BackingEdit()
        if (normalized.writtenLines != null) {
            edit.replace(block.styleLine, linesOf(normalized))
            (block.trackLines + listOfNotNull(block.endLine)).forEach { edit.replace(it, newLine = null) }
            return edit.applyTo(text)
        }
        val header = block.style
        if (header.beats != normalized.beats || header.unit != normalized.unit || header.swing != normalized.swing || header.attributes != normalized.attributes) {
            edit.replace(block.styleLine, BackingStyleLines.write(normalized))
        }
        val written = block.trackLines.mapNotNull { line -> BackingTrackLines.read(line.directive)?.let { line to it } }
        val matches = matchTracks(written.map { it.second }, normalized.tracks)
        val column = written.asReversed().firstNotNullOfOrNull { BackingTrackLines.stepsColumn(it.first.raw) }
            ?: ((normalized.tracks.maxOfOrNull(BackingTrackLines::headerEnd) ?: 0) + 1)
        writeTracks(edit, block, normalized, written, matches, column)
        return edit.applyTo(text)
    }

    /**
     * The track lines of [block] as [style] writes them, [written] being its lines that read as tracks and [matches] the
     * index in the style's tracks each is matched to. The matched lines keep their places as a set, each place taking
     * the line of the track the style's order puts there, so that an unchanged order moves nothing.
     */
    private fun writeTracks(
        edit: BackingEdit,
        block: Block,
        style: BackingStyle,
        written: List<Pair<ChordProLineScanner.ScannedLine, BackingTrack>>,
        matches: List<Int?>,
        column: Int,
    ) {
        val newLines = written.mapIndexed { index, (line, track) ->
            matches[index]?.let { match ->
                if (style.tracks[match] == track) line.writtenLines else listOf(BackingTrackLines.write(style.tracks[match], BackingTrackLines.stepsColumn(line.raw) ?: column))
            }
        }
        val places = written.indices.filter { matches[it] != null }
        val ordered = places.sortedBy { matches[it] }
        places.forEachIndexed { position, place ->
            val line = written[place].first
            val newLine = newLines[ordered[position]].orEmpty()
            if (newLine != line.writtenLines) edit.replace(line, newLine)
        }
        written.indices.filter { matches[it] == null }.forEach { edit.replace(written[it].first, newLine = null) }
        val placed = ordered.mapNotNull { matches[it] }
        style.tracks.indices.filter { it !in matches }.forEach { added ->
            val before = placed.count { it < added }
            val index = when {
                before > 0 -> written[places[before - 1]].first.let { it.index + it.writtenLines.size }
                places.isNotEmpty() -> written[places.first()].first.index
                else -> block.styleLine.index + block.styleLine.writtenLines.size
            }
            edit.insert(index, listOf(BackingTrackLines.write(style.tracks[added], column)))
        }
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

    /**
     * [text] with the styles named [name] named [newName] instead, both as [BackingStyle.normalized] writes a name:
     * the `name` of every style line of that name rewritten where it stands, every other attribute and every other line
     * kept as written, and the `{x_campfire_backing}` line and every section's groove ([ChordProGridSections.withGroove])
     * renamed with them where they name that style. Every line of
     * the name is renamed, not the first alone, since a later one would otherwise take the old name's place. [text]
     * itself where no style has that name, or the new one is empty or already a style's (its own included), so that a
     * rename never hides one style behind another.
     */
    public fun withStyleRenamed(text: String, name: String, newName: String): String {
        val typed = BackingNormalization.name(newName)
        val normalized = BackingNormalization.name(name)
        val blocks = blocksIn(text)
        val renamedBlocks = blocks.filter { it.name == normalized }
        if (renamedBlocks.isEmpty() || typed.isEmpty() || blocks.any { it.name == typed }) return text
        val edit = BackingEdit()
        renamedBlocks.forEach { block -> edit.replace(block.styleLine, BackingStyleLines.renamed(block.styleLine.directive?.value, typed)) }
        val renamed = edit.applyTo(text)
        val named = if (playedStyleName(text) == normalized) withStyleName(renamed, typed) else renamed
        return GridSectionGrooves.withGroovesRenamed(named, normalized, typed)
    }

    /**
     * [text] without the styles named [name] (as [BackingStyle.normalized] writes it): each one's start, track, and end
     * lines taken out, every other line kept as written. Every style of the name goes, not the first alone, since a
     * later one would otherwise take its place, and a second call remove that too. Where the `{x_campfire_backing}` line
     * names it, that line goes as well, and so does every section's groove naming it, so that neither the song nor a
     * section ever plays a built-in of that id instead by surprise; the caller names the next style.
     */
    public fun withoutStyle(text: String, name: String): String {
        val normalized = BackingNormalization.name(name)
        val removed = blocksIn(text).filter { it.name == normalized }
        if (removed.isEmpty()) return text
        val edit = BackingEdit()
        removed.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
        val without = edit.applyTo(text)
        val unnamed = if (playedStyleName(text) == normalized) withStyleName(without, null) else without
        return GridSectionGrooves.withGroovesRenamed(unnamed, normalized, null)
    }

    /**
     * [text] playing [style], normalized, wherever it played the styles named [name]: those taken out, the
     * `{x_campfire_backing}` line and every section's groove naming [name] naming [style] instead, and [style] written as
     * [withStyle] writes it, over a style of its name where there is one. So a groove replaced is replaced for every
     * section playing it, and none is left naming one that is gone.
     */
    public fun withStyleReplaced(text: String, name: String, style: BackingStyle): String {
        val normalized = style.normalized()
        return withStyle(withNamesMoved(text, name, normalized.name), normalized)
    }

    /**
     * [text] naming [reference] (a built-in's id) wherever it named the styles named [name], those taken out: how a style
     * equal to a built-in is written into a song, by the id alone.
     */
    public fun withStyleReferenced(text: String, name: String, reference: String): String = withNamesMoved(text, name, reference)

    /** [written], a style's lines as read, its start line naming [name] where it names another. */
    private fun writtenLinesOf(written: List<String>, name: String): List<String> {
        val styleLine = ChordProLineScanner.read(written.joinToString("\n")).firstOrNull { it.directive?.name == GROOVE_START } ?: return written
        val value = styleLine.directive?.value
        if (BackingNormalization.name(BackingStyleLines.read(value).name) == name) return written
        val edit = BackingEdit()
        edit.replace(styleLine, BackingStyleLines.renamed(value, name))
        return ChordProLines.splitLines(edit.applyTo(written.joinToString("\n")))
    }

    /** [text] without the styles named [name], every line naming one (the song's and the sections') naming [newName]. */
    private fun withNamesMoved(text: String, name: String, newName: String): String {
        val from = BackingNormalization.name(name)
        val to = BackingNormalization.name(newName)
        val edit = BackingEdit()
        blocksIn(text).filter { it.name == from }.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
        val without = edit.applyTo(text)
        if (from == to) return without
        val named = if (playedStyleName(without) == from) withStyleName(without, to) else without
        return GridSectionGrooves.withGroovesRenamed(named, from, to)
    }

    /** The name [text] plays, as [styleNameOf] reads it and [BackingStyle.normalized] writes it, or null for none. */
    private fun playedStyleName(text: String) = ChordProLineScanner.read(text).firstNotNullOfOrNull { line ->
        line.directive?.takeIf(::isStyleName)?.let(::styleNameOn)?.takeIf { it.isNotEmpty() }?.let(BackingNormalization::name)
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
        val edit = BackingEdit()
        edit.insert(newStyleIndex(text, blocks), linesOf(style))
        return edit.applyTo(text)
    }

    /**
     * The index of the line of [text] (split at its line breaks, `\n`, `\r\n`, or `\r`, a final one making no line) that
     * [withStyle] writes a new groove before: the end of the directives the song opens with, moved before the start line
     * of a block it stands inside. Where a reader that shows a text's grooves apart from the rest puts them back.
     */
    public fun newGrooveLineIndexIn(text: String): Int = newStyleIndex(text, blocksIn(text))

    /**
     * The index of every line of [text] (split as [newGrooveLineIndexIn] splits it) that writes a groove: each
     * start, end, track, and fill line, a track or fill line outside every block among them, every line of one written
     * over several.
     */
    public fun grooveLineIndicesIn(text: String): Set<Int> = ChordProLineScanner.read(text)
        .filter { it.directive?.name.let { name -> name == GROOVE_START || name == GROOVE_END || BackingTrackLines.isTrackLine(name) } }
        .flatMap { line -> line.index until line.index + line.writtenLines.size }
        .toSet()

    private fun newStyleIndex(text: String, blocks: List<Block>): Int {
        val top = ChordProHeaderLayout.headerEndIndex(ChordProLines.splitLines(text))
        return blocks.firstOrNull { top > it.styleLine.index && top <= it.lastIndex }?.styleLine?.index ?: top
    }

    /**
     * [text] with every groove written below the directives the song opens with moved up to their end, where a new one is
     * written ([withStyle]), in the order they stood, each as written and closed by an end line where it was left open, so
     * that it takes no line after it at its new place; the grooves at the top stay where they are. What the
     * editor's prettify does to a file's grooves, never an unrelated edit, which leaves a block where it stands.
     */
    public fun withGroovesAtTop(text: String): String {
        val top = ChordProHeaderLayout.headerEndIndex(ChordProLines.splitLines(text))
        val moved = blocksIn(text).filter { it.styleLine.index >= top && it.styleLine.environment == null }
        if (moved.isEmpty()) return text
        val edit = BackingEdit()
        moved.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
        edit.insert(top, moved.flatMap { block -> block.writtenLines })
        return edit.applyTo(text)
    }

    /**
     * The index in [tracks] each of [written] is matched to, null for one left unmatched: the first unused track with
     * the same name and instrument, a fill to a fill, else the first unused one in order.
     */
    private fun matchTracks(written: List<BackingTrack>, tracks: List<BackingTrack>): List<Int?> {
        val isUsed = BooleanArray(tracks.size)
        val matches = written.map { track ->
            tracks.indices.firstOrNull {
                !isUsed[it] && tracks[it].name == track.name && tracks[it].instrument == track.instrument && tracks[it].isFill == track.isFill
            }?.also { isUsed[it] = true }
        }
        return matches.map { match -> match ?: tracks.indices.firstOrNull { !isUsed[it] }?.also { isUsed[it] = true } }
    }

    /**
     * A style as written: its start line, what that says, the track and fill lines after it, and the end line closing it,
     * null where it was left open; [lastIndex] is the last written line it reaches, up to the next start line or past the
     * text's end for one left open.
     */
    private class Block(
        val styleLine: ChordProLineScanner.ScannedLine,
        val trackLines: List<ChordProLineScanner.ScannedLine>,
        val endLine: ChordProLineScanner.ScannedLine?,
        val lastIndex: Int,
    ) {

        val header = BackingStyleLines.read(styleLine.directive?.value)

        /** The name the style is found by: the written one as a writer would write it, whoever typed the line. */
        val name = BackingNormalization.name(header.name)

        /** Every line of the block: its start line, its track and fill lines, and its end line. */
        val lines = listOf(styleLine) + trackLines + listOfNotNull(endLine)

        /** The block as written, closed by an end line where it was left open. */
        val writtenLines = lines.flatMap { it.writtenLines } + listOfNotNull(BackingStyleLines.END_LINE.takeIf { endLine == null })

        val style = BackingStyle(
            name = header.name,
            tracks = trackLines.mapNotNull { BackingTrackLines.read(it.directive) },
            beats = header.beats,
            unit = header.unit,
            swing = header.swing,
            attributes = header.otherAttributes,
        ).let { style -> if (style.needsNewerVersion) style.copy(writtenLines = writtenLines) else style }
    }

    private fun blocksIn(text: String): List<Block> {
        val blocks = mutableListOf<Block>()
        var styleLine: ChordProLineScanner.ScannedLine? = null
        var trackLines = mutableListOf<ChordProLineScanner.ScannedLine>()
        ChordProLineScanner.read(text).forEach { line ->
            val name = line.directive?.name
            when {
                name == GROOVE_START -> {
                    styleLine?.let { blocks += Block(it, trackLines, endLine = null, lastIndex = line.index - 1) }
                    styleLine = line
                    trackLines = mutableListOf()
                }
                // One with no block open is kept and means nothing.
                name == GROOVE_END -> styleLine?.let {
                    blocks += Block(it, trackLines, endLine = line, lastIndex = line.index + line.writtenLines.size - 1)
                    styleLine = null
                }
                // One outside every block belongs to none.
                BackingTrackLines.isTrackLine(name) -> if (styleLine != null) trackLines += line
            }
        }
        styleLine?.let { blocks += Block(it, trackLines, endLine = null, lastIndex = Int.MAX_VALUE) }
        return blocks
    }
}
