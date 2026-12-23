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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.CAMPFIRE_PREFIX
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE_END
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE_START
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.HIDDEN
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.OVER

/**
 * A song's backing style, read and written: the `{x_campfire_style: <id or name>}` lines naming the one it plays (the
 * song's, among the directives it opens with) and the ones its sections play (inside a section's block), and the styles
 * of its own, each a block wherever it stands: an `{x_campfire_start_of_style: label="…"}` line, the
 * `{x_campfire_track: …}` and `{x_campfire_fill: …}` lines after it, and an `{x_campfire_end_of_style}` line (a block
 * left open ends at the next start line or the text's end). They are `x_` directives, which every other ChordPro program ignores
 * and the parser keeps out of the song, so nothing of them is drawn. Reading is total; writing edits the text, keeping
 * every byte of a style that did not change, and normalizes the style first ([BackingStyle.normalized]).
 */
public object ChordProBacking {

    /**
     * The style [song] names as the song's own, or null for none: the name of a style of the song's own, which wins where a
     * built-in has the same id, else a built-in's id, which whoever plays it resolves. A line naming nothing is passed
     * over for the next that does, and a section's style line is never the song's, so only a song the parser read whole
     * ([ChordProParser.parse]) says it: [ChordProParser.parseMetadata] does not tell the two apart.
     */
    public fun styleNameOf(song: ChordProSong): String? = song.metadata.custom[STYLE]?.firstNotNullOfOrNull { name -> name.trim().takeIf { it.isNotEmpty() } }

    /**
     * Whether [text] may define a style of its own, found by a case-blind search for the directive opening one, so that a
     * caller walking many files walks [stylesIn] only for those that may.
     */
    public fun mayDefineStyles(text: String): Boolean = ChordProVocabulary.mayHold(text, STYLE_START)

    /**
     * Every style [text] references, each once, as [BackingStyle.normalized] writes a name: every one a
     * `{x_campfire_style}` line names, the song's, a section's, or a later version's inside its own block
     * (`documentation/BACKING_FORMAT.md`). A style none of them names is one nothing plays.
     */
    public fun styleReferencesIn(text: String): Set<String> = StyleLines.referencesIn(text)

    /**
     * Whether [name] is `none` (any case, trimmed, spaces, hyphens, and underscores ignored, as a grid's name is reserved),
     * which names no style: a part naming it plays none, and no style is ever named so.
     */
    public fun isReservedName(name: String?): Boolean = SungOverDirectives.isReserved(name)

    /** Every style of [text], in the order written, a style with no track or no name among them. */
    public fun stylesIn(text: String): List<BackingStyle> = blocksIn(text).map { it.style }

    /**
     * The first style of [text] named [name], or null where none is. Both names are compared as [BackingStyle.normalized]
     * writes one, so a style line typed by hand (`label="Rock [live]"`) is found by the name it is read back with.
     */
    public fun styleIn(text: String, name: String): BackingStyle? = styleNamed(stylesByNameIn(text), name)

    /**
     * Every style of [text] by its name as [styleNamed] looks it up, the first of each name, so that a song whose styles
     * are looked up many times is read once.
     */
    public fun stylesByNameIn(text: String): Map<String, BackingStyle> =
        buildMap { blocksIn(text).forEach { block -> if (block.name !in this) put(block.name, block.style) } }

    /** The style of [styles] ([stylesByNameIn]) named [name], compared as [styleIn] compares them, or null where none is. */
    public fun styleNamed(styles: Map<String, BackingStyle>, name: String): BackingStyle? = styles[BackingNormalization.name(name)]

    /**
     * Every line of [text] outside its styles (every line of each block: its start, track, fill, other, and end lines), trimmed, blank ones left out: what tells
     * apart two files of equal styles, a line a later version wrote among them included.
     */
    public fun linesBesideStyles(text: String): List<String> {
        val inStyles = blocksIn(text).flatMap { block -> block.lines.map { it.index } }.toSet()
        return ChordProLineScanner.read(text).filter { it.index !in inStyles }.flatMap { it.writtenLines }.map { it.trim() }.filter { it.isNotEmpty() }.toList()
    }

