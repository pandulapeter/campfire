/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import androidx.compose.foundation.layout.size
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.notation.groupStartOffsetsOf
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.pictures.sizeAmong
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.UNNAMED_SECTION_HEADER
import com.pandulapeter.campfire.presentation.ui.songLayout.areAll
import com.pandulapeter.campfire.presentation.ui.songLayout.firstSection
import com.pandulapeter.campfire.presentation.ui.songLayout.header
import com.pandulapeter.campfire.presentation.ui.songLayout.isHiddenGrid
import com.pandulapeter.campfire.presentation.ui.songLayout.isOnlyHiddenGrids
import com.pandulapeter.campfire.presentation.ui.songLayout.joinCutSections
import com.pandulapeter.campfire.presentation.ui.songLayout.withNumberedSections

/**
 * Flattens the parsed song into the sections the layout places.
 *
 * A section a comment cut in two (see `ChordProBlock.Section.isContinuation`) is put back together here, with the
 * comment between its halves, since the layout would otherwise place the comment and each half as units of their own,
 * free to land in different columns or rows. The comments a section opens or ends with are put inside it too
 * (`ChordProBlock.Comment.placement`), so that every comment written in a section folds away with it, while one written
 * between two sections stays a unit of its own that nothing folds. Breaks and `{transpose}` directives cut a section
 * the same way, so they are joined over as well, a `{transpose}` leaving a line that names the new key where it stood,
 * for a song that declares one ([RenderSection.KeyChange]); a `{chorus}` recall is a section of its own and is not.
 *
 * A change of tempo or time signature ([ChordProBlock.Timing]) is joined over the same way where [showsTiming] is
 * false, leaving nothing behind. Otherwise it is the one cut besides a recall that is not: the section ends before it,
 * the change is a line of its own ([RenderSection.Timing]), and the rest of the section after it is headed by its fold
 * toggle alone, so that a fold below it keeps its key whether the Metronome feature shows the change or not.
 *
 * A `{chorus}` recall repeats the chorus the parser found for it (`ChordProBlock.ChorusRecall.blocks`), every piece of
 * it and the comments inside it, headed once. In lyrics-only mode the chords go away with the lines that consist of
 * nothing else (tabs and grids say nothing without them, and a line that was only chords would leave a blank behind),
 * a section left with no line keeping its heading as the cue for the instrumental part it is. A comment written inside a tab or a grid goes with it, since it is a note about what is no longer there, and so does
 * the line of a key change, the key being the chords' own.
 *
 * A hidden grid is never drawn, and a section of nothing else goes whole, heading and all ([isOnlyHiddenGrids]): the
 * backing still reads it from the song, never from these.
 *
 * A picture ([ChordProBlock.Image]) is a unit of its own where it stands, cutting the section it is written in (the
 * rest of it is headed by its fold toggle alone, as a recall's cut is), and is drawn at the size [imageSizes] read it as.
 *
 * The diagrams `{chord}` asks for ([ChordProBlock.ChordDiagram]) cut their section the same way. [placedChords] is the
 * chord of the model each of them is ([placedChordsOf]). A diagram that draws nothing is joined over like a comment; the
 * rest of a section one that draws cut is folded under the section's key plus `~n`, as after a timing change.
 *
 * [sectionBlocks], where given, is handed one range per section returned: the indices of the song's blocks the section
 * was made from (with whatever was joined to them), which is how a section is told which group of scales it is in, and
 * each section of lines the first of them ([RenderSection.Lines.block]).
 */
