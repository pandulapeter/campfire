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
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberChordProProblems
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.metronome.rememberMetronomeIconBeat
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Backing screen and the song editor's Visual pane share: the [session]'s text edited and played. Pinned at
 * the top, the choice of Visual, one page of two parts, the groove (its step grid) over the chart (the tempo, the key,
 * and the sections), or Text, the whole text typed into ([BackingViewToggle]), then a floating pill of Undo, Redo, the
 * click, and the [menu] on the search pill's spot, and play and stop (on the New button's spot, as the Metronome's). The
 * style and the time signature head the groove ([BackingGroovePart]), scrolling with the page; Text has no need of them,
 * being the whole text, `{time}` and the style included. Every edit is written into the session's ChordPro text
 * (`BackingDraftText`) and, while it plays, reaches the engine from the next beat, the loop keeping its place.
 *
 * The tempo is the [tempoPart]'s, given the reading of the text. On a song ([isSong]) the page is Visual alone and its
 * pill has no Undo or Redo, the editor's text and history being the song editor's own; the chart has no key (the
 * editor's stepper is the song's), and the sections keep their order. With the Backing tracks switched off ([isBackingShown] false, a song only) the page is
 * the chart alone, the song edited as it is drawn: no transport, no groove or tempo, and nothing of the chart's backing.
 * The [chartLead] heads the chart's sections (the song editor's offer of Chart from chords); the Backing screen has none.
 * Where a [grooveFold] is given (the song editor's) the groove and tempo fold into one row of pills, so the song comes
 * first; the Backing screen gives none, and shows them whole.
 */
@Composable
fun BackingWorkbench(
    modifier: Modifier = Modifier,
    session: BackingSession,
    grooves: BackingGrooves,
    controller: MetronomeController,
    userPreferences: StateFlow<UserPreferences?>,
    scrollState: ScrollState,
    isSong: Boolean,
    isBackingShown: Boolean,
    tempoPart: @Composable (reading: BackingDraftReading, contentPadding: PaddingValues) -> Unit,
    menu: @Composable () -> Unit,
    contentPadding: PaddingValues,
    chartLead: @Composable () -> Unit = {},
    grooveFold: GrooveFold? = null,
) {
    val player = session.player
    val text by session.draft.text.collectAsStateWithLifecycle()
    val settledText by session.draft.settled.collectAsStateWithLifecycle()
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val isClickSounding by player.isClickSounding.collectAsStateWithLifecycle()
    val clickBeat = rememberClickBeat(controller = controller, isClickSounding = isClickSounding)
    val sectionDragScroll = remember(scrollState) { SectionDragScroll(scrollState) }
    val density = LocalDensity.current
    SideEffect { sectionDragScroll.bottomInset = with(density) { contentPadding.calculateBottomPadding().toPx() } }
    // The groovebox's draft is read with the preferences, which the launch screen waits for; a song's text is read as
    // the editor's Visual pane opens, and the pane shows nothing for that moment.
    val draft = text ?: return
    val edits = remember(session) { BackingEdits(session) }
    val preferences by userPreferences.collectAsStateWithLifecycle()
    // Held here as well as written, so that a pick shows at once rather than once the preferences come back.
    var isTextShown by remember { mutableStateOf(!isSong && preferences?.isBackingTextShown == true) }
    // What typing has not settled yet is neither read nor played; the Text side alone shows it.
    val settled = settledText ?: draft
    // After any edit the draft already holds this text's reading, so drawing it parses nothing.
    val reading = remember(session, settled) { session.draft.readingOf(settled) }
    val editedGroove by session.editedGroove.collectAsStateWithLifecycle()
    val style = reading.grooveNamed(editedGroove)
    val grid = remember(style) { style?.let(::stepGridOf) }
    var openedTrack by remember { mutableStateOf<Int?>(null) }
    val opened = openedTrack
    if (style != null && grid != null && opened != null) {
        BackingTrackSheetHost(
            index = opened,
            style = style,
            grid = grid,
            canRemove = style.tracks.size > 1,
            groove = style.name,
            player = player,
            onStyleChanged = { edit -> edits.changeStyle(edit = edit) },
            onDismiss = { openedTrack = null },
        )
    }
    Column(
        // A backing is played along with, both hands on the instrument, as a click is.
        modifier = modifier.fillMaxSize().padding(contentPadding.only(top = true)).then(if (isPlaying) Modifier.keepScreenOn() else Modifier),
    ) {
        if (isBackingShown) BackingTopControls(
            session = session,
            isPlaying = isPlaying,
            isClickSounding = isClickSounding,
            clickBeat = clickBeat,
            contentPadding = contentPadding.only(start = true, end = true),
            isHistoryShown = !isSong,
            menu = menu,
        ) {
            if (!isSong) BackingViewToggle(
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
                    onUndo = { session.undo() },
                    onRedo = { session.redo() },
                    problems = rememberChordProProblems(settled),
                    playhead = rememberTextPlayhead(settled = reading, player = player),
                    contentPadding = contentPadding.only(start = true, end = true, bottom = true),
                )
            } else {
                BackingVisualPage(
                    scrollState = scrollState,
                    sectionDragScroll = sectionDragScroll,
                    session = session,
                    grooves = grooves,
                    style = style,
                    grid = grid,
                    reading = reading,
                    player = player,
                    edits = edits,
                    isSong = isSong,
                    isBackingShown = isBackingShown,
                    tempoPart = tempoPart,
                    userPreferences = userPreferences,
                    onTrackHeadClicked = { openedTrack = it },
                    contentPadding = contentPadding,
                    chartLead = chartLead,
                    grooveFold = grooveFold,
                )
            }
        }
    }
}

