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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.metronome.rememberMetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.navigation.ScrollToTopOnRequest

/**
 * The groovebox: the draft's backing played while it is edited on one surface. Pinned at the top, the tempo, the click,
 * and play and stop (on the New button's spot, as the Metronome's), then the style and the bar shown; under them the
 * step grid scrolls. Every edit is written into the draft's ChordPro text (`BackingDraftText`) and, while it plays,
 * reaches the engine from the next beat, the loop keeping its place. Nothing here writes into the library.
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
    val grid = remember(style) { style?.let(::stepGridOf) }
    var chosenBar by rememberSaveable { mutableIntStateOf(0) }
    // A style picked with fewer bars than the one before shows its last.
    val shownBar = chosenBar.coerceAtMost((grid?.bars ?: 1) - 1)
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
            contentPadding = contentPadding.only(start = true, end = true),
        )
        BackingStyleRow(
            style = style,
            timeSignature = timeSignature,
            bars = grid?.bars ?: 1,
            shownBar = shownBar,
            onStylePicked = { picked: BackingStyle ->
                println("Backing style picked: built-in")
                changeDraft(BackingDraftText.withStyle(draft, picked))
            },
            onBarShown = { chosenBar = it },
            contentPadding = contentPadding.only(start = true, end = true),
        )
        if (style != null && grid != null) {
            BackingStepGrid(
                modifier = Modifier.weight(1f),
                grid = grid,
                shownBar = shownBar,
                heardBeat = player.heardBeat,
                loop = loop,
                scrollState = scrollState,
                onCellTapped = { track, step ->
                    println("Backing step edited")
                    changeDraft(BackingDraftText.withEditedStyle(draft, style.withCellCycled(grid, track = track, bar = shownBar, step = step)))
                },
                contentPadding = contentPadding.only(start = true, end = true, bottom = true),
            )
        }
    }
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