internal fun ChordProSong.toRenderSections(
    shouldShowChords: Boolean,
    defaultLabels: DefaultSectionLabels,
    showsTiming: Boolean,
    imageSizes: Map<String, SongImageSize> = emptyMap(),
    placedChords: List<Int> = emptyList(),
    sectionBlocks: MutableList<IntRange>? = null,
): List<RenderSection> {
    val sections = mutableListOf<RenderSection>()
    var diagramCount = 0
    val foldKeys = SectionFoldKeys(countsJoinedParts = blocks.any { it is ChordProBlock.ChordDiagram })

    /**
     * Adds a section and what [joinCutSections] joined to it, or only the comments where lyrics-only mode leaves it
     * with nothing else to show; true when a section was added.
     */
    fun addSection(pieces: List<ChordProBlock>, header: String?, foldKey: String, startOffset: Int, sungLineCounts: MutableMap<Int, Int>): Boolean {
        val comments = pieces.filterIsInstance<ChordProBlock.Comment>().mapNotNull { it.toRenderSection(shouldShowChords) }
        val sectionPieces = pieces.filterIsInstance<ChordProBlock.Section>()
        // A section of nothing but hidden grids goes whole, heading and the notes about the grid with it.
        if (pieces.isOnlyHiddenGrids()) {
            sections += pieces.filterIsInstance<ChordProBlock.Comment>().filterNot { it.isInTabOrGrid }.mapNotNull { it.toRenderSection(shouldShowChords) }
            return false
        }
        // A section that is nothing but notation (ABC, LilyPond, SVG) goes away entirely in lyrics-only mode, its
        // heading with it: it writes down a melody sung somewhere else, not a part of its own. A section of chords,
        // tablature, or a grid keeps its heading over nothing below, since a singer has to know where the instrumental
        // parts are. The comments in it that are not about the tablature or the grid still say something, so they stay.
        if (!shouldShowChords && sectionPieces.all { piece -> piece.lines.all { it is ChordProLine.Verbatim || it.isBlank() } }) {
            sections += comments
            return false
        }
        val parts = sectionPartsOf(pieces, shouldShowChords, startOffset, sungLineCounts)
        // A section that ended up with no line to show is dropped, unless its header still says something.
        if (parts.none { it is SectionPart.Lines } && header.isNullOrEmpty()) {
            sections += comments
            return false
        }
        sections += RenderSection.Lines(
            header = header,
            foldKey = foldKey,
            parts = parts,
            isOnCard = sectionPieces.first().type == SectionType.Chorus,
            sung = sectionPieces.first().takeUnless { it.isContinuation }?.sungOver?.ordinal,
        )
        return true
    }

    val groups = blocks.withNumberedSections(defaultLabels).joinCutSections(
        joinsTimings = !showsTiming,
        joinsDiagram = { (placedChords.getOrNull(it) ?: -1) < 0 },
    )
    // The key change each group starts under, which moves the ABC tunes in it as it moves the chords.
    val startOffsets = groupStartOffsetsOf(groups)
    // How many lines of each lyric section sung over a grid came before, by its directive's ordinal: a section cut into
    // several pieces counts on through them, and a recalled chorus counts its copies afresh.
    val sungLineCounts = mutableMapOf<Int, Int>()
    var groupStart = 0
    groups.forEachIndexed { groupIndex, pieces ->
        val sectionCount = sections.size
        val block = pieces.firstSection()
        val sectionFoldKey = foldKeys.keyOf(pieces)
        when (block) {
            is ChordProBlock.Break -> Unit // The column layout makes its own breaks.

            // Kept in lyrics-only mode too: a picture may be all the song holds.
            is ChordProBlock.Image -> sections += RenderSection.Image(block, block.sizeAmong(imageSizes))

            is ChordProBlock.ChordDiagram -> placedChords.drop(diagramCount).take(pieces.size).filter { it >= 0 }.let { places ->
                if (places.isNotEmpty()) sections += RenderSection.Chords(cells = emptyList(), places = places)
            }

            is ChordProBlock.Timing -> if (showsTiming) sections += block.toRenderSection()

            is ChordProBlock.Transpose -> block.toRenderSection(shouldShowChords)?.let { sections += it }

            is ChordProBlock.Comment -> block.toRenderSection(shouldShowChords)?.let { sections += it }

            is ChordProBlock.ChorusRecall -> {
                // The heading goes on the first piece of the chorus that is shown, and stays behind on its own when
                // none is: a recall has always said where the chorus is sung, even with nothing under it.
                val recalled = block.blocks.firstOrNull { it is ChordProBlock.Section } as? ChordProBlock.Section
                val label = block.label ?: recalled?.label
                var header: String? = block.header(defaultLabels)
                // A recall is folded apart from the chorus it repeats, as the chorus it is, and whatever of it is
                // shown after its first piece is named after that piece.
                val recallFoldKey = foldKeys.next(label ?: SectionType.Chorus.foldName)
                val recalledLineCounts = mutableMapOf<Int, Int>()
                // It never repeats the diagrams of the chorus, so it is whole over every one of them.
                block.blocks.joinCutSections(joinsDiagram = { true }).forEachIndexed { index, recalled ->
                    when (val first = recalled.firstSection()) {
                        is ChordProBlock.Section -> {
                            val foldKey = if (index == 0) recallFoldKey else "$recallFoldKey/$index"
                            if (addSection(recalled, header, foldKey, startOffsets[groupIndex], recalledLineCounts)) header = null
                        }

                        is ChordProBlock.Comment -> first.toRenderSection(shouldShowChords)?.let { sections += it }
                        else -> Unit
                    }
                }
                header?.let { sections += RenderSection.Lines(header = it, foldKey = recallFoldKey, parts = emptyList(), isOnCard = true) }
            }

            // The rest of a section a chorus recall cut in two was named where it started, so it is not named again,
            // but it still folds on its own: every part of a song can be folded away, and its chevron is all it needs.
            // Whatever else cuts a section was joined over by joinCutSections, and arrives here with its start.
            is ChordProBlock.Section -> addSection(
                pieces = pieces,
                header = if (block.isContinuation) UNNAMED_SECTION_HEADER else block.header(defaultLabels),
                foldKey = checkNotNull(sectionFoldKey),
                startOffset = startOffsets[groupIndex],
                sungLineCounts = sungLineCounts,
            )
        }
        sectionBlocks?.let { ranges -> repeat(sections.size - sectionCount) { ranges += groupStart until groupStart + pieces.size } }
        groupStart += pieces.size
        diagramCount += pieces.count { it is ChordProBlock.ChordDiagram }
    }
    return sections.withBlocks(sectionBlocks).withSungOccurrences()
}

