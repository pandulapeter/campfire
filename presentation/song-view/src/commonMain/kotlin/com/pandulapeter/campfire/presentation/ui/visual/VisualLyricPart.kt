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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_redo
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.ui.chart.followedWhileHeard
import com.pandulapeter.campfire.presentation.ui.chart.BackingOffer
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.headNoteOf
import com.pandulapeter.campfire.presentation.ui.chart.SectionHead
import com.pandulapeter.campfire.presentation.ui.chart.jumpTarget
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.SungBacking
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalSectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import com.pandulapeter.campfire.presentation.ui.songView.dimmedBy
import com.pandulapeter.campfire.presentation.ui.songView.rememberSectionFill
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import org.jetbrains.compose.resources.painterResource

/**
 * A part of a song that is no grid on the Visual pane: its head, as a grid section's (its title, and for a lyric section
 * on a song with grids what plays under it, in a note as a grid names the parts heard under it: "Played over Intro", the
 * grid's name a link to it, its times and style on the head's line; else Add backing in the note's place where it can
 * be given backing, else "No backing"; lit while heard,
 * its pencil opening its sheet), then its lines drawn and edited in place ([VisualLyricLine]), a line not yet written
 * where [editing] has one pending in it ([PartRow.Line.isPending]), then Add line, which starts one at its end, where it is a
 * lyric section of its own (never a recall or another program's block, `SongBlock.isLyricSection`). A part with no line
 * yet shows where its first will stand instead ([EmptyPartLine]), and Paste lyrics where the song has none at all
 * ([isPasteOffered], [PasteLyricsButton]).
 *
 * @param backing What plays under it, with the name of the grid it is sung over ([gridTitle]); null where the song has
 *   no grid to sing over, which leaves it no note.
 * @param backingOffer Add backing on its head, where it holds chords and plays nothing; null for none.
 * @param sungLines Each of its lines' index among its section's as the backing names them (`sungLineIndicesOf`).
 * @param playOrder The order the pane dims what the backing has played by (`visualPlayOrderOf`), null while it plays nothing.
 */
@Composable
internal fun VisualLyricPart(
    part: SongPart.Lyrics,
    title: String,
    backing: SungBacking?,
    gridTitle: String?,
    sungLines: List<Int?>,
    litPass: Int?,
    isLit: Boolean,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    isPasteOffered: Boolean,
    typedLines: List<Int>,
    playOrder: SongPlayOrder?,
    backingOffer: BackingOffer?,
) {
    // What the backing has played of the part is dimmed as song details dims a section: the whole part once it is played,
    // else each line sung.
    val follower = LocalBackingFollower.current
    val plays = remember(playOrder, follower, part.block) {
        if (playOrder == null || follower == null) null else SectionPlays(follower, playOrder, part.block)
    }
    val dimming = remember(plays) { plays?.sectionDimming() }
    CompositionLocalProvider(LocalSectionPlays provides plays) {
        Column(modifier = Modifier.fillMaxWidth().jumpTarget(PartJump.Lyrics(part.block)).then(if (dimming == null) Modifier else Modifier.dimmedBy(dimming))) {
            VisualLyricPartContent(
                part = part,
                title = title,
                backing = backing,
                gridTitle = gridTitle,
                sungLines = sungLines,
                litPass = litPass,
                isLit = isLit,
                head = head,
                handle = handle,
                isReorderable = isReorderable,
                notation = notation,
                styles = styles,
                editing = editing,
                actions = actions,
                isPasteOffered = isPasteOffered,
                typedLines = typedLines,
                backingOffer = backingOffer,
            )
        }
    }
}