/**
 * The Visual side, one page: the groove (the [style] edited, the song's or a section's, and where it came from), the
 * tempo, and the chart, in sight while the loop plays, each headed by its name, scrolling under the pinned controls
 * together; the chart alone where the backing is not shown ([isBackingShown]). With a [grooveFold] the groove and tempo
 * are under its row ([GrooveFoldRow]), shown only while it is unfolded.
 */
@Composable
private fun BackingVisualPage(
    scrollState: ScrollState,
    sectionDragScroll: SectionDragScroll,
    session: BackingSession,
    grooves: BackingGrooves,
    style: BackingStyle?,
    grid: StepGrid?,
    reading: BackingDraftReading,
    player: BackingPlayer,
    edits: BackingEdits,
    isSong: Boolean,
    isBackingShown: Boolean,
    tempoPart: @Composable (reading: BackingDraftReading, contentPadding: PaddingValues) -> Unit,
    userPreferences: StateFlow<UserPreferences?>,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
    chartLead: @Composable () -> Unit,
    grooveFold: GrooveFold?,
) = Column(
    modifier = Modifier
        .fillMaxSize()
        .fadingTopEdge(scrollState)
        .onGloballyPositioned { sectionDragScroll.viewport = it.boundsInWindow() }
        .bounceVerticalScroll(scrollState)
        .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp),
) {
    if (isBackingShown && grooveFold != null) GrooveFoldRow(
        isFolded = grooveFold.isFolded,
        grooveName = style?.name,
        timeSignature = reading.timeSignature.toString(),
        bpm = reading.tempo,
        onFoldChanged = grooveFold::fold,
        contentPadding = contentPadding,
    )
    if (isBackingShown && grooveFold?.isFolded != true) {
        BackingGrooveAndTempo(
            session = session,
            grooves = grooves,
            style = style,
            grid = grid,
            reading = reading,
            player = player,
            edits = edits,
            tempoPart = tempoPart,
            onTrackHeadClicked = onTrackHeadClicked,
            contentPadding = contentPadding,
        )
    }
    BackingChartPart(
        reading = reading,
        sectionDragScroll = sectionDragScroll,
        player = player,
        edits = edits,
        isSong = isSong,
        isBackingShown = isBackingShown,
        grooves = grooves,
        session = session,
        userPreferences = userPreferences,
        contentPadding = contentPadding.only(start = true, end = true),
        lead = chartLead,
    )
}