/**
 * Each section sung over a grid told which play of it it is drawn for ([RenderSection.Lines.sungOccurrence]): the backing
 * plays it once where written and once more for each recall, in the song's order, as the page draws them.
 */
private fun List<RenderSection>.withSungOccurrences(): List<RenderSection> {
    val counts = mutableMapOf<Int, Int>()
    return map { section ->
        val sung = (section as? RenderSection.Lines)?.sung ?: return@map section
        val occurrence = counts.getOrElse(sung) { 0 }.also { counts[sung] = it + 1 }
        if (occurrence == 0) section else section.copy(sungOccurrence = occurrence)
    }
}

/** Each section of lines told the first of the blocks it was made from ([sectionBlocks], one range per section), where given. */
private fun List<RenderSection>.withBlocks(sectionBlocks: List<IntRange>?) = if (sectionBlocks == null) this else mapIndexed { index, section ->
    (section as? RenderSection.Lines)?.copy(block = sectionBlocks.getOrNull(index)?.first) ?: section
}

/**
 * The keys the sections of a song are folded under, counted for every section the file has, whether or not this mode
 * shows it, so that lyrics-only mode dropping a tab does not rename the sections after it.
 *
 * The rest of a section a change of tempo or time or a diagram cut is keyed by the section it continues, numbered among
 * the parts after either, so that switching the metronome or the diagrams on or off, which decides what cuts the section,
 * neither renumbers the folds after it nor moves a fold to another part of it. For that the parts joined inside a group
 * are counted too where [countsJoinedParts], which a song without diagrams does not need: only one kind of cut is ever
 * switched in it, and its saved folds are keyed without them.
 */
private class SectionFoldKeys(private val countsJoinedParts: Boolean) {
    private val nameCounts = mutableMapOf<String, Int>()
    private var lastKey: String? = null
    private var continuations = 0
    private var isAfterCut = false

    fun next(name: String) = nameCounts.nextFoldKey(name)