    /**
     * [style] as the lines of a new style, normalized: its start line, its tracks with their steps aligned in one column,
     * its other lines ([BackingStyle.otherLines]), and its end line; a style read only ([BackingStyle.needsNewerVersion]) as the lines it was read from, its start line
     * renamed where its name changed.
     */
    public fun linesOf(style: BackingStyle): List<String> {
        val normalized = style.normalized()
        normalized.writtenLines?.takeIf { it.isNotEmpty() }?.let { written -> return writtenLinesOf(written, normalized.name) }
        val column = (normalized.tracks.maxOfOrNull(BackingTrackLines::headerEnd) ?: 0) + 1
        return listOf(BackingStyleLines.write(normalized)) + normalized.tracks.map { BackingTrackLines.write(it, column) } +
            normalized.otherLines + BackingStyleLines.END_LINE
    }

    /**
     * [text] with [style], normalized, written over the first style of its name where it stands, or as a new one where it
     * has none: at the top, after the directives the song opens with (its metadata, and the styles written there), before
     * its first section, a comment or a hidden grid among them ([ChordProHeaderLayout.headerEndIndex]), or before the
     * block that place stands inside, so that a new block never takes another's lines.
     *
     * Each track line of the style is matched to the first unused track with the same name and instrument, the rest in
     * order to the tracks left; a line still reading as its track is kept as written, one that does not is rewritten in
     * its own column, and one left unmatched is dropped. The track lines kept are then put in the style's order among
     * the places they stand in, and a track left over goes in its column right after the line of the track before it
     * in the style (before the first track line, or after the start line, where none is before it). Every other line is
     * kept, the end line and its absence and the block's other lines ([BackingStyle.otherLines]) included, so a style that
     * did not change leaves the text as it was, byte for byte. Where the style carries other lines than the block holds (a
     * style read from another text: a library style picked into a song, a song's style saved over a library file), or
     * is read only, the block is rewritten whole instead, as [linesOf] writes it, so that it holds the style's own lines
     * and none of the old block's.
     */
    public fun withStyle(text: String, style: BackingStyle): String {
        val normalized = style.normalized()
        val blocks = blocksIn(text)
        val block = blocks.firstOrNull { it.name == normalized.name } ?: return withNewStyle(text, normalized, blocks)
        if (block.style == normalized) return text
        // A style this version cannot read is never rewritten by it; one written in its place goes in whole, as written.
        if (block.style.needsNewerVersion) return text
        val edit = BackingEdit()
        if (normalized.writtenLines != null || normalized.otherLines != block.style.otherLines) {
            edit.replace(block.styleLine, linesOf(normalized))
            block.lines.filter { it !== block.styleLine }.forEach { edit.replace(it, newLine = null) }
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
     * [text] naming [name] as the style the song plays, in its first style line of the song's own (one written over several
     * lines included), the others taken out, else in one added at the end of the directives the song opens with, before an
     * `{x_campfire_over}` ending them (whose own it would be after it); null takes every such line out. A section's style
     * line is never touched. The name is written as [BackingStyle.normalized] writes a style's.
     */
    public fun withStyleName(text: String, name: String?): String {
        val typed = name?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val songLines = ChordProParser.readAsWritten(text, recordsGroups = false).songStyleLines.toSet()
        val edit = BackingEdit()
        var hasWritten = false
        ChordProLineScanner.read(text).filter { it.index in songLines }.forEach { line ->
            if (typed != null && !hasWritten) {
                if (line.directive?.value?.trim() != typed) edit.replace(line, StyleLines.lineOf(typed))
                hasWritten = true
            } else {
                edit.replace(line, newLine = null)
            }
        }
        if (typed != null && !hasWritten) edit.insert(songStyleIndexIn(ChordProLines.splitLines(text)), listOf(StyleLines.lineOf(typed)))
        return edit.applyTo(text)
    }

    /**
     * The index of the line a new style line of the song's goes before: the end of the directives the song opens with,
     * moved before the first `{x_campfire_over}` among them, since a style line after one heading the next section is
     * that section's.
     */
    internal fun songStyleIndexIn(lines: List<String>): Int {
        val end = ChordProHeaderLayout.headerEndIndex(lines)
        return (0 until end).firstOrNull { ChordProDirectives.matchDirective(lines[it].trim())?.name == OVER } ?: end
    }

    /**
     * [text] with the styles named [name] named [newName] instead, both as [BackingStyle.normalized] writes a name:
     * the `label` of every style line of that name rewritten where it stands, every other attribute and every other line
     * kept as written, and every style line naming that style, the song's and the sections', renamed with them. Every line of
     * the name is renamed, not the first alone, since a later one would otherwise take the old name's place. [text]
     * itself where no style has that name, or the new one is empty, reserved ([isReservedName]), or already a style's (its
     * own included), so that a rename never hides one style behind another.
     */
    public fun withStyleRenamed(text: String, name: String, newName: String): String {
        val typed = BackingNormalization.name(newName)
        val normalized = BackingNormalization.name(name)
        val blocks = blocksIn(text)
        val renamedBlocks = blocks.filter { it.name == normalized }
        if (renamedBlocks.isEmpty() || typed.isEmpty() || isReservedName(typed) || blocks.any { it.name == typed }) return text
        val edit = BackingEdit()
        renamedBlocks.forEach { block -> edit.replace(block.styleLine, BackingStyleLines.renamed(block.styleLine.directive?.value, typed)) }
        return StyleLines.withRenamed(edit.applyTo(text), normalized, typed)
    }

    /**
     * [text] without the styles named [name] (as [BackingStyle.normalized] writes it): every line of each block (its
     * start, track, fill, other, and end lines) taken out, every other line kept as written. Every style of the name goes, not the first alone, since a
     * later one would otherwise take its place, and a second call remove that too. Every style line naming it goes as
     * well, the song's and the sections', so that neither the song nor a section ever plays a built-in of that id instead
     * by surprise; the caller names the next style.
     */
    public fun withoutStyle(text: String, name: String): String {
        val normalized = BackingNormalization.name(name)
        val removed = blocksIn(text).filter { it.name == normalized }
        if (removed.isEmpty()) return text
        val edit = BackingEdit()
        removed.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
        return StyleLines.withRenamed(edit.applyTo(text), normalized, to = null)
    }

    /**
     * [text] playing [style], normalized, wherever it played the styles named [name]: those taken out, every style line
     * naming [name] naming [style] instead, and [style] written as
     * [withStyle] writes it, over a style of its name where there is one. So a style replaced is replaced for every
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
        val styleLine = ChordProLineScanner.read(written.joinToString("\n")).firstOrNull { it.directive?.name == STYLE_START } ?: return written
        val value = styleLine.directive?.value
        if (BackingNormalization.name(BackingStyleLines.read(value).name) == name) return written
        val edit = BackingEdit()
        edit.replace(styleLine, BackingStyleLines.renamed(value, name))
        return ChordProLines.splitLines(edit.applyTo(written.joinToString("\n")))
    }

    /**
     * [text] without the styles named [name] (every line of each block: its start, track, fill, other, and end lines), every
     * style line naming one (the song's and the sections') naming [newName].
     */
    private fun withNamesMoved(text: String, name: String, newName: String): String {
        val from = BackingNormalization.name(name)
        val to = BackingNormalization.name(newName)
        val edit = BackingEdit()
        blocksIn(text).filter { it.name == from }.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
        val without = edit.applyTo(text)
        return if (from == to) without else StyleLines.withRenamed(without, from, to)
    }

    private fun withNewStyle(text: String, style: BackingStyle, blocks: List<Block>): String {
        if (text.isEmpty()) return linesOf(style).joinToString("\n")
        val edit = BackingEdit()
        edit.insert(newStyleIndex(text, blocks), linesOf(style))
        return edit.applyTo(text)
    }

    /**
     * The index of the line of [text] (split at its line breaks, `\n`, `\r\n`, or `\r`, a final one making no line) that
     * [withStyle] writes a new style before: the end of the directives the song opens with, moved before the start line
     * of a block it stands inside. Where a reader that shows a text's styles apart from the rest puts them back.
     */
    public fun newStyleLineIndexIn(text: String): Int = newStyleIndex(text, blocksIn(text))

    /**
     * The index of every line of [text] (split as [newStyleLineIndexIn] splits it) that writes a style: each
     * start, end, track, and fill line, a track or fill line outside every block among them, and the other lines a closed
     * block holds, every line of one written over several.
     */
    public fun styleLineIndicesIn(text: String): Set<Int> = (
        ChordProLineScanner.read(text)
            .filter { it.directive?.name.let { name -> name == STYLE_START || name == STYLE_END || BackingTrackLines.isTrackLine(name) } } +
            blocksIn(text).asSequence().flatMap { it.otherLines }
        )
        .flatMap { line -> line.index until line.index + line.writtenLines.size }
        .toSet()

    private fun newStyleIndex(text: String, blocks: List<Block>): Int = insertionIndex(ChordProHeaderLayout.headerEndIndex(ChordProLines.splitLines(text)), blocks)

    /** [top], the end of a song's opening directives, moved before the start line of a block of [blocks] it stands inside. */
    private fun insertionIndex(top: Int, blocks: List<Block>): Int = blocks.firstOrNull { top > it.styleLine.index && top <= it.lastIndex }?.styleLine?.index ?: top

    /**
     * [text] with every style written below the directives the song opens with (every line of its block: its start,
     * track, fill, other, and end lines) moved up to the top of the song it stands in (a `{new_song}` begins another),
     * where [withStyle] writes a new one in the first (never inside a block left open at their end), in the order they stood, each as written and closed by an
     * end line where it was left open, so that it takes no line after it at its new place; the styles at the top stay
     * where they are. What the editor's prettify does to a file's styles, never an unrelated edit, which leaves a block
     * where it stands.
     */
    public fun withStylesAtTop(text: String): String {
        val lines = ChordProLines.splitLines(text)
        val blocks = blocksIn(text)
        val starts = listOf(0) + ChordProLineScanner.read(text).filter(::isNewSong).map { it.index + 1 }
        val edit = BackingEdit()
        var hasMoved = false
        starts.forEachIndexed { song, from ->
            val to = starts.getOrNull(song + 1)?.minus(1) ?: lines.size
            val top = from + ChordProHeaderLayout.headerEndIndex(lines.subList(from, to))
            val songBlocks = blocks.filter { it.styleLine.index in from until to }
            val moved = songBlocks.filter { it.styleLine.index >= top && it.styleLine.environment == null }
            if (moved.isEmpty()) return@forEachIndexed
            hasMoved = true
            moved.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
            edit.insert(insertionIndex(top, songBlocks), moved.flatMap { block -> block.writtenLines })
        }
        return if (hasMoved) edit.applyTo(text) else text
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
     * A style as written: its start line, what that says, the track and fill lines after it, its [otherLines] (a later
     * version's lines inside a closed block, [isOtherLine]), and the end line closing it, null where it was left open; [lastIndex] is the last written line it reaches, up to the next start line or past the
     * text's end for one left open.
     */
    private class Block(
        val styleLine: ChordProLineScanner.ScannedLine,
        val trackLines: List<ChordProLineScanner.ScannedLine>,
        val otherLines: List<ChordProLineScanner.ScannedLine>,
        val endLine: ChordProLineScanner.ScannedLine?,
        val lastIndex: Int,
    ) {

        val header = BackingStyleLines.read(styleLine.directive?.value)

        /** The name the style is found by: the written one as a writer would write it, whoever typed the line. */
        val name = BackingNormalization.name(header.name)

        /** Every line of the block, in the order written: its start line, its track, fill, and other lines, and its end line. */
        val lines = (listOf(styleLine) + trackLines + otherLines + listOfNotNull(endLine)).sortedBy { it.index }

        /** The block as written, closed by an end line where it was left open. */
        val writtenLines = lines.flatMap { it.writtenLines } + listOfNotNull(BackingStyleLines.END_LINE.takeIf { endLine == null })

        val style = BackingStyle(
            name = header.name,
            tracks = trackLines.mapNotNull { BackingTrackLines.read(it.directive) },
            beats = header.beats,
            unit = header.unit,
            swing = header.swing,
            attributes = header.otherAttributes,
            // A track or fill line that reads as none (put aside with `#`, or with no header) is the style's too, kept by
            // every copy and telling it apart from the same style without it.
            otherLines = (otherLines + trackLines.filter { BackingTrackLines.read(it.directive) == null }).sortedBy { it.index }.flatMap { it.writtenLines },
        ).let { style -> if (style.needsNewerVersion) style.copy(writtenLines = writtenLines) else style }
    }

    /** Every line of the style blocks of [text], the `#` lines among them included. */
    internal fun blockLinesIn(text: String): List<ChordProLineScanner.ScannedLine> = blocksIn(text).flatMap { it.lines }

    private fun blocksIn(text: String): List<Block> {
        val blocks = mutableListOf<Block>()
        var styleLine: ChordProLineScanner.ScannedLine? = null
        var trackLines = mutableListOf<ChordProLineScanner.ScannedLine>()
        var otherLines = mutableListOf<ChordProLineScanner.ScannedLine>()
        ChordProLineScanner.read(text).forEach { line ->
            val name = line.directive?.name
            when {
                // A block left open owns no other line, since it may reach across the song's lyrics to the text's end.
                name == STYLE_START -> {
                    styleLine?.let { blocks += Block(it, trackLines, otherLines = emptyList(), endLine = null, lastIndex = line.index - 1) }
                    styleLine = line
                    trackLines = mutableListOf()
                    otherLines = mutableListOf()
                }
                // One with no block open is kept and means nothing.
                name == STYLE_END -> styleLine?.let {
                    blocks += Block(it, trackLines, otherLines, endLine = line, lastIndex = line.index + line.writtenLines.size - 1)
                    styleLine = null
                }
                // One outside every block belongs to none.
                BackingTrackLines.isTrackLine(name) -> if (styleLine != null) trackLines += line
                // A file of several songs ends a block left open where the next song begins, as splitting it would.
                isNewSong(line) -> styleLine?.let {
                    blocks += Block(it, trackLines, otherLines = emptyList(), endLine = null, lastIndex = line.index - 1)
                    styleLine = null
                }
                isOtherLine(line) -> if (styleLine != null) otherLines += line
            }
        }
        styleLine?.let { blocks += Block(it, trackLines, otherLines = emptyList(), endLine = null, lastIndex = Int.MAX_VALUE) }
        return blocks
    }

    /**
     * Whether [line], standing inside a block, is the block's beyond its tracks: a `#` line, or a directive of a later
     * version's (its name, a selector suffix kept, starting with `x_campfire_`), but a style, over, hidden, or mark line, which
     * is the song's or a section's by where it stands, and never a line of an environment handed to another program, whose
     * text it is. Lyrics and standard directives are the song's wherever a hand edit puts them.
     */
    private fun isOtherLine(line: ChordProLineScanner.ScannedLine): Boolean {
        if (line.isDelegated) return false
        if (line.isSourceComment) return true
        val name = line.directive?.name ?: return false
        return name.startsWith(CAMPFIRE_PREFIX) && name != STYLE && name != OVER && name != HIDDEN && name != MARK
    }

    /** Whether [line] begins another song of the file, as `ChordProSplitter` splits it. */
    private fun isNewSong(line: ChordProLineScanner.ScannedLine) = !line.isDelegated && line.directive?.name.let { it == "new_song" || it == "ns" }
}