/** What [VisualLyricPart] draws: its head, its lines, and what it offers. */
@Composable
private fun VisualLyricPartContent(
    part: SongPart.Lyrics,
    title: String,
    backing: SungBacking?,
    gridTitle: String?,
    sungLines: List<Int?>,
    litPass: Int?,
    isLit: Boolean,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    isPasteOffered: Boolean,
    typedLines: List<Int>,
    backingOffer: BackingOffer?,
) {
    val isSungOver = backing != null && gridTitle != null
    val place = backing?.ordinal?.takeIf { isSungOver }?.let(BackingPlace::Sung)
    SectionHead(
        modifier = head,
        handleModifier = handle,
        title = title,
        passes = backing?.times?.takeIf { isSungOver },
        // Its style chip names its style.
        styleName = null,
        timing = null,
        litPass = litPass,
        isLit = isLit,
        isReorderable = isReorderable,
        isHidden = false,
        notes = when {
            backing == null || part.lyric == null || backingOffer != null -> emptyList()
            gridTitle == null -> listOf(HeadNote(stringResource(Res.string.backing_no_backing)))
            else -> listOf(headNoteOf(textResource(Res.string.backing_sung_over, gridTitle), listOfNotNull(backing.grid?.let { gridTitle to PartJump.Grid(it) })))
        },
        progress = rememberSectionFill(place),
        place = place,
        backingOffer = backingOffer,
        onEdit = { actions.onPartClicked(part.block) },
    )
    val ordinal = backing?.ordinal
    val lines = part.songBlock.lines
    val pending = editing.pending?.takeIf { it.block == part.block }
    val endTyping = rememberTypingEnd()
    partRowsOf(partContentsOf(part.songBlock), lines, pending?.at, editing.line).forEachIndexed { index, row ->
        // The line typed into keeps one place in the composition, pending or written, so that its field and the text
        // input session go on as its first character writes it or its last takes it out of the text: a new session
        // would make a touch keyboard drop the word or syllable it is composing.
        key(if (row is PartRow.Line && row.isTyped) TypedRow(editing.session) else index) {
            when (row) {
                is PartRow.Line -> PartLine(
                    place = PendingLine(part.block, row.at),
                    isPending = row.isPending,
                    lines = lines,
                    sung = ordinal?.takeUnless { row.isPending }?.let { sung -> sungLines.getOrNull(row.at)?.let { SungLine(sung, it) } },
                    notation = notation,
                    styles = styles,
                    editing = editing,
                    actions = actions.lines,
                    endTyping = endTyping,
                    typedLines = typedLines,
                    environment = part.songBlock.environment,
                )
                is PartRow.Content -> PartContent(content = row.content, notation = notation, actions = actions)
            }
        }
    }
    val block = part.songBlock
    if (block.recall != null) {
        VisualOtherContent(
            icon = painterResource(Res.drawable.ic_redo),
            name = block.label ?: sectionKindNames().getValue(SectionKind.CHORUS),
            line = block.firstLine,
            breadcrumb = "repeat",
        )
    }
    val isTypedInto = block.isLyricSection && block.recall == null
    if (pending == null && isTypedInto && block.contents.isEmpty()) {
        EmptyPartLine(styles = styles, onStart = { editing.startPending(PendingLine(part.block, 0)) })
    }
    if (isPasteOffered) PasteLyricsButton(onPasted = { text -> actions.lines.onLyricsPasted(PendingLine(part.block, 0), text) })
    if (isTypedInto && lines.isNotEmpty()) {
        TextButton(modifier = Modifier.padding(top = 4.dp), onClick = { editing.startPending(PendingLine(part.block, lines.size)) }) {
            Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.visual_add_line))
        }
    }
}

/**
 * What a part holds but its lines: a comment ([VisualComment]), or a quiet row for anything else ([VisualOtherContent]), a
 * tab, a tune, or a picture drawn under it ([LocalVisualDrawnContents]).
 */