    /** The key of the section the group [pieces] of [joinCutSections] is of, or null for any other; asked for each in order. */
    fun keyOf(pieces: List<ChordProBlock>): String? {
        var key: String? = null
        (if (countsJoinedParts) pieces else listOf(pieces.firstSection())).forEach { piece ->
            when (piece) {
                is ChordProBlock.Section -> {
                    val continuedKey = lastKey?.takeIf { isAfterCut && piece.isContinuation }
                    if (continuedKey != null) continuations++
                    if (key == null) {
                        key = continuedKey?.let { "$it$CUT_CONTINUATION_SEPARATOR$continuations" } ?: next(piece.foldName()).also {
                            lastKey = it
                            continuations = 0
                        }
                    }
                    isAfterCut = false
                }

                is ChordProBlock.Timing, is ChordProBlock.ChordDiagram -> isAfterCut = true

                else -> Unit
            }
        }
        return key
    }
}

/**
 * The lines, comments, and key changes of a section's [pieces] (see [joinCutSections]), its lines standing after the
 * key change [startOffset] its group starts under until a `{transpose}` among the pieces moves it. The lines of a section
 * sung over a grid are named as its backing names them ([SungLine]), counted on from [sungLineCounts].
 */
private fun sectionPartsOf(pieces: List<ChordProBlock>, shouldShowChords: Boolean, startOffset: Int, sungLineCounts: MutableMap<Int, Int>): List<SectionPart> {
    val parts = mutableListOf<SectionPart>()
    var tuneOffset = startOffset
    pieces.forEachIndexed { index, piece ->
        when (piece) {
            is ChordProBlock.Section -> {
                val shown = piece.lines.prepareForDisplay(shouldShowChords, after = pieces.asSequence().drop(index + 1).filterIsInstance<ChordProBlock.Section>().flatMap { it.lines })
                val ordinal = piece.sungOver?.ordinal
                val firstLine = ordinal?.let { sungLineCounts[it] ?: 0 } ?: 0
                ordinal?.let { sungLineCounts[it] = firstLine + piece.lines.size }
                val lines = shown.map { it.value }
                val sung = if (ordinal == null) emptyList() else shown.map { SungLine(ordinal, firstLine + it.index) }
                if (lines.isEmpty()) return@forEachIndexed
                // What cut the section there drew nothing (a break, a transposition of a song with no key to
                // name), so the halves are one run of lines again, and a tab on either side of the cut is folded and
                // wrapped as the one run it is. The halves keep the first one's key change: an ABC run never straddles
                // the cut, since its environment is a section of its own, and a {transpose} inside it is its text.
                val previous = parts.lastOrNull()
                if (previous is SectionPart.Lines) {
                    parts[parts.lastIndex] = SectionPart.Lines(previous.lines + lines, previous.tuneOffset, previous.sung + sung)
                } else {
                    parts += SectionPart.Lines(lines, tuneOffset, sung)
                }
            }

            is ChordProBlock.Comment -> piece.toRenderSection(shouldShowChords)?.let { parts += it }

            is ChordProBlock.Transpose -> {
                tuneOffset = piece.semitones
                piece.toRenderSection(shouldShowChords)?.let { parts += it }
            }

            else -> Unit
        }
    }
    return parts
}

/** What a comment is drawn as, or null where lyrics-only mode leaves out the tab or grid it is a note about. */
private fun ChordProBlock.Comment.toRenderSection(shouldShowChords: Boolean) =
    if (isInTabOrGrid && !shouldShowChords) {
        null
    } else {
        val stripped = ChordProMarkup.strip(text)
        RenderSection.Comment(text = stripped.text, style = style, formatting = stripped.formatting)
    }

/** The line naming the key a modulation takes the song to, or null where the song declares none or the chords are not shown. */
private fun ChordProBlock.Transpose.toRenderSection(shouldShowChords: Boolean) =
    key?.takeIf { shouldShowChords && it.isNotBlank() }?.let(RenderSection::KeyChange)

/** The line naming how the song is played from a change on, read the way the click reads it. */
internal fun ChordProBlock.Timing.toRenderSection() = RenderSection.Timing(
    tempo = ChordProTempo.parse(tempo)?.let(MetronomePattern::coerceBpm)?.toString(),
    time = (timeSignatureOf(time) ?: TimeSignature.COMMON_TIME).toString(),
)

