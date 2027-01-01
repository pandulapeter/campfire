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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberCoveredTextToolbar
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.pictures.withPictureSizes
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordsInline
import com.pandulapeter.campfire.presentation.ui.songView.LocalLinePictureWidth
import com.pandulapeter.campfire.presentation.ui.songView.LyricLineField
import com.pandulapeter.campfire.presentation.ui.songView.LyricLinePlacement
import com.pandulapeter.campfire.presentation.ui.songView.SongLineWithChords
import com.pandulapeter.campfire.presentation.ui.songView.SongLineWithInlineChords
import com.pandulapeter.campfire.presentation.ui.songView.linePictureWidthOf
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import kotlin.math.roundToInt

/**
 * A lyric line of the Visual pane, drawn as the song view draws it (`SongLineWithChords`, the chord heard lit where it is
 * sung over a grid), its chords in the reader's notation, and edited in place: selecting its words types into them
 * ([editing], the caret at the character selected, what is typed handed to [typing], [WrittenLineTyping]), selecting a
 * chord, an annotation, or a chord row's mark opens it ([onChordClicked], [lyricChordPlaceOf]), selecting the chord row
 * anywhere else a place to add one there (its bracket null), at a word's start where the press is a letter off it, and a chord or mark dragged sideways ([lyricLineGestures])
 * leaves its place, following the finger, and is dropped where its first character then stands ([onChordMoved],
 * [onMarkMoved]), so it keeps its column over the syllable it lands on (between two tokens, on a chord row holding
 * marks); a screen reader is offered the same ([lyricLineSemantics], [onChordRemoved]). A chord row holding marks,
 * whose words are never typed into (but for a line that became one as it was typed, until its typing ends), is selected
 * with no caret by a press anywhere but on a chord or mark
 * ([rememberLineSelection]), the place pressed being where its Chord adds one. While typed into or selected, its
 * actions stand under it ([TypedLineActions], [edits]). A line the text continues over several
 * ([SongBlockLine.isContinued]) is drawn and typed into as it reads, and written on one line by its first edit.
 *
 * With the reader's chords inline ([LocalChordsInline]) they stand among the words, dragged and selected there; there being no
 * chord row, a chord is added at the caret, by the line's Chord or its name typed in brackets.
 *
 * With no [line] it is a line not yet written ([VisualLineEditing.pending]): drawn with no words and no chord, its field
 * focused, no gesture, and Chord alone under it ([onPendingChord], [PendingLineActions]), until its first character or the
 * chord picked writes it. Its field stays the line's as long as
 * [editing]'s session goes on, so the pending line and the line it is written as (or a line emptied and the pending
 * line it leaves) are one field to the keyboard.
 */