@Composable
private fun PartContent(content: SongBlockContent, notation: ChordNotation, actions: VisualSongActions) {
    when (content) {
        is SongBlockContent.Line -> Unit
        is SongBlockContent.Comment -> VisualComment(comment = content, notation = notation, onClick = { actions.onNoteClicked(content) })
        is SongBlockContent.Other -> {
            val drawnContents = LocalVisualDrawnContents.current
            val tune = drawnContents?.tuneOf(content)
            VisualOtherContent(
                icon = otherContentIconOf(content.kind),
                name = tune?.name?.let { textResource(Res.string.visual_content_tune_for, it) } ?: otherContentNameOf(content),
                line = content.line,
                breadcrumb = content.kind.name.lowercase(),
                drawn = drawnContents?.textOf(content),
                backingPlace = drawnContents?.tabEnvironmentOf(content)?.let(BackingPlace::Tab) ?: tune?.text?.let(BackingPlace::Tune),
            )
        }
    }
}

/**
 * The line at [place] among its part's [lines], or, where [isPending], a line not yet written there: a lyric line drawn
 * and edited in place ([VisualLyricLine], the pending one with no words, its typing [PendingLineTyping]), its typing and
 * its actions wired to [actions]; a blank line between stanzas as the room of a line. Both kinds of lyric line are the
 * one call, so that the pending line and the line it is written as are one field.
 */
@Composable
private fun PartLine(
    place: PendingLine,
    isPending: Boolean,
    lines: List<SongBlockLine>,
    sung: SungLine?,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualLineActions,
    endTyping: () -> Unit,
    typedLines: List<Int>,
    environment: String?,
) {
    val line = if (isPending) null else lines[place.at]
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
                    if (line == null) {
                        PendingLineTyping(editing, actions, endTyping, place, lineAboveOf(lines, place.at), words)
                    } else {
                        WrittenLineTyping(editing, actions, endTyping, place, line, joinedLineOf(lines, place.at), words)
                    }
                },
                edits = line?.let { typedLineEditsOf(editing, actions, endTyping, lines, place, typedLines, environment) },
                onChordClicked = actions.onChordClicked,
                onChordMoved = { bracket, position -> line?.let { actions.onChordMoved(it.line, bracket, position) } },
                onChordRemoved = { bracket -> line?.let { actions.onChordRemoved(it.line, bracket) } },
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
 * ([VisualTypedLineActions.onChordAdded]); a note after it, typing ending as its sheet opens; its part cut before it, but for its first line, typing going on in it at the same
 * caret; the line moved up or down where a line typed into stands that way, typing going on in it at the same caret; and
 * the line deleted, typing going on at the end of the line above, else at the start of the one below
 * ([typedAfterDeletionOf]), else ending.
 */
private fun typedLineEditsOf(
    editing: VisualLineEditing,
    actions: VisualLineActions,
    endTyping: () -> Unit,
    lines: List<SongBlockLine>,
    place: PendingLine,
    typedLines: List<Int>,
    environment: String?,
): TypedLineEdits {
    val line = lines[place.at]
    return TypedLineEdits(
        onChord = { caret -> actions.typed.onChordAdded(LyricChordPlace(line.line, null, caret, null)) },
        onNote = {
            // The note's sheet takes the focus, and the comment it writes moves every written line after it.
            endTyping()
            actions.typed.onNoteAdded(place)
        },
        onSectionSplit = if (place.at == 0) {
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
        canMoveUp = lineAcrossOf(typedLines, line.line, isUp = true) != null,
        canMoveDown = lineAcrossOf(typedLines, line.line, isUp = false) != null,
        onMoved = { isUp, caret -> actions.typed.onLineMoved(place, isUp)?.let { editing.start(it, caret) } },
        onArrow = { isUp, caret -> lineAcrossOf(typedLines, line.line, isUp)?.let { editing.start(it, caret) } != null },
    )
}

/**
 * What [block] holds in order ([SongBlock.contents]): its lines, comments, and runs of what the pane does not edit; its
 * lines alone where it names no contents.
 */
private fun partContentsOf(block: SongBlock): List<SongBlockContent> = block.contents.ifEmpty {
    block.lines.mapIndexed { index, line -> SongBlockContent.Line(index, line.line, line.lastLine) }
}
