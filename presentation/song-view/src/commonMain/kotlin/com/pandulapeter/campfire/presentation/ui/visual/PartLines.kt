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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.ui.chart.followedWhileHeard
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.songView.LyricLinePlacement
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordsInline
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalSectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.chordOverhang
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
    editing: PartLineEditing,
    actions: VisualSongActions,
    metadata: ChordProMetadata,
) {
    val lines = songBlock.lines
    // The rows read the part's lines only as they act, so that a letter typed into one line recomposes that row alone,
    // never the hundreds of others a long part holds.
    val currentLines by rememberUpdatedState(lines)
    val readLines = remember { { currentLines } }
    val pending = rememberShownPending(block, editing)
    val picked = LocalPickedChordPlace.current
    val endTyping = rememberTypingEnd()
    val contents = remember(songBlock, pending) { partContentsOf(songBlock, pending) }
    // A part is cut only where the pane draws the cut: never above a grid, whose bars it draws above every line.
    val gridsEnd = remember(songBlock) { songBlock.contents.lastOrNull { it.isGrid() }?.lastLine ?: -1 }
    val drawnRows: @Composable (List<IndexedValue<PartRow>>) -> Unit = { run ->
        run.forEach { (index, row) ->
            // The line typed into keeps one place in the composition, pending or written, so that its field and the text
            // input session go on as its first character writes it or its last takes it out of the text: a new session
            // would make a touch keyboard drop the word or syllable it is composing.
            key(if (row is PartRow.Line && row.isTyped) TypedRow(editing.session) else index) {
                when (row) {
                    is PartRow.Line -> if (row.isPending && editing.pending == null) {
                        if (picked?.place?.pending != null) {
                            PickedPendingLine(line = picked.line, styles = styles)
                        } else {
                            // Left by a press still going on, which its room is kept for.
                            Spacer(modifier = Modifier.heldWhilePressed(pending, isTyped = false))
                        }
                    } else {
                        PartLine(
                            place = LinePlace(block, row.at),
                            pending = pending?.takeIf { row.isPending },
                            line = WrittenLine(lines.takeUnless { row.isPending }?.getOrNull(row.at)),
                            readLines = readLines,
                            sung = sungOrdinal?.takeUnless { row.isPending }?.let { sung -> sungLines.getOrNull(row.at)?.let { SungLine(sung, it) } },
                            notation = notation,
                            styles = styles,
                            editing = editing,
                            actions = actions,
                            endTyping = endTyping,
                            environment = songBlock.environment,
                            isSplitOffered = lines.getOrNull(row.at)?.let { it.line > gridsEnd } == true,
                            metadata = metadata,
                        )
                    }
                    is PartRow.Content -> VisualPartContent(block = songBlock, content = row.content, notation = notation, editing = editing, actions = actions)
                }
            }
        }
    }
    val backing = LocalGridBacking.current
    val runs = rowRunsOf(partRowsOf(contents, lines, pending, editing.line).withIndex().toList())
    runs.forEachIndexed { index, run ->
        if (runs.size == 1) {
            drawnRows(run)
        } else {
            val runLines = run.mapNotNull { (_, row) -> row as? PartRow.Line }
            WindowedRows(
                index = index,
                rows = run.size,
                isTyped = runLines.any { it.isTyped },
                isHeard = {
                    val heard = if (sungOrdinal == null) null else backing?.heardSung()?.takeIf { it.sung == sungOrdinal }
                    heard != null && runLines.any { !it.isPending && sungLines.getOrNull(it.at) == heard.line }
                },
                content = { drawnRows(run) },
            )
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
 * The [line] at [place] among its part's lines ([readLines], read only as it acts), or, where given, the line [pending]
 * there, not yet written: a lyric line drawn
 * and edited in place ([VisualLyricLine], the pending one with no words), its typing ([CurrentLineTyping]) and
 * its actions wired to [actions]; a blank line between stanzas as the room of a line. Both kinds of lyric line are the
 * one call, so that the pending line and the line it is written as are one field.
 */
@Composable
private fun PartLine(
    place: LinePlace,
    pending: PendingLine?,
    line: WrittenLine,
    readLines: () -> List<SongBlockLine>,
    sung: SungLine?,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: PartLineEditing,
    actions: VisualSongActions,
    endTyping: () -> Unit,
    environment: String?,
    isSplitOffered: Boolean,
    metadata: ChordProMetadata,
) {
    val lineActions = actions.lines
    val line = line.line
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
            sung != null && backing?.heardSung()?.let { it.sung == sung.ordinal && it.line == sung.line } == true
        }
        Box(modifier = if (dimming == null) followed else followed.dimmedBy(dimming, overhang = chordOverhang(styles.lyrics))) {
            VisualLyricLine(
                line = line,
                lyrics = lyrics,
                sung = sung,
                notation = notation,
                styles = styles,
                editing = editing,
                typing = { typed -> CurrentLineTyping(editing, lineActions, endTyping, place, line, readLines, typed) },
                onPendingChord = pending?.let {
                    {
                        // No keyboard on the screen goes away and ends the typing where there is a real one.
                        endTyping()
                        lineActions.typed.onChordOpened(LyricChordPlace.onPending(it))
                    }
                },
                edits = line?.let { typedLineEditsOf(editing, actions, endTyping, it, readLines, place, environment, isSplitOffered, metadata) },
                onChordClicked = lineActions.onChordClicked,
                onChordMoved = { bracket, position -> line?.let { lineActions.onChordMoved(it.line, bracket, position) } },
                onMarkMoved = { mark, position -> line?.let { lineActions.onMarkMoved(it.line, mark, position) } },
                onChordRemoved = { bracket -> line?.let { lineActions.onChordRemoved(it.line, bracket) } },
            )
        }
    }
}

/**
 * The line not yet written that a chord is being picked for ([line], as its sheet names it): drawn empty, held as any line
 * whose chord sheet is open, with the mark of where the pick lands ([pickedChordPlace]).
 */
@Composable
private fun PickedPendingLine(line: Int, styles: VisualLineStyles) {
    val placement = remember { LyricLinePlacement() }
    Box(modifier = Modifier.fillMaxWidth().pickedChordPlace(line, EMPTY_LINE, styles.lyrics, placement).typedLineBackdrop(isEdited = true)) {
        DrawnLyricLine(line = EMPTY_LINE, styles = styles, sung = null, isInline = LocalChordsInline.current, placement = placement, liftedChord = null, field = null)
    }
}

/**
 * A row's written [line] (null for one not yet written), told equal to another holding an equal line: a new reading of
 * the text makes every line a new instance, which the Compose compiler compares by instance, as `:libs:chordpro` is not
 * compiled with it, and the stability configuration names the model's classes alone.
 */
@Immutable
private data class WrittenLine(val line: SongBlockLine?)

/** The key of the row of the line typed into ([PartRow.Line.isTyped]) in its [session]. */
private data class TypedRow(val session: Int)

/** The words of a line not yet written. */
private val EMPTY_LINE = ChordProLine.Lyrics(text = "", chords = emptyList())

/**
 * What the actions under the [line] at [place] among the part's lines ([readLines], read as they act) do: a chord at the caret, the one standing there or a new one,
 * its sheet opened ([VisualTypedLineActions.onChordOpened]); Add: a note or a change after it, typing ending as its sheet opens, a tab or
 * sheet music after its part ([VisualAddActions.onAdded]), typing going on in it; its part cut before it, but for its first line and
 * where it stands above a grid of the part ([isSplitOffered] false), typing going on in it at the same caret; the line moved up or down where a line typed into stands that way, typing going on in it at the same caret; a copy
 * of the line after it, typing going on in the copy; and the line deleted, typing going on at the end of the line above, else at the start of the one below
 * ([typedAfterDeletionOf]), else ending.
 */
private fun typedLineEditsOf(
    editing: PartLineEditing,
    songActions: VisualSongActions,
    endTyping: () -> Unit,
    line: SongBlockLine,
    readLines: () -> List<SongBlockLine>,
    place: LinePlace,
    environment: String?,
    isSplitOffered: Boolean,
    metadata: ChordProMetadata,
): TypedLineEdits {
    val actions = songActions.lines
    return TypedLineEdits(
        metadata = metadata,
        onChord = { caret -> actions.typed.onChordOpened(caretChordPlaceOf(line.line, line.lyrics, caret)) },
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
            if (addition is PartAddition.Written && !editing.isAnyItemTyped) endTyping()
        },
        onSectionSplit = if (place.at == 0 || !isSplitOffered) {
            null
        } else {
            { caret, environment, label -> actions.typed.onSectionSplit(place, environment, label)?.let { editing.start(it, caret) } }
        },
        // A paragraph has no kind to keep, so its keys cut it into a verse, as a name typed with no kind picked is.
        ownEnvironment = environment ?: SectionKind.VERSE.environment,
        line = WholeLineEdits(
            onDeleted = {
                val next = typedAfterDeletionOf(readLines(), place.at)
                if (next == null) endTyping()
                actions.typed.onLineDeleted(place)
                next?.let { (written, caret) -> editing.start(written, caret) }
            },
            onDuplicated = { caret -> actions.typed.onLineDuplicated(place)?.let { editing.start(it, caret) } },
            canMove = { isUp -> actions.typed.lineAcross(line.line, isUp) != null },
            onMoved = { isUp, caret -> actions.typed.onLineMoved(place, isUp)?.let { editing.start(it, caret) } },
        ),
        // A colour written around the line moves it a line down, where typing goes on; a style moves no line, so it goes on.
        onFormatted = { format, selection ->
            actions.typed.onLineFormatted(line.line, format, selection.min, selection.max)?.takeIf { it != line.line }?.let { editing.start(it, selection.start) }
        },
        onArrow = { isUp, caret -> actions.typed.lineAcross(line.line, isUp)?.let { editing.start(it, caret) } != null },
        pictureAfter = { editing.textLineOf(line.lastLine) },
        pictures = editing.pictures,
    )
}
