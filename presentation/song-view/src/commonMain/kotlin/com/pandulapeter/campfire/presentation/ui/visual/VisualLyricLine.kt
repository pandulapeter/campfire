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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.songView.LyricLinePlacement
import com.pandulapeter.campfire.presentation.ui.songView.SongLineWithChords
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import kotlin.math.roundToInt

/**
 * A lyric line of the Visual pane, drawn as the song view draws it (`SongLineWithChords`, the chord heard lit where it is
 * sung over a grid), its chords in the reader's notation, and edited in place: selecting a chord opens it
 * ([onChordClicked] with its bracket), selecting anywhere else a place to add one there (its bracket null), and a chord
 * dragged sideways ([lyricLineGestures]) leaves its place, following the finger, and is dropped where its first character then stands ([onChordMoved]), so it keeps
 * its column over the syllable it lands on. A line the text continues over several ([SongBlockLine.isContinued]) is drawn alone.
 */
@Composable
internal fun VisualLyricLine(
    line: SongBlockLine,
    lyrics: ChordProLine.Lyrics,
    sung: SungLine?,
    notation: ChordNotation,
    styles: VisualLineStyles,
    onChordClicked: (LyricChordPlace) -> Unit,
    onChordMoved: (bracket: Int, position: Int) -> Unit,
) {
    val shown = remember(lyrics, notation) {
        lyrics.copy(chords = lyrics.chords.map { if (it.isAnnotation || it.isMark) it else it.copy(name = laneChordNameOf(it.name, notation)) })
    }
    val placement = remember { LyricLinePlacement() }
    val hapticFeedback = LocalHapticFeedback.current
    val slop = with(LocalDensity.current) { CHORD_SLOP.toPx() }
    var dragged by remember { mutableStateOf<DraggedChord?>(null) }
    val currentLyrics by rememberUpdatedState(lyrics)
    val currentLine by rememberUpdatedState(line.line)
    val currentOnChordClicked by rememberUpdatedState(onChordClicked)
    val currentOnChordMoved by rememberUpdatedState(onChordMoved)
    val isEditable = !line.isContinued
    val chordAt = { point: Offset -> placement.chordAt(point, slop)?.takeIf { isEditableChord(currentLyrics, it) } }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isEditable) {
                    Modifier.lyricLineGestures(
                        placement = placement,
                        chordAt = chordAt,
                        onTap = { point ->
                            val chord = chordAt(point)
                            val place = if (chord != null) {
                                val written = currentLyrics.chords[chord]
                                LyricChordPlace(currentLine, ChordProLyricChords.bracketOf(currentLyrics, chord), written.position, written.name)
                            } else {
                                placement.positionAt(point)?.let { LyricChordPlace(currentLine, null, it, null) }
                            }
                            place?.let(currentOnChordClicked)
                        },
                        onDragStarted = { chord ->
                            dragged = placement.boundsOf(chord)?.let { DraggedChord(chord, it.topLeft, 0f) }
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        },
                        onDrag = { distance -> dragged = dragged?.copy(distance = distance) },
                        onDrop = { distance ->
                            val chord = dragged
                            dragged = null
                            if (chord != null && distance != null) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                // The chord's first character stands at its left edge, so that is the column it is set at.
                                val target = placement.boundsOf(chord.index)?.let { Offset(it.left + distance + 1f, it.bottom + 1f) }
                                val bracket = ChordProLyricChords.bracketOf(currentLyrics, chord.index)
                                val position = target?.let(placement::positionAt)
                                if (bracket != null && position != null && position != currentLyrics.chords[chord.index].position) {
                                    currentOnChordMoved(bracket, position)
                                }
                            }
                        },
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        if (lyrics.chords.isEmpty()) {
            ChordlessLine(lyrics = lyrics, styles = styles, placement = placement)
        } else {
            SongLineWithChords(line = shown, lyricsStyle = styles.lyrics, textMeasurements = styles.measurements, sung = sung, placement = placement, liftedChord = dragged?.index)
        }
        dragged?.let { chord -> DraggedChordName(name = shown.chords[chord.index].name, chord = chord, styles = styles) }
    }
}

/** A line with no chord: its words under the room a chord row takes, so a chord can be added over them. */
@Composable
private fun ChordlessLine(lyrics: ChordProLine.Lyrics, styles: VisualLineStyles, placement: LyricLinePlacement) {
    val top = styles.chordRowHeight
    val padding = with(LocalDensity.current) { top.toDp() }
    Text(
        modifier = Modifier.fillMaxWidth().padding(top = padding),
        text = lyrics.text,
        style = styles.lyrics,
        onTextLayout = { placement.placed(layout = it, line = lyrics, top = top.toFloat()) },
    )
}

/** The name of a chord being dragged, following the finger along its row, on a background so it reads over the words. */
@Composable
private fun DraggedChordName(name: String, chord: DraggedChord, styles: VisualLineStyles) = Text(
    modifier = Modifier
        .offset { IntOffset((chord.origin.x + chord.distance).roundToInt(), chord.origin.y.roundToInt()) }
        .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraSmall),
    text = name,
    style = styles.chord,
    color = LocalSecondAccentColor.current,
)

/** The chord at [index] of a line being dragged, drawn at [origin] at rest, [distance] along its row so far. */
private data class DraggedChord(val index: Int, val origin: Offset, val distance: Float)

/** How far past its name a chord can be grabbed, so a short one (`A`) is no target smaller than a finger. */
private val CHORD_SLOP = 12.dp
