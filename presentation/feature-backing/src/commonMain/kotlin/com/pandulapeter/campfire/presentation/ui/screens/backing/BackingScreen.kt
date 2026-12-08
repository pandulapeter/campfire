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

import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberChordProProblems
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackMix
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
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
import kotlinx.coroutines.flow.StateFlow

/**
 * The groovebox: the draft's backing played while it is edited. Pinned at the top, the choice of Visual, one page of two
 * parts, the groove (its step grid) over the chart (the tempo, the key, and the sections), or Text, the whole draft typed
 * into ([BackingViewToggle]), then a floating pill of Undo, Redo, the click, and the menu ([BackingMenu]: saving the
 * groove, Start over, and the Preferences) on the search pill's spot, and play and stop (on the New button's spot, as the
 * Metronome's). The style and the time signature head the groove ([BackingGroovePart]), scrolling with the page; Text
 * has no need of them, being the whole draft, `{time}` and the style included. Every edit is written into the draft's
 * ChordPro text (`BackingDraftText`) and, while it plays, reaches the engine from the next beat, the loop keeping its
 * place. Only the menu's saves write into the library ([BackingGrooves]).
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
    val settledText by controller.backingDraft.settled.collectAsStateWithLifecycle()
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val isClickSounding by player.isClickSounding.collectAsStateWithLifecycle()
    val clickBeat = rememberClickBeat(controller = controller, isClickSounding = isClickSounding)
    val scrollState = rememberRetainedScrollState(scrollPosition)
    val sectionDragScroll = remember(scrollState) { SectionDragScroll(scrollState) }
    val density = LocalDensity.current
    SideEffect { sectionDragScroll.bottomInset = with(density) { contentPadding.calculateBottomPadding().toPx() } }
    ScrollToTopOnRequest(
        requests = holders.navigator.scrollToTopRequests,
        destination = CampfireDestination.Backing,
        scrollState = scrollState,
        onSelectDestination = holders.selectTopLevelDestination,
    )
    // The draft is read with the preferences, which the launch screen waits for, so this is never seen in practice.
    val draft = text ?: return
    val edits = remember(controller) { BackingEdits(draft = controller.backingDraft, player = player) }
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    // Held here as well as written, so that a pick shows at once rather than once the preferences come back.
    var isTextShown by remember { mutableStateOf(userPreferences?.isBackingTextShown == true) }
    // What typing has not settled yet is neither read nor played; the Text side alone shows it.
    val settled = settledText ?: draft
    // After any edit the draft already holds this text's reading, so drawing it parses nothing.
    val reading = remember(settled) { controller.backingDraft.readingOf(settled) }
    val style = reading.style
    val grid = remember(style) { style?.let(::stepGridOf) }
    var openedTrack by remember { mutableStateOf<Int?>(null) }
    val opened = openedTrack
    if (style != null && grid != null && opened != null) {
        BackingTrackSheetHost(
            index = opened,
            grid = grid,
            canRemove = style.tracks.size > 1,
            player = player,
            onStyleChanged = edits::changeStyle,
            onDismiss = { openedTrack = null },
        )
    }
    val grooves = holders.backingGrooves
    val origin by controller.backingDraft.origin.collectAsStateWithLifecycle()
    GrooveSavingHost(grooves = grooves)
    Column(
        // A backing is played along with, both hands on the instrument, as a click is.
        modifier = modifier.fillMaxSize().padding(contentPadding.only(top = true)).then(if (isPlaying) Modifier.keepScreenOn() else Modifier),
    ) {
        BackingTopControls(
            holders = holders,
            isPlaying = isPlaying,
            isClickSounding = isClickSounding,
            clickBeat = clickBeat,
            onPlayStop = { if (isPlaying) player.stop() else player.start(settled) },
            contentPadding = contentPadding.only(start = true, end = true),
        ) {
            BackingViewToggle(
                isTextShown = isTextShown,
                onTextShownChanged = { isShown ->
                    isTextShown = isShown
                    controller.setBackingTextShown(isShown)
                },
            )
        }
        // Switched at once: the field and the page hold nothing in common to carry over, and fading through both only
        // delays the side asked for.
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isTextShown) {
                BackingTextPane(
                    draft = draft,
                    onTyped = edits::type,
                    onUndo = { controller.undoBacking() },
                    onRedo = { controller.redoBacking() },
                    problems = rememberChordProProblems(settled),
                    playhead = rememberTextPlayhead(settled = reading, grid = grid, player = player),
                    contentPadding = contentPadding.only(start = true, end = true, bottom = true),
                )
            } else {
                BackingVisualPage(
                    scrollState = scrollState,
                    sectionDragScroll = sectionDragScroll,
                    grooveName = rememberGrooveName(grooves = grooves, style = style, origin = origin),
                    styleControls = { modifier ->
                        StyleControls(
                            modifier = modifier,
                            style = style,
                            origin = origin,
                            grooves = grooves,
                            timeSignature = reading.timeSignature,
                            player = player,
                            edits = edits,
                        )
                    },
                    grid = grid,
                    reading = reading,
                    player = player,
                    edits = edits,
                    userPreferences = holders.userPreferences,
                    onTrackHeadClicked = { openedTrack = it },
                    contentPadding = contentPadding,
                )
            }
        }
    }
}

/**
 * The Visual side, one page: the groove, the tempo, and the chart, in sight while the loop plays, each headed by its
 * name, scrolling under the pinned controls together.
 */
