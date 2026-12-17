/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.ui.chart.followedWhileHeard
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalSectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.dimmedBy
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import org.jetbrains.compose.resources.painterResource

/**
 * What the part at [block] holds but its head, as written ([SongBlock.contents]), the bars of a grid it holds left to the
 * grid's own drawing: its lines drawn and edited in place ([VisualLyricLine]), a line not yet written where [editing] has
 * one pending in it ([PartRow.Line.isPending]), its notes, tabs, tunes, pictures, and lines shown as written, then Add
 * line, which starts one at its end, where it holds a line of its own (never a recall or another program's block,
 * `SongBlock.isLyricSection`). The same for a lyric part and a part holding a grid, under its bars.
 *
 * @param sungOrdinal The ordinal of the part's play over a grid, its lines followed and dimmed as the backing sings them;
 *   null where it is sung over nothing.
 * @param sungLines Each of its lines' index among its section's as the backing names them (`sungLineIndicesOf`).
 */
@Composable
internal fun PartLines(
    block: Int,
    songBlock: SongBlock,
    sungOrdinal: Int?,
    sungLines: List<Int?>,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    typedLines: List<Int>,
    metadata: ChordProMetadata,
) {
    val lines = songBlock.lines
    val pending = editing.pending?.takeIf { it.block == block }
    val endTyping = rememberTypingEnd()
    val contents = remember(songBlock) { partContentsOf(songBlock) }
    // A part is cut only where the pane draws the cut: never above a grid, whose bars it draws above every line.
    val gridsEnd = remember(songBlock) { songBlock.contents.lastOrNull { it.isGrid() }?.lastLine ?: -1 }
    partRowsOf(contents, lines, pending, editing.line).forEachIndexed { index, row ->
        // The line typed into keeps one place in the composition, pending or written, so that its field and the text
        // input session go on as its first character writes it or its last takes it out of the text: a new session
        // would make a touch keyboard drop the word or syllable it is composing.
        key(if (row is PartRow.Line && row.isTyped) TypedRow(editing.session) else index) {
            when (row) {
                is PartRow.Line -> PartLine(
                    place = LinePlace(block, row.at),
                    pending = pending?.takeIf { row.isPending },
                    lines = lines,
                    sung = sungOrdinal?.takeUnless { row.isPending }?.let { sung -> sungLines.getOrNull(row.at)?.let { SungLine(sung, it) } },
                    notation = notation,
                    styles = styles,
                    editing = editing,
                    actions = actions,
                    endTyping = endTyping,
                    typedLines = typedLines,
                    environment = songBlock.environment,
                    isSplitOffered = lines.getOrNull(row.at)?.let { it.line > gridsEnd } == true,
                    metadata = metadata,
                )
                is PartRow.Content -> VisualPartContent(block = songBlock, content = row.content, notation = notation, editing = editing, actions = actions)
            }
        }
    }
    if (songBlock.isLyricSection && songBlock.recall == null && lines.isNotEmpty()) {
        TextButton(modifier = Modifier.padding(top = 4.dp), onClick = { editing.startPending(PendingLine(block, before = contents.last().lastLine + 1)) }) {
            Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.visual_add_line))
        }
    }
}

/**
 * The line at [place] among its part's [lines], or, where given, the line [pending] there, not yet written: a lyric line drawn
 * and edited in place ([VisualLyricLine], the pending one with no words, its typing [PendingLineTyping]), its typing and
 * its actions wired to [actions]; a blank line between stanzas as the room of a line. Both kinds of lyric line are the
 * one call, so that the pending line and the line it is written as are one field.
 */
@Composable
private fun PartLine(
    place: LinePlace,
    pending: PendingLine?,
    lines: List<SongBlockLine>,
    sung: SungLine?,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    endTyping: () -> Unit,
    typedLines: List<Int>,
    environment: String?,
    isSplitOffered: Boolean,
    metadata: ChordProMetadata,
) {
    val lineActions = actions.lines
    val line = if (pending != null) null else lines[place.at]
    val lyrics = if (line == null) EMPTY_LINE else line.lyrics
    if (lyrics == null) {
        Spacer(modifier = Modifier.height(with(LocalDensity.current) { styles.measurements.lyricsLineHeight.toDp() }))
    } else {
        // Always in this box, dimmed or not, so that a pending line written (and sung from then on) keeps its place in the
        // composition, and its field the text input session.
        val plays = LocalSectionPlays.current
        val dimming = remember(plays, sung) { sung?.let { plays?.sungLineDimming(it) } }
        val backing = LocalGridBacking.current
        val followed = Modifier.followedWhileHeard(part = place.block) {
            sung != null && backing?.heardSung?.invoke()?.let { it.sung == sung.ordinal && it.line == sung.line } == true
        }
        Box(modifier = if (dimming == null) followed else followed.dimmedBy(dimming)) {
            VisualLyricLine(
                line = line,
                lyrics = lyrics,
                sung = sung,
                notation = notation,
                styles = styles,
                editing = editing,
                typing = { words ->
                    if (pending != null) {
                        PendingLineTyping(editing, lineActions, endTyping, pending, lineAboveOf(lines, place.at), words)
                    } else {
                        WrittenLineTyping(editing, lineActions, endTyping, place, lines[place.at], joinedLineOf(lines, place.at), words)
                    }
                },
                edits = line?.let { typedLineEditsOf(editing, actions, endTyping, lines, place, typedLines, environment, isSplitOffered, metadata) },
                onChordClicked = lineActions.onChordClicked,
                onChordMoved = { bracket, position -> line?.let { lineActions.onChordMoved(it.line, bracket, position) } },
                onMarkMoved = { mark, position -> line?.let { lineActions.onMarkMoved(it.line, mark, position) } },
                onChordRemoved = { bracket -> line?.let { lineActions.onChordRemoved(it.line, bracket) } },
            )
        }
    }
}

