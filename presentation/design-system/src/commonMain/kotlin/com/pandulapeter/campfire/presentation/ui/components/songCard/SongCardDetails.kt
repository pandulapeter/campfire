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

import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.resources.shared_link_mark
import com.pandulapeter.campfire.presentation.resources.ic_link
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.localization.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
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
 * ([shortTempo]) and then its place, and the duration goes last, the key being what a player looks for. The mark of a song
 * shared as a link ([isShared]) ends the line where all of them leave it room. A tempo left out is still read out.
 */
@Composable
internal fun SongCardDetails(
    note: SongListItemNote?,
    tempo: SongListItemNote?,
    shortTempo: SongListItemNote?,
    duration: String?,
    isShared: Boolean,
) = Layout(
    contents = listOf(
        { SongCardNote(note = note, hasGapBefore = false) },
        {
            FirstThatFits(modifier = Modifier.readAs(tempo?.description)) {
                SongCardNote(note = tempo, hasGapBefore = note != null)
                if (shortTempo != null) SongCardNote(note = shortTempo, hasGapBefore = note != null)
            }
        },
        {
            if (duration != null) {
                FirstThatFits {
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
            }
        },
        { SharedMark(isShared = isShared, hasGapBefore = note != null || tempo != null || duration != null) },
    ),
) { (notes, tempos, durations, marks), constraints ->
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    var room = constraints.maxWidth
    fun measure(measurables: List<Measurable>) = measurables.map { measurable ->
        measurable.measure(loose.copy(maxWidth = room)).also { if (room != Constraints.Infinity) room -= it.width }
    }
    val notePlaceables = measure(notes)
    val durationPlaceables = measure(durations)
    val placeables = notePlaceables + measure(tempos) + durationPlaceables + measure(marks)
    val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeables.sumOf { it.width }.coerceIn(constraints.minWidth, constraints.maxWidth), height) {
        var x = 0
        placeables.forEach {
            it.placeRelative(x, (height - it.height) / 2)
            x += it.width
        }
    }
}

/** The link at the end of the line, for a song shared as one. */
@Composable
private fun SharedMark(
    isShared: Boolean,
    hasGapBefore: Boolean,
) = FirstThatFits {
    AnimatedVisibilityOnChange(
        visible = isShared,
        enter = fadeIn() + expandHorizontally(),
        exit = fadeOut() + shrinkHorizontally(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hasGapBefore) SongCardGap()
            // As tall as the line, so that a card with nothing else on it is as tall as one with a key.
            val lineHeight = with(LocalDensity.current) { drawnLineHeight(MaterialTheme.typography.labelMedium) }
            Icon(
                modifier = Modifier.size(lineHeight).readAs(stringResource(Res.string.shared_link_mark)),
                painter = painterResource(Res.drawable.ic_link),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The first of [content] that is whole within the width there is, or nothing, taking no room. */
@Composable
private fun FirstThatFits(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = Layout(
    modifier = modifier,
    content = content,
) { measurables, constraints ->
    val placeable = measurables.firstOrNull { it.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth }?.measure(constraints)
    layout(placeable?.width ?: 0, placeable?.height ?: 0) { placeable?.placeRelative(0, 0) }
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