@Composable
private fun BackingVisualPage(
    scrollState: ScrollState,
    sectionDragScroll: SectionDragScroll,
    grooveName: GrooveName?,
    styleControls: @Composable (Modifier) -> Unit,
    grid: StepGrid?,
    reading: BackingDraftReading,
    player: BackingPlayer,
    edits: BackingEdits,
    userPreferences: StateFlow<UserPreferences?>,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
) = Column(
    modifier = Modifier
        .fillMaxSize()
        .fadingTopEdge(scrollState)
        .onGloballyPositioned { sectionDragScroll.viewport = it.boundsInWindow() }
        .bounceVerticalScroll(scrollState)
        .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp),
) {
    BackingGroovePart(
        grooveName = grooveName,
        styleControls = styleControls,
        grid = grid,
        player = player,
        edits = edits,
        onTrackHeadClicked = onTrackHeadClicked,
        contentPadding = contentPadding.only(start = true, end = true),
    )
    BackingTempoPart(
        bpm = reading.tempo,
        edits = edits,
        contentPadding = contentPadding.only(start = true, end = true),
    )
    BackingChartPart(
        reading = reading,
        sectionDragScroll = sectionDragScroll,
        player = player,
        edits = edits,
        userPreferences = userPreferences,
        contentPadding = contentPadding.only(start = true, end = true),
    )
}

/**
 * The style and time signature pills, at the groove's head, each pick written into the draft; a style
 * picked clears the session's mix, and its breadcrumb names the picker's tab, never the style.
 */
@Composable
private fun StyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    origin: GrooveOrigin?,
    grooves: BackingGrooves,
    timeSignature: TimeSignature,
    player: BackingPlayer,
    edits: BackingEdits,
) = BackingSettingsRow(
    modifier = modifier,
    style = style,
    origin = origin,
    choices = grooves.choices.collectAsStateWithLifecycle().value,
    timeSignature = timeSignature,
    onGroovePicked = { picked, tab ->
        println("Backing style picked: ${tab.name.lowercase()}")
        // The mix was set for the tracks of the style replaced, which the picked one's need not match.
        player.updateTrackMix { BackingTrackMix() }
        edits.pick(picked)
    },
    onNewGroove = rememberNewGroove(grooves),
    onTimeSignatureChanged = { picked, opening ->
        if (picked != timeSignature) {
            println("Backing time signature changed: $picked")
            edits.change(merge = opening) { current -> BackingDraftText.withTimeSignature(current, picked, opening.style) }
        }
    },
)