/** The page's first two parts, the groove (its step grid) and the tempo, shown only with the backing. */
@Composable
private fun BackingGrooveAndTempo(
    session: BackingSession,
    grooves: BackingGrooves,
    style: BackingStyle?,
    grid: StepGrid?,
    reading: BackingDraftReading,
    player: BackingPlayer,
    edits: BackingEdits,
    tempoPart: @Composable (reading: BackingDraftReading, contentPadding: PaddingValues) -> Unit,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val songOrigin by session.draft.origin.collectAsStateWithLifecycle()
    val grooveOrigins by session.draft.grooveOrigins.collectAsStateWithLifecycle()
    val origin = if (style == null || style.name == reading.style?.name) songOrigin else grooveOrigins[style.name]
    BackingGroovePart(
        grooveName = rememberGrooveName(grooves = grooves, style = style, origin = origin),
        grooveChips = { startPadding, endPadding ->
            BackingGrooveChips(
                reading = reading,
                edited = style,
                songOrigin = songOrigin,
                grooveOrigins = grooveOrigins,
                grooves = grooves,
                session = session,
                startPadding = startPadding,
                endPadding = endPadding,
            )
        },
        styleControls = { modifier ->
            StyleControls(
                modifier = modifier,
                style = style,
                allGrooves = reading.grooves.filter { it.fits(reading.timeSignature) },
                origin = origin,
                grooves = grooves,
                timeSignature = reading.timeSignature,
                session = session,
                edits = edits,
            )
        },
        grid = grid,
        player = player,
        edits = edits,
        onTrackHeadClicked = onTrackHeadClicked,
        contentPadding = contentPadding.only(start = true, end = true),
    )
    tempoPart(reading, contentPadding.only(start = true, end = true))
}

/**
 * The style and time signature pills, at the groove's head, each pick written into the session's text: a style picked
 * replaces the groove edited ([BackingSession.pick]), and a time signature refits every groove of the text in the song's
 * meter ([allGrooves]), a section in a meter of its own keeping its grooves.
 */
@Composable
private fun StyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    allGrooves: List<BackingStyle>,
    origin: GrooveOrigin?,
    grooves: BackingGrooves,
    timeSignature: TimeSignature,
    session: BackingSession,
    edits: BackingEdits,
) = BackingSettingsRow(
    modifier = modifier,
    style = style,
    grooves = allGrooves,
    origin = origin,
    choices = grooves.choices.collectAsStateWithLifecycle().value,
    timeSignature = timeSignature,
    // A section in a meter of its own plays grooves of that meter, so its groove is replaced by one of them.
    grooveTimeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
    normalizeForSearch = grooves.normalizeForSearch,
    onGroovePicked = session::pick,
    onNewGroove = rememberNewGroove(session),
    onTimeSignatureChanged = { picked, opening ->
        if (picked != timeSignature) {
            println("Backing time signature changed: $picked")
            edits.change(merge = opening) { current -> BackingDraftText.withTimeSignature(current, picked, opening.styles) }
        }
    },
    onSwingChanged = { swing ->
        println("Backing swing set: $swing")
        // A run of steps is one undo step, as the tempo's is.
        edits.changeStyle(merge = SwingSteps) { current, _ -> current.copy(swing = swing) }
    },
)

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
 * The pinned transport: the [viewToggle], then the pill of Undo and Redo (where [isHistoryShown]), the click, and the
 * [menu], and play and stop.
 */
@Composable
private fun BackingTopControls(
    session: BackingSession,
    isPlaying: Boolean,
    isClickSounding: Boolean,
    clickBeat: MetronomeIconBeat,
    contentPadding: PaddingValues,
    isHistoryShown: Boolean,
    menu: @Composable () -> Unit,
    viewToggle: @Composable () -> Unit,
) {
    val canUndo by session.draft.canUndo.collectAsStateWithLifecycle()
    val canRedo by session.draft.canRedo.collectAsStateWithLifecycle()
    val heardBeat = session.player.heardBeat.collectAsStateWithLifecycle()
    // Derived, so that a beat recomposes the controls only while it changes what the play button shows (the count-in).
    val playState by remember(isPlaying) { derivedStateOf { backingPlayStateOf(isPlaying, heardBeat.value) } }
    BackingControls(
        modifier = Modifier.padding(top = NEW_ITEM_BUTTON_TOP_INSET),
        playState = playState,
        isClickSounding = isClickSounding,
        clickBeat = clickBeat,
        canUndo = canUndo,
        canRedo = canRedo,
        onUndo = if (isHistoryShown) ({ session.undo() }) else null,
        onRedo = { session.redo() },
        onClickToggled = session.player::toggleClick,
        onPlayStop = session::toggle,
        contentPadding = contentPadding,
        menu = menu,
        viewToggle = viewToggle,
    )
}