@Composable
internal fun VisualLyricLine(
    line: SongBlockLine?,
    lyrics: ChordProLine.Lyrics,
    sung: SungLine?,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: PartLineEditing,
    typing: (typed: () -> ChordProLine.Lyrics) -> LineTyping,
    edits: TypedLineEdits?,
    onPendingChord: (() -> Unit)?,
    onChordClicked: (LyricChordPlace) -> Unit,
    onChordMoved: (bracket: Int, position: Int) -> Unit,
    onMarkMoved: (mark: Int, position: Int) -> Unit,
    onChordRemoved: (bracket: Int) -> Unit,
) {
    val isMarkedRow = line != null && lyrics.chords.any { it.isMark }
    val imageLoader = LocalSongImageLoader.current
    val imageSizes by imageLoader.sizes.collectAsStateWithLifecycle()
    val isInline = LocalChordsInline.current
    val fieldState = rememberFieldState(isTypedInto = line == null || editing.line == line.line, isMarkedRow, lyrics, editing, isInline)
    val areWordsEditable = fieldState != null || !isMarkedRow
    val isSelected = line != null && !areWordsEditable && editing.line == line.line
    val isPicked = line != null && LocalPickedChordPlace.current?.line == line.line
    val placement = remember { LyricLinePlacement() }
    val row = remember(fieldState, isSelected) { if (fieldState != null || isSelected) TypedLineRow() else null }
    val selection = if (isSelected && row != null && edits != null) rememberLineSelection(editing = editing, row = row, edits = edits) else Modifier
    val field = fieldState?.let { state ->
        rememberLyricLineField(
            state = state,
            written = lyrics,
            notation = notation,
            imageSizes = imageSizes,
            editing = editing,
            typing = typing { state.lyrics },
            row = row,
            shortcuts = if (edits == null) PENDING_LINE_SHORTCUTS else LINE_SHORTCUTS,
            onShortcut = edits?.onShortcutIn(state) ?: onPendingChord?.let { { _ -> it() } },
            onArrow = edits?.let { { isUp -> placement.isOnEdgeRow(state.caret, isLast = !isUp) == true && editing.leaving().let { _ -> it.onArrow(isUp, state.caret) } } },
            onTab = edits?.let { { isUp -> editing.leaving().let { _ -> it.onArrow(isUp, 0) } } },
        )
    }
    val drawn = fieldState?.lyrics ?: lyrics
    val shown = remember(drawn, notation, imageSizes) { shownIn(drawn, notation, imageSizes) }
    // Learned as the line is laid out, its text being made for its pictures before that; it changes only where they fill it.
    var pictureWidth by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val overlayState = LocalOverlayState.current
    val page = LocalVisualPage.current
    val slop = with(density) { (if (isInline) INLINE_CHORD_SLOP else CHORD_SLOP).toPx() }
    var dragged by remember { mutableStateOf<DraggedChord?>(null) }
    // A drag is of the line it started on: one the line changed under (an undo) is let go, its chord's index now naming
    // another chord or none.
    val lifted = dragged?.takeIf { it.lyrics == drawn }
    val currentLyrics by rememberUpdatedState(drawn)
    val currentLine by rememberUpdatedState(line?.line)
    val currentAreWordsEditable by rememberUpdatedState(areWordsEditable)
    val currentFieldState by rememberUpdatedState(fieldState)
    val currentOnChordClicked by rememberUpdatedState(onChordClicked)
    val currentOnChordMoved by rememberUpdatedState(onChordMoved)
    val currentOnMarkMoved by rememberUpdatedState(onMarkMoved)
    val chordAt = { point: Offset -> placement.chordAt(point, slop)?.takeIf { isMovable(currentLyrics, it) } }
    val isOverWords = { point: Offset -> placement.isOverWords(point, slop) == true }
    val held = Modifier.heldWhilePressed(place = line?.let { editing.textLineOf(it.line) } ?: editing.pending, isTyped = row != null)
    Column(modifier = held.fillMaxWidth().onSizeChanged { pictureWidth = with(density) { linePictureWidthOf(styles.lyrics, it.width.toDp()) } }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (line != null) Modifier.pickedChordPlace(line.line, drawn, styles.lyrics, placement) else Modifier)
                .typedLineBackdrop(isEdited = field != null || isSelected || isPicked)
                .then(selection)
                .then(if (field != null || line == null) Modifier else lineSemantics(line.line, drawn, shown, styles, editing.takeIf { areWordsEditable }, onChordClicked, onChordMoved, onChordRemoved))
                .then(
                    if (line != null) {
                        Modifier.lyricLineGestures(
                            placement = placement,
                            isPageScrolling = { page?.isScrolling == true },
                            chordAt = chordAt,
                            isLeftToField = { point -> currentFieldState != null && isOverWords(point) },
                            onPressed = {
                                overlayState.takePress()
                                // Its chords and places are pressed as they stand, which a chord made now would move.
                                currentFieldState?.keepPair()
                            },
                            onTap = { point ->
                                // A line not yet written has no gestures, so there is always a line here.
                                currentLine?.let {
                                    if (currentFieldState == null) editing.leaving()
                                    onLineTapped(it, currentLyrics, currentAreWordsEditable, isOverWords(point), placement.positionAt(point), chordAt(point), editing, currentOnChordClicked)
                                }
                            },
                            onDragStarted = { chord ->
                                dragged = placement.boundsOf(chord)?.let { DraggedChord(chord, it.topLeft, 0f, currentLyrics) }
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            },
                            onDrag = { distance -> dragged = dragged?.copy(distance = distance) },
                            onDrop = { distance ->
                                val chord = dragged
                                dragged = null
                                if (chord != null && distance != null && chord.lyrics == currentLyrics) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    droppedChordOf(placement, currentLyrics, chord, distance)?.let { movedChord(currentLyrics, chord.index, it, currentOnChordMoved, currentOnMarkMoved) }
                                }
                            },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            CompositionLocalProvider(LocalTextToolbar provides if (field != null) rememberCoveredTextToolbar() else LocalTextToolbar.current, LocalLinePictureWidth provides pictureWidth) {
                DrawnLyricLine(line = shown, styles = styles, sung = sung, isInline = isInline, placement = placement, liftedChord = lifted?.index, field = field)
            }
            lifted?.let { chord ->
                DraggedChordName(modifier = Modifier.align(AbsoluteAlignment.TopLeft), name = shown.chords[chord.index].name, chord = chord, styles = styles)
            }
        }
        if (row != null) ActionsUnderLine(row = row, fieldState = fieldState, editing = editing, edits = edits, onPendingChord = onPendingChord)
    }
}

