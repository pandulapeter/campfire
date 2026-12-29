/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songCard

import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.AnimatedContentOnChange
import com.pandulapeter.campfire.presentation.ui.components.AnimatedVisibilityOnChange
import com.pandulapeter.campfire.presentation.ui.components.labels.IconLabel
import com.pandulapeter.campfire.presentation.ui.components.labels.IconLabelMark
import com.pandulapeter.campfire.presentation.ui.components.readAs
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * The details line of a song card: its key, its tempo, and its duration on one line, each whole or not at all, since half
 * a duration says nothing. Where the line is too short for all of them, the tempo first gives up its time signature
 * ([shortTempo]) and then its place, and the duration goes last, the key being what a player looks for. A tempo
 * left out is still read out.
 *
 * Where not even one of them is whole, the first is cut short rather than the line left empty or away: a card never gets
 * lower as it gets narrower, or a list whose cards the fast scroller's column narrows would fit, widen them again, and
 * never come to rest (`SongCardHeightTest`).
 */
@Composable
internal fun SongCardDetails(
    note: SongListItemNote?,
    tempo: SongListItemNote?,
    shortTempo: SongListItemNote?,
    duration: String?,
) = Layout(
    contents = listOf(
        { SongCardNote(note = note, hasGapBefore = false) },
        // Reads the tempo out whichever of its notes is drawn, or neither: a note composed but not placed is read out too.
        { Spacer(modifier = Modifier.readAs(tempo?.description)) },
        {
            Box(modifier = Modifier.clearAndSetSemantics {}) { SongCardNote(note = tempo, hasGapBefore = note != null) }
            if (shortTempo != null) {
                Box(modifier = Modifier.clearAndSetSemantics {}) { SongCardNote(note = shortTempo, hasGapBefore = note != null) }
            }
        },
        {
            if (duration != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Follows the notes, which fade and close up where they stand rather than leaving the line
                    // in one frame, so the duration slides once instead of jumping and then sliding.
                    AnimatedVisibilityOnChange(
                        visible = note != null || tempo != null,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut() + shrinkHorizontally(),
                    ) {
                        SongCardGap()
                    }
                    IconLabel(text = duration, mark = IconLabelMark.DURATION)
                }
            }
        },
    ),
) { (notes, readTempo, tempos, durations), constraints ->
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    var room = constraints.maxWidth
    fun Measurable.isWhole() = maxIntrinsicWidth(Constraints.Infinity) <= room
    fun Measurable.measureInRoom() = measure(loose.copy(maxWidth = room)).also { if (room != Constraints.Infinity) room -= it.width }
    val notePlaceable = notes.single().measureInRoom()
    val wholeDuration = durations.firstOrNull { it.isWhole() }?.measureInRoom()
    val wholeTempo = tempos.firstOrNull { it.isWhole() }?.measureInRoom()
    val isAnyWhole = notePlaceable.width > 0 || wholeDuration != null || (wholeTempo != null && wholeTempo.width > 0)
    val cutValue = if (isAnyWhole) null else (if (wholeTempo == null) tempos else durations).lastOrNull()?.measureInRoom()
    // In the order they are read out, which is the order they are placed in.
    val placeables = listOfNotNull(notePlaceable, readTempo.single().measure(loose), wholeTempo, wholeDuration, cutValue)
    val height = placeables.maxOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeables.sumOf { it.width }.coerceIn(constraints.minWidth, constraints.maxWidth), height) {
        var x = 0
        placeables.forEach {
            it.placeRelative(x, (height - it.height) / 2)
            x += it.width
        }
    }
}

/**
 * One of the things a song row says about how the song is played, on the line under the artist: the key it sounds in where it is
 * listed, drawn in the accent color the song details header keeps for what is played, or that the file has no chords
 * at all - never both, since the viewer names no key for a song there is nothing to play and a row that named one
 * would be contradicting the screen it opens - and the tempo it is played at.
 *
 * @param isEmphasized Whether the note is drawn in the accent color, which is what a key is.
 * @param description What the note is read out as, since a key is two letters that say nothing on their own.
 * @param mark What the note is drawn with in front of it ([IconLabel]), in the note's color; null for the text alone.
 */
internal data class SongListItemNote(
    val text: String,
    val isEmphasized: Boolean,
    val description: String = text,
    val mark: IconLabelMark? = null,
)

/**
 * A [SongListItemNote] on the song card's details line, with the gap that separates it from whatever stands in front of
 * it.
 *
 * The note changes under the reader: a transposition or a capo renames the key, a stepper in a setlist moves the
 * tempo, and the chords switched off take the key away altogether. So it is crossfaded where it stands and the line closes
 * up around it, rather than the row being redrawn around the change. The color is resolved inside rather than carried
 * by the state, since the scheme is interpolated on every frame of a theme change and each of those frames would
 * start another crossfade.
 *
 * @param hasGapBefore Whether another value stands in front of it, which the first one on the line has nothing to be
 *   set apart from.
 */
@Composable
private fun SongCardNote(
    note: SongListItemNote?,
    hasGapBefore: Boolean,
) = AnimatedContentOnChange(
    targetState = note,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
) { currentNote ->
    if (currentNote != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The tempo's gap comes and goes with the key in front of it, so it closes up the way the duration's does.
            AnimatedVisibilityOnChange(
                visible = hasGapBefore,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                SongCardGap()
            }
            val noteModifier = Modifier.readAs(currentNote.description)
            val noteColor = if (currentNote.isEmphasized) LocalSecondAccentColor.current else MaterialTheme.colorScheme.onSurfaceVariant
            if (currentNote.mark == null) {
                Text(
                    modifier = noteModifier,
                    text = currentNote.text,
                    style = nameStyle(currentNote.text, MaterialTheme.typography.labelMedium),
                    color = noteColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                IconLabel(
                    modifier = noteModifier,
                    text = currentNote.text,
                    mark = currentNote.mark,
                    color = noteColor,
                )
            }
        }
    }
}

/**
 * What sets two values on a song card's details line apart: only a gap, since each starts with its own mark (or is the
 * key, in its own color). A narrow window narrows it, since there every dp of the line is one more letter.
 */
@Composable
private fun SongCardGap() = Spacer(modifier = Modifier.width(if (isNarrowSongCardWindow) NARROW_SONG_CARD_GAP_WIDTH else SONG_CARD_GAP_WIDTH))

private val SONG_CARD_GAP_WIDTH = 8.dp
private val NARROW_SONG_CARD_GAP_WIDTH = 6.dp
