/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.resources.song_details_playing_edit
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.bounceHorizontalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.fadingHorizontalEdges
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper

/**
 * The song's own values in one row over the song editor's Visual pane, each chip saying the value the song names, or what
 * it would set where it names none: the tempo and the time signature ([isTimingShown]), each opening its control in a
 * sheet, written into the [session]'s draft at once and heard from the next beat, and the capo ([isCapoShown]), opening
 * the Song defaults ([onOpenSongDefaults]), since a capo changed may move the key with it. A song that has a capo has no
 * chip for it, the key card over the row naming it. The row folds while a touch keyboard is up, whose room is the line's
 * typed into; the sheets stand outside it, so that a tempo typed keeps its sheet.
 */
@Composable
fun SongValuesRow(
    modifier: Modifier = Modifier,
    session: BackingSession,
    isTimingShown: Boolean,
    isCapoShown: Boolean,
    contentPadding: PaddingValues,
    onOpenSongDefaults: () -> Unit,
) {
    val text by session.draft.text.collectAsStateWithLifecycle()
    val read = text ?: return
    val reading = remember(session, read) { session.draft.readingOf(read) }
    val metadata = reading.song.metadata
    val edits = remember(session) { BackingEdits(session) }
    // What the steps of one opening of the tempo's sheet merge by, so that they are undone as one; null while it is closed.
    var tempoOpening by remember { mutableStateOf<Any?>(null) }
    var timeOpening by remember { mutableStateOf<TimeSignatureSheetOpening?>(null) }
    tempoOpening?.let { opening ->
        SongTempoSheet(
            bpm = reading.songTempo,
            onStep = { delta ->
                if (!session.draft.continues(opening)) println("Visual song tempo set")
                // From the text's own tempo, not the one drawn: a held stepper steps again before the screen draws.
                edits.change(merge = opening) { current ->
                    BackingDraftText.withTempo(current, MetronomePattern.coerceBpm(session.draft.readingOf(current).songTempo + delta))
                }
            },
            onSet = { bpm ->
                if (!session.draft.continues(opening)) println("Visual song tempo set")
                edits.change(merge = opening) { current -> BackingDraftText.withTempo(current, bpm) }
            },
            onDismiss = { tempoOpening = null },
        )
    }
    timeOpening?.let { opening ->
        BackingTimeSignatureSheet(
            timeSignature = reading.songTimeSignature,
            onChange = { picked -> edits.changeTimeSignature(reading.songTimeSignature, picked, opening) },
            onDismiss = { timeOpening = null },
        )
    }
    val isCapoOffered = isCapoShown && (metadata.capo ?: 0) <= 0
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isKeyboardVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    AnimatedVisibility(
        visible = !isKeyboardVisible && (isTimingShown || isCapoOffered),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val scrollState = rememberScrollState()
        Row(
            modifier = modifier
                .fillMaxWidth()
                .fadingHorizontalEdges(scrollState)
                .bounceHorizontalScroll(scrollState)
                .padding(contentPadding)
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // A chip lays its text out by weight, which is no width at all in a row that scrolls sideways.
            val chip = Modifier.width(IntrinsicSize.Max)
            if (isTimingShown) {
                val tempo = stringResource(Res.string.song_editor_insert_tempo)
                val time = stringResource(Res.string.metronome_time_signature)
                PickerChip(
                    modifier = chip,
                    text = if (metadata.tempo.isNullOrBlank()) tempo else stringResource(Res.string.song_details_tempo, reading.songTempo.toString()),
                    onClickLabel = tempo,
                    onClick = { tempoOpening = Any() },
                )
                PickerChip(
                    modifier = chip,
                    text = if (metadata.time.isNullOrBlank()) time else reading.songTimeSignature.toString(),
                    onClickLabel = time,
                    onClick = { timeOpening = TimeSignatureSheetOpening(reading.styles.filter { it.fits(reading.songTimeSignature) }) },
                )
            }
            AnimatedVisibility(
                visible = isCapoOffered,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                PickerChip(
                    modifier = chip,
                    text = stringResource(Res.string.song_editor_insert_capo),
                    onClickLabel = stringResource(Res.string.song_details_playing_edit),
                    onClick = onOpenSongDefaults,
                )
            }
        }
    }
}

/** The song's tempo on the stepper a part's is set with, every step written at once, so the sheet only closes. */
@Composable
private fun SongTempoSheet(
    bpm: Int,
    onStep: (delta: Int) -> Unit,
    onSet: (Int) -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.song_editor_insert_tempo),
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    TempoStepper(
        modifier = Modifier.padding(contentPadding).padding(horizontal = 16.dp, vertical = 8.dp),
        bpm = bpm,
        isDefault = true,
        onStep = onStep,
        onSet = { onSet(MetronomePattern.coerceBpm(it)) },
        onReset = null,
    )
}