/** The actions under a line typed into or selected, those of one not yet written where it has no [edits]. */
@Composable
private fun ActionsUnderLine(row: TypedLineRow, fieldState: VisualLineFieldState?, editing: PartLineEditing, edits: TypedLineEdits?, onPendingChord: (() -> Unit)?) {
    if (edits != null) {
        TypedLineActionsAtCaret(selection = { fieldState?.selection ?: TextRange(editing.caret) }, isStyled = fieldState != null, row = row, edits = edits, onPlaceTaken = { fieldState?.keepPair() })
    } else if (onPendingChord != null) {
        PendingLineActions(modifier = row.modifier, onChord = onPendingChord)
    }
}

/** What the keys of the actions under a line typed into in the field [state] do, as [onShortcut] does them. */
private fun TypedLineEdits.onShortcutIn(state: VisualLineFieldState): (KeyShortcut) -> Unit = { shortcut ->
    if (shortcut == KeyShortcut.ADD_CHORD) state.keepPair()
    onShortcut(shortcut, state.selection)
}

/** The line as the song view draws it for the reader's chords: over its words, or among them where they are [isInline]. */
@Composable
internal fun DrawnLyricLine(
    line: ChordProLine.Lyrics,
    styles: VisualLineStyles,
    sung: SungLine?,
    isInline: Boolean,
    placement: LyricLinePlacement,
    liftedChord: Int?,
    field: LyricLineField?,
) = if (isInline) {
    SongLineWithInlineChords(
        line = line,
        lyricsStyle = styles.lyrics,
        textMeasurements = styles.measurements,
        sung = sung,
        placement = placement,
        liftedChord = liftedChord,
        field = field,
    )
} else {
    SongLineWithChords(
        line = line,
        lyricsStyle = styles.lyrics,
        textMeasurements = styles.measurements,
        sung = sung,
        placement = placement,
        liftedChord = liftedChord,
        emptyChordRowHeight = styles.chordRowHeight,
        field = field,
    )
}

/**
 * What a tap on the written line [line] does, at the character [position] and on the chord [chord] where there is one:
 * its words are typed into, the chord is opened, or the place pressed is offered a chord; on a line of chords alone, words
 * are typed wherever no chord is pressed, its Chord adding one then.
 */
private fun onLineTapped(
    line: Int,
    lyrics: ChordProLine.Lyrics,
    areWordsEditable: Boolean,
    isOverWords: Boolean,
    position: Int?,
    chord: Int?,
    editing: PartLineEditing,
    onChordClicked: (LyricChordPlace) -> Unit,
) {
    when {
        areWordsEditable && isOverWords && lyrics.text.isNotBlank() -> position?.let { editing.start(line, it) }
        chord != null -> onChordClicked(lyricChordPlaceOf(line, lyrics, chord))
        // A line of chords alone is drawn with no row for words, so anywhere but on its chords is where they are typed.
        areWordsEditable && lyrics.text.isBlank() -> editing.start(line, position ?: 0)
        areWordsEditable -> position?.let { onChordClicked(LyricChordPlace(line, null, ChordProLyricChords.pressedPlaceOf(lyrics, it), null)) }
        // A row of marks is selected, the place pressed where its Chord adds one.
        else -> editing.start(line, position ?: lyrics.text.length)
    }
}

/**
 * What a screen reader is offered of the written line [line] ([lyricLineSemantics]): its words typed into through
 * [editing] where they can be.
 */
@Composable
private fun lineSemantics(
    line: Int,
    drawn: ChordProLine.Lyrics,
    shown: ChordProLine.Lyrics,
    styles: VisualLineStyles,
    editing: PartLineEditing?,
    onChordClicked: (LyricChordPlace) -> Unit,
    onChordMoved: (bracket: Int, position: Int) -> Unit,
    onChordRemoved: (bracket: Int) -> Unit,
): Modifier {
    val onEditWords = editing?.let { { it.start(line, 0) } }
    return Modifier.lyricLineSemantics(drawn, shown, line, styles.lyrics.textDirection == TextDirection.Rtl, onEditWords, onChordClicked, onChordMoved, onChordRemoved)
}

/**
 * The actions under a line typed into or selected ([TypedLineActions]), each acting at the caret, the [selection]'s start,
 * where it needs one ([onPlaceTaken] told before one a sheet or a menu is opened for); a style over the selection, offered where the line's words are typed into ([isStyled]).
 */