/** The key of the row of the line typed into ([PartRow.Line.isTyped]) in its [session]. */
private data class TypedRow(val session: Int)

/** The words of a line not yet written. */
private val EMPTY_LINE = ChordProLine.Lyrics(text = "", chords = emptyList())

/**
 * What the actions under the line at [place] among [lines] do: a chord at the caret, its sheet opened
 * ([VisualTypedLineActions.onChordAdded]); Add: a note or a change after it, typing ending as its sheet opens, a tab or
 * sheet music after its part ([VisualAddActions.onAdded]), typing going on in it; its part cut before it, but for its first line and
 * where it stands above a grid of the part ([isSplitOffered] false), typing going on in it at the same caret; the line moved up or down where a line typed into stands that way, typing going on in it at the same caret; and
 * the line deleted, typing going on at the end of the line above, else at the start of the one below
 * ([typedAfterDeletionOf]), else ending.
 */
private fun typedLineEditsOf(
    editing: VisualLineEditing,
    songActions: VisualSongActions,
    endTyping: () -> Unit,
    lines: List<SongBlockLine>,
    place: LinePlace,
    typedLines: List<Int>,
    environment: String?,
    isSplitOffered: Boolean,
    metadata: ChordProMetadata,
): TypedLineEdits {
    val actions = songActions.lines
    val line = lines[place.at]
    return TypedLineEdits(
        metadata = metadata,
        onChord = { caret -> actions.typed.onChordAdded(LyricChordPlace(line.line, null, caret, null)) },
        onAdded = { addition ->
            // A tab or tune is typed as written at once, the focus handed straight to its field: passing through the
            // editor's own target it would drop a touch keyboard, which the new field would take for one put away.
            // Anything else ends the typing first, since a note's sheet takes the focus and what is written moves the
            // written lines after it.
            if (addition !is PartAddition.Written) endTyping()
            when (addition) {
                PartAddition.Note -> actions.typed.onNoteAdded(place)
                is PartAddition.Change -> actions.typed.onChangeAdded(place, addition.setting)
                else -> songActions.adding.onAdded(place.block, addition)
            }
            if (addition is PartAddition.Written && editing.source == null) endTyping()
        },
        onSectionSplit = if (place.at == 0 || !isSplitOffered) {
            null
        } else {
            { caret, environment, label -> actions.typed.onSectionSplit(place, environment, label)?.let { editing.start(it, caret) } }
        },
        // A paragraph has no kind to keep, so its keys cut it into a verse, as a name typed with no kind picked is.
        ownEnvironment = environment ?: SectionKind.VERSE.environment,
        onDeleted = {
            val next = typedAfterDeletionOf(lines, place.at)
            if (next == null) endTyping()
            actions.typed.onLineDeleted(place)
            next?.let { (written, caret) -> editing.start(written, caret) }
        },
        canMove = { isUp -> lineAcrossOf(typedLines, line.line, isUp) != null },
        onMoved = { isUp, caret -> actions.typed.onLineMoved(place, isUp)?.let { editing.start(it, caret) } },
        // A colour written around the line moves it a line down, where typing goes on; a style moves no line, so it goes on.
        onFormatted = { format, selection ->
            actions.typed.onLineFormatted(line.line, format, selection.min, selection.max)?.takeIf { it != line.line }?.let { editing.start(it, selection.start) }
        },
        onArrow = { isUp, caret -> lineAcrossOf(typedLines, line.line, isUp)?.let { editing.start(it, caret) } != null },
        pictureAfter = line.lastLine,
        pictures = editing.pictures,
    )
}

/**
 * What [block] holds in order ([SongBlock.contents], its lead drawn above its head by [PartLead] and the song's tail under
 * its Add line by [PartTail]): its lines, comments, and runs of what the pane does not edit, but its grids, drawn as the
 * chord lane's sections; its lines alone where it names no contents.
 */
private fun partContentsOf(block: SongBlock): List<SongBlockContent> = block.contents.ifEmpty {
    block.lines.mapIndexed { index, line -> SongBlockContent.Line(index, line.line, line.lastLine) }
}.filter { it.line in block.firstLine..block.lastLine && !it.isGrid() }

private fun SongBlockContent.isGrid() = this is SongBlockContent.Other && kind == SongBlockContent.Kind.GRID
