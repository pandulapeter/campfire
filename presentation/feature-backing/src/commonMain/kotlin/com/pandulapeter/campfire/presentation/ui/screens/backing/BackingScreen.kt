/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackMix
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.metronome.rememberMetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.navigation.ScrollToTopOnRequest

/**
 * The groovebox: the draft's backing played while it is edited on one surface. Pinned at the top, the tempo, a
 * floating pill of the click and the Preferences (opened on the page of the backing's count-in and mix) on the search
 * pill's spot, and play and stop (on the New button's spot, as the Metronome's), then the style; under them the step grid
 * scrolls, every bar of the pattern in one row. Every edit is written into the draft's ChordPro text (`BackingDraftText`) and,
 * while it plays, reaches the engine from the next beat, the loop keeping its place. Nothing here writes into the library.
 */
@Composable
fun BackingScreen(
    modifier: Modifier = Modifier,
    holders: BackingHolders,
    scrollPosition: ScrollPosition,
    contentPadding: PaddingValues,
) {
    val controller = holders.metronomeController
    val player = controller.backingPlayer
    val text by controller.backingDraft.text.collectAsStateWithLifecycle()
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val loop by player.loop.collectAsStateWithLifecycle()
    val isClickSounding by player.isClickSounding.collectAsStateWithLifecycle()
    val clickBeat = rememberClickBeat(controller = controller, isClickSounding = isClickSounding)
    val scrollState = rememberRetainedScrollState(scrollPosition)
    ScrollToTopOnRequest(
        requests = holders.navigator.scrollToTopRequests,
        destination = CampfireDestination.Backing,
        scrollState = scrollState,
        onSelectDestination = holders.selectTopLevelDestination,
    )
    // The draft is read with the preferences, which the launch screen waits for, so this is never seen in practice.
    val draft = text ?: return
    val changeDraft = { changed: String ->
        controller.backingDraft.update(changed)
        player.update(changed)
    }
    val style = remember(draft) { BackingDraftText.styleOf(draft) }
    val bpm = remember(draft) { BackingDraftText.tempoOf(draft) }
    val timeSignature = remember(draft) { BackingDraftText.timeSignatureOf(draft) }
    val key = remember(draft) { BackingDraftText.keyOf(draft) }
    val grid = remember(style) { style?.let(::stepGridOf) }
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    var openedTrack by remember { mutableStateOf<Int?>(null) }
    val changeStyle = { edited: BackingStyle -> changeDraft(BackingDraftText.withEditedStyle(draft, edited)) }
    val openedGridTrack = openedTrack?.let { grid?.tracks?.getOrNull(it) }
    if (style != null && openedGridTrack != null) {
        BackingTrackSheetHost(
            track = openedGridTrack,
            style = style,
            player = player,
            onStyleChanged = changeStyle,
            onDismiss = { openedTrack = null },
        )
    }
    Column(
        // A backing is played along with, both hands on the instrument, as a click is.
        modifier = modifier.fillMaxSize().padding(contentPadding.only(top = true)).then(if (isPlaying) Modifier.keepScreenOn() else Modifier),
    ) {
        BackingControls(
            modifier = Modifier.padding(top = NEW_ITEM_BUTTON_TOP_INSET),
            bpm = bpm,
            isPlaying = isPlaying,
            isClickToggleEnabled = loop != null,
            isClickSounding = isClickSounding,
            clickBeat = clickBeat,
            onBpmChanged = { value -> changeDraft(BackingDraftText.withTempo(draft, MetronomePattern.coerceBpm(value))) },
            onClickToggled = player::toggleClick,
            onPlayStop = { if (isPlaying) player.stop() else player.start(draft) },
            onPreferencesClicked = { holders.dialogHost.showDialog(DialogType.Preferences(PreferencesContext.BACKING, PreferencesPage.PLAYBACK)) },
            contentPadding = contentPadding.only(start = true, end = true),
        )
        BackingSettingsRow(
            style = style,
            timeSignature = timeSignature,
            key = key,
            onStylePicked = { picked: BackingStyle ->
                println("Backing style picked: built-in")
                // The mix was set for the tracks of the style replaced, which the picked one's need not match.
                player.updateTrackMix { BackingTrackMix() }
                changeDraft(BackingDraftText.withStyle(draft, picked))
            },
            onTimeSignatureChanged = { picked ->
                if (picked != timeSignature) {
                    println("Backing time signature changed: $picked")
                    changeDraft(BackingDraftText.withTimeSignature(draft, picked))
                }
            },
            onKeyMoved = { semitones ->
                println("Backing key moved")
                changeDraft(BackingDraftText.withKeyMoved(draft, semitones))
            },
            contentPadding = contentPadding.only(start = true, end = true),
        )
        if (style != null && grid != null) {
            BackingStepGrid(
                modifier = Modifier.weight(1f),
                grid = grid,
                heardBeat = player.heardBeat,
                loop = loop,
                scrollState = scrollState,
                trackMix = trackMix,
                onCellChanged = { track, bar, step, value ->
                    println("Backing step edited")
                    changeStyle(style.withCell(grid, track = track, bar = bar, step = step, value = value))
                },
                onTrackHeadClicked = { openedTrack = it },
                onTrackAdded = { instrument ->
                    println("Backing track added: ${instrument.id}")
                    changeStyle(style.withTrackAdded(grid, instrument))
                },
                onPatternBarsPicked = { bars ->
                    println("Backing pattern made $bars bars long")
                    changeStyle(style.withPatternBars(bars))
                },
                contentPadding = contentPadding.only(start = true, end = true, bottom = true),
            ) {
                BackingChordLaneHost(
                    draft = draft,
                    heardBeat = player.heardBeat,
                    loop = loop,
                    userPreferences = holders.userPreferences,
                    onDraftChanged = changeDraft,
                )
            }
        }
    }
}