/**
 * What a section's fold is keyed by: its label as the file writes it, or what kind of section it is where it has
 * none. Never the heading it is shown under, which is translated for the sections the file leaves unnamed, and a
 * folded chorus would unfold with the app's language otherwise.
 */
private fun ChordProBlock.Section.foldName() = label ?: when (val sectionType = type) {
    is SectionType.Custom -> sectionType.name
    SectionType.Paragraph -> when {
        lines.areAll<ChordProLine.Tab>() -> FoldableKind.TAB.name.lowercase()
        lines.areAll<ChordProLine.Grid>() -> FoldableKind.GRID.name.lowercase()
        else -> sectionType.foldName
    }

    else -> sectionType.foldName
}

private val SectionType.foldName
    get() = when (this) {
        SectionType.Verse -> "verse"
        SectionType.Chorus -> "chorus"
        SectionType.Bridge -> "bridge"
        SectionType.Paragraph -> "paragraph"
        is SectionType.Custom -> name
    }

/** What joins the fold key of a section to the number of the stretch a change of tempo or time or a diagram cut it into. */
private const val CUT_CONTINUATION_SEPARATOR = "~"

/**
 * Drops the chords when they are not wanted, along with the lines that were nothing but chords, and the lines of a
 * hidden grid always, and trims the blank lines off the end so that a section does not carry empty space into the column
 * layout. Each line kept is handed with its index among these, which names it to a backing sung over a grid. [after] are
 * the lines of the same section past what cuts it there, which a stroke may go down over too.
 *
 * Tablature and grids go with the chords: both say nothing at all without them, and now that they are runs inside a
 * section rather than sections of their own, the lines are what has to be dropped.
 */
private fun List<ChordProLine>.prepareForDisplay(shouldShowChords: Boolean, after: Sequence<ChordProLine>): List<IndexedValue<ChordProLine>> = withIndex().mapNotNull { (index, line) ->
    when {
        line.isHiddenGrid -> null
        shouldShowChords -> IndexedValue(index, line)
        line is ChordProLine.Lyrics -> if (!line.showsWithoutChords()) null else {
            IndexedValue(index, line.copy(chords = emptyList(), marks = line.marks.withoutChordLines(below = subList(index + 1, size).asSequence() + after)))
        }
        line.needsChords() -> null
        else -> IndexedValue(index, line)
    }
}.dropLastWhile { it.value.isBlank() }

/** The strokes of a line, going down over none but the lines of [below] that are shown without the chords. */
private fun List<LyricMark>.withoutChordLines(below: Sequence<ChordProLine>): List<LyricMark> = map { mark ->
    val fall = mark.fall ?: return@map mark
    val lines = below.filterIsInstance<ChordProLine.Lyrics>().take(fall.lines).count { !it.showsWithoutChords() }.let(fall.lines::minus)
    if (lines == fall.lines) mark else mark.copy(fall = fall.copy(lines = lines).takeIf { lines > 0 })
}

/**
 * Whether a line says nothing at all once the chords are hidden: tablature and a grid are chords and little else, and
 * the notation of an ABC, LilyPond, or SVG block is music for somebody who plays.
 */
private fun ChordProLine.needsChords() = this is ChordProLine.Tab || this is ChordProLine.Grid || this is ChordProLine.Verbatim

/** Whether a line of lyrics leaves anything to see once its chords are hidden: words, or a picture that can be drawn. */
fun ChordProLine.Lyrics.showsWithoutChords() = text.isNotBlank() || pictures.any { it.src != null || it.svg?.picture != null }

internal fun ChordProLine.isBlank() = when (this) {
    ChordProLine.Blank -> true
    is ChordProLine.Lyrics -> text.isBlank() && chords.isEmpty() && pictures.isEmpty()
    is ChordProLine.Tab -> text.isBlank()
    is ChordProLine.Verbatim -> text.isBlank()
    is ChordProLine.Grid -> tokens.isEmpty()
}