/**
 * The sheet of the track at [index] of [grid]: its mix is the player's for the session, its instrument and its removal
 * are written into the draft's style. A track removed takes its place in the mix with it, so the tracks after it keep
 * their own. Once Remove is pressed the sheet shows the track and its level as they were until it has slid out, every
 * control inert: [index] then names the next track, whose title and mix the sheet would show, or none, which would take
 * the sheet away at once.
 */
@Composable
private fun BackingTrackSheetHost(
    index: Int,
    grid: StepGrid,
    canRemove: Boolean,
    player: BackingPlayer,
    onStyleChanged: (edit: (BackingStyle, StepGrid) -> BackingStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var removed by remember { mutableStateOf<Pair<StepGridTrack, BackingTrackLevel>?>(null) }
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    val track = removed?.first ?: grid.tracks.getOrNull(index) ?: return
    val level = removed?.second ?: trackMix.of(track.index)
    val isRemoved = removed != null
    BackingTrackSheet(
        title = trackNameOf(track),
        level = level,
        instrument = track.instrument,
        canRemove = isRemoved || canRemove,
        onLevelChanged = onLevelChanged@{ changed ->
            if (isRemoved) return@onLevelChanged
            when {
                changed.isMuted != level.isMuted -> println(if (changed.isMuted) "Backing track muted" else "Backing track unmuted")
                changed.isSoloed != level.isSoloed -> println(if (changed.isSoloed) "Backing track soloed" else "Backing track unsoloed")
            }
            player.updateTrackMix { withTrack(track.index) { changed } }
        },
        onInstrumentPicked = onInstrumentPicked@{ instrument ->
            if (isRemoved) return@onInstrumentPicked
            println("Backing track instrument changed: ${instrument.id}")
            onStyleChanged { current, _ -> current.withTrackInstrument(track.index, instrument) }
        },
        onRemove = onRemove@{
            if (isRemoved) return@onRemove
            removed = track to level
            println("Backing track removed")
            player.updateTrackMix { withoutTrack(track.index) }
            onStyleChanged { current, _ -> current.withTrackRemoved(track.index) }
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

/**
 * The pinned transport: the [viewToggle], then the pill of Undo, Redo, the click, and the menu ([BackingMenu]), and play
 * and stop.
 */
@Composable
private fun BackingTopControls(
    holders: BackingHolders,
    isPlaying: Boolean,
    isClickSounding: Boolean,
    clickBeat: MetronomeIconBeat,
    onPlayStop: () -> Unit,
    contentPadding: PaddingValues,
    viewToggle: @Composable () -> Unit,
) {
    val controller = holders.metronomeController
    val grooves = holders.backingGrooves
    val canUndo by controller.backingDraft.canUndo.collectAsStateWithLifecycle()
    val canRedo by controller.backingDraft.canRedo.collectAsStateWithLifecycle()
    BackingControls(
        modifier = Modifier.padding(top = NEW_ITEM_BUTTON_TOP_INSET),
        isPlaying = isPlaying,
        isClickSounding = isClickSounding,
        clickBeat = clickBeat,
        canUndo = canUndo,
        canRedo = canRedo,
        onUndo = { controller.undoBacking() },
        onRedo = { controller.redoBacking() },
        onClickToggled = controller.backingPlayer::toggleClick,
        onPlayStop = onPlayStop,
        contentPadding = contentPadding,
        menu = {
            BackingMenu(
                onSave = grooves::save,
                onSaveAsNew = grooves::saveAsNew,
                onSaveAsSong = grooves::saveAsSong,
                onNewGroove = rememberNewGroove(grooves),
                onStartOver = grooves::startOver,
                onPreferencesClicked = { holders.dialogHost.showDialog(DialogType.Preferences(PreferencesContext.BACKING, PreferencesPage.BACKING)) },
            )
        },
        viewToggle = viewToggle,
    )
}