/**
 * The sheet of [track]: its mix is the player's for the session, its instrument and its removal are written into
 * [style]. A track removed takes its place in the mix with it, so the tracks after it keep their own.
 */
@Composable
private fun BackingTrackSheetHost(
    track: StepGridTrack,
    style: BackingStyle,
    player: BackingPlayer,
    onStyleChanged: (BackingStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    val level = trackMix.of(track.index)
    BackingTrackSheet(
        title = trackNameOf(track),
        level = level,
        instrument = track.instrument,
        canRemove = style.tracks.size > 1,
        onLevelChanged = { changed ->
            when {
                changed.isMuted != level.isMuted -> println(if (changed.isMuted) "Backing track muted" else "Backing track unmuted")
                changed.isSoloed != level.isSoloed -> println(if (changed.isSoloed) "Backing track soloed" else "Backing track unsoloed")
            }
            player.updateTrackMix { withTrack(track.index) { changed } }
        },
        onInstrumentPicked = { instrument ->
            println("Backing track instrument changed: ${instrument.id}")
            onStyleChanged(style.withTrackInstrument(track.index, instrument))
        },
        onRemove = {
            println("Backing track removed")
            player.updateTrackMix { withoutTrack(track.index) }
            onStyleChanged(style.withTrackRemoved(track.index))
        },
        onDismiss = onDismiss,
    )
}

/**
 * The click toggle's mark, moved by the engine's beats as the Metronome tab's and the dock's are, where the visual beat
 * is on; only while the clicks sound under the backing, since a silenced click still runs the engine's beats.
 */
@Composable
private fun rememberClickBeat(controller: MetronomeController, isClickSounding: Boolean): MetronomeIconBeat {
    val metronomeSettings = controller.metronomeSettings.collectAsStateWithLifecycle()
    val isVisualBeatEnabled by remember(metronomeSettings) { derivedStateOf { metronomeSettings.value.isVisualBeatEnabled } }
    return rememberMetronomeIconBeat(
        playback = controller.metronomePlayback,
        beats = controller.metronomeBeats,
        isEnabled = isClickSounding && isVisualBeatEnabled,
    )
}