@Composable
private fun TypedLineActionsAtCaret(selection: () -> TextRange, isStyled: Boolean, row: TypedLineRow, edits: TypedLineEdits, onPlaceTaken: () -> Unit) = TypedLineActions(
    modifier = row.modifier,
    metadata = edits.metadata,
    onChord = {
        onPlaceTaken()
        edits.onChord(selection().start)
    },
    onAdded = edits.onAdded,
    canMoveUp = edits.line.canMove(true),
    canMoveDown = edits.line.canMove(false),
    onMoved = { isUp -> edits.line.onMoved(isUp, selection().start) },
    onSectionSplit = edits.onSectionSplit?.let { split -> { environment, label -> split(selection().start, environment, label) } },
    onFormatted = { format -> edits.onFormatted(format, selection()) },
    isStyled = isStyled,
    onDuplicated = { edits.line.onDuplicated(selection().start) },
    onDeleted = edits.line.onDeleted,
    pictureAfter = {
        onPlaceTaken()
        edits.pictureAfter()
    },
    pictures = edits.pictures,
)

/**
 * [lyrics] with its chords in [notation], an annotation's and a mark's words as written, and its pictures as large as
 * [imageSizes] has them.
 */
internal fun shownIn(lyrics: ChordProLine.Lyrics, notation: ChordNotation, imageSizes: Map<String, SongImageSize>) =
    lyrics.withPictureSizes(imageSizes).copy(chords = lyrics.chords.map { if (it.isAnnotation || it.isMark) it else it.copy(name = laneChordNameOf(it.name, notation)) })

/** Whether the chord at [chord] of [lyrics] is pressed and dragged: a chord, an annotation, or a chord row's mark. */
private fun isMovable(lyrics: ChordProLine.Lyrics, chord: Int) = isEditableChord(lyrics, chord) || lyrics.chords.getOrNull(chord)?.isMark == true

/** The chord at [index] of [lyrics] moved to [position]: by its bracket ([onChordMoved]), or a mark by its place among the marks. */
private fun movedChord(
    lyrics: ChordProLine.Lyrics,
    index: Int,
    position: Int,
    onChordMoved: (bracket: Int, position: Int) -> Unit,
    onMarkMoved: (mark: Int, position: Int) -> Unit,
) {
    val bracket = ChordProLyricChords.bracketOf(lyrics, index)
    val mark = markIndexOf(lyrics, index)
    if (bracket != null) onChordMoved(bracket, position) else if (mark != null) onMarkMoved(mark, position)
}

/**
 * The new place of [chord] of [lyrics] dropped [distance] along its row, or null where it lands where it stood: the
 * chord's first character stands at its left edge, so that is the column it is set at; among the words, on its own row.
 */
private fun droppedChordOf(placement: LyricLinePlacement, lyrics: ChordProLine.Lyrics, chord: DraggedChord, distance: Float): Int? {
    val target = placement.boundsOf(chord.index)?.let { Offset(it.left + distance + 1f, if (placement.isInline) it.center.y else it.bottom + 1f) } ?: return null
    val position = placement.positionAt(target)?.let { ChordProLyricChords.droppedPlaceOf(lyrics, it) } ?: return null
    return position.takeIf { position != lyrics.chords[chord.index].position }
}

/**
 * The name of a chord being dragged, following the finger along its row, on a background so it reads over the words. Its
 * place and the finger's way are measured from the left in a right-to-left interface too, so nothing here is mirrored.
 */
@Composable
private fun DraggedChordName(modifier: Modifier, name: String, chord: DraggedChord, styles: VisualLineStyles) = Text(
    modifier = modifier
        .absoluteOffset { IntOffset((chord.origin.x + chord.distance).roundToInt(), chord.origin.y.roundToInt()) }
        .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraSmall),
    text = name,
    style = styles.chord,
    color = LocalSecondAccentColor.current,
)

/**
 * The chord at [index] of a line being dragged, drawn at [origin] at rest, [distance] along its row so far, the line
 * being [lyrics] as it started.
 */
private data class DraggedChord(val index: Int, val origin: Offset, val distance: Float, val lyrics: ChordProLine.Lyrics)

/**
 * The field of a line [isTypedInto], else null. A line typed into keeps its field whatever its words make of it on the
 * way, or the first `-` after a chord would close the keyboard; a chord row of marks opens none (it is selected instead).
 */
@Composable
private fun rememberFieldState(isTypedInto: Boolean, isMarkedRow: Boolean, lyrics: ChordProLine.Lyrics, editing: PartLineEditing, areChordsInline: Boolean): VisualLineFieldState? {
    if (!isTypedInto) return null
    val opened = remember(editing.session, areChordsInline) { OpenedField() }
    return opened.state ?: if (isMarkedRow) null else VisualLineFieldState(lyrics, editing.caret, areChordsInline, editing.caretChords).also { opened.state = it }
}

/** The field of a line typed into, once there is one, for as long as its typing goes on. */
private class OpenedField(var state: VisualLineFieldState? = null)

/** How far past its name a chord can be grabbed, so a short one (`A`) is no target smaller than a finger. */
private val CHORD_SLOP = 12.dp

/** The same for a chord among the words, whose letters on either side are typed into. */
private val INLINE_CHORD_SLOP = 4.dp
