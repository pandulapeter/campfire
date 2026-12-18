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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.chartSongInKeyOf
import com.pandulapeter.campfire.presentation.ui.chart.LocalPartJumps
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.PartJumps
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberChordProProblems
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.rememberSheetMusicHeader
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.playInvitation
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Backing screen and the song editor's Visual pane share: the [session]'s text edited and played. Pinned at
 * the top of the Backing screen, the choice of Visual, one page of two parts, the style (its step grid) over the chart
 * (the key, the tempo, and the sections), or Text, the whole text typed into ([VisualTextToggle]), then a floating pill of Undo, Redo, the
 * click, and the [menu] on the search pill's spot (handed the Text side's editing while Text is shown, for its Find,
 * Find and replace, and Shortcuts entries), and play and stop (on the New button's spot, as the Metronome's). The
 * style and the time signature head the style ([BackingStylePart]), scrolling with the page; Text has no need of them,
 * being the whole text, `{time}` and the style included. Every edit is written into the session's ChordPro text
 * (`BackingDraftText`) and, while it plays, reaches the engine from the next beat, the loop keeping its place.
 *
 * The tempo is the [tempo]'s, given the reading of the text (the Backing screen's alone), beside the chart's key. On a song ([isSong]) the
 * page is Visual alone, headed by its styles (its key being the editor's stepper, its capo, tempo, and time signature the
 * row the song editor pins over the page, [SongValuesRow], so that the page edits none of them a second time)
 * and no [menu] given, its play and stop the editor's floating button at the song's bottom end ([BackingPlayFab]): the editor's bar
 * has its text's history and Save, and the style's own Save to your styles… is the style sheet's and the side panel's. The chart has no key (the editor's
 * stepper is the song's), and the sections keep their order. With the Backing tracks switched off ([isBackingShown] false, a song
 * only) the page is the chart alone, the song edited as it is drawn: no style or tempo, and nothing of the chart's backing.
 * The [chartLead] heads the chart's sections (the song editor's offer of Add backing to every section); the Backing screen has none.
 * A song's styles are edited in their style sheet ([SongStylePart]), or in a wide window's side
 * panel ([SongStylePanel]). A song's page is taken to the part [takeStartPart] names as it opens, asked once per opening.
 */
@Composable
fun BackingWorkbench(
    modifier: Modifier = Modifier,
    session: BackingSession,
    styles: BackingStyles,
    controller: MetronomeController,
    userPreferences: StateFlow<UserPreferences?>,
    scrollState: ScrollState,
    isSong: Boolean,
    isBackingShown: Boolean,
    tempo: (@Composable (reading: BackingDraftReading) -> Unit)?,
    menu: @Composable (textEditing: BackingTextEditing?) -> Unit = {},
    contentPadding: PaddingValues,
    chartLead: @Composable () -> Unit = {},
    takeStartPart: () -> Int? = { null },
) {
    val player = session.player
    val text by session.draft.text.collectAsStateWithLifecycle()
    val settledText by session.draft.settled.collectAsStateWithLifecycle()
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val isClickSounding by player.isClickSounding.collectAsStateWithLifecycle()
    // The song editor sounds no click, so its transport has none.
    val clickBeat = if (isSong) null else rememberClickBeat(controller = controller, isClickSounding = isClickSounding)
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
    val editedStyleName by session.editedStyleName.collectAsStateWithLifecycle()
    val style = reading.styleNamed(editedStyleName)
    val grid = remember(style) { style?.let(::stepGridOf) }
    val textEditing = if (isTextShown) rememberBackingTextEditing(draft) else null
    // Replace… is the groovebox's: a song's chart is the song itself.
    var isChartPickerShown by remember { mutableStateOf(false) }
    val onChartReplace = remember(isSong) { if (isSong) null else ({ isChartPickerShown = true }) }
    // A backing is played along with, both hands on the instrument, as a click is.
    val outer = modifier.fillMaxSize().padding(contentPadding.only(top = true)).then(if (isPlaying) Modifier.keepScreenOn() else Modifier)
    val transport = @Composable { viewToggle: @Composable () -> Unit ->
        BackingTopControls(
            session = session,
            isPlaying = isPlaying,
            isClickSounding = isClickSounding,
            clickBeat = clickBeat,
            contentPadding = contentPadding.only(start = true, end = true),
            menu = { menu(textEditing) },
            viewToggle = viewToggle,
        )
    }
    val visualPage = @Composable { padding: PaddingValues, songHead: (@Composable () -> Unit)? ->
        BackingVisualPage(
            scrollState = scrollState,
            sectionDragScroll = sectionDragScroll,
            session = session,
            styles = styles,
            style = style,
            grid = grid,
            reading = reading,
            player = player,
            edits = edits,
            isSong = isSong,
            isBackingShown = isBackingShown,
            tempo = tempo,
            userPreferences = userPreferences,
            contentPadding = padding,
            chartLead = chartLead,
            songHead = songHead,
            onChartReplace = onChartReplace,
        )
    }
    if (isSong) {
        // One for the song and the side panel, whose note links to the song's parts.
        val jumps = remember(sectionDragScroll) { PartJumps(sectionDragScroll) }
        LaunchedEffect(jumps) { takeStartPart()?.let { jumps.jumpOnceShown(PartJump.Lyrics(it)) } }
        CompositionLocalProvider(LocalPartJumps provides jumps) {
            SongVisualLayout(
                modifier = outer,
                isBackingShown = isBackingShown,
                contentPadding = contentPadding,
                // Without the backing there is no panel, and the page has no head.
                head = { padding, isPanel ->
                    if (isPanel) SongStylePanel(session, styles, reading, edits, padding) else if (isBackingShown) SongStylePart(reading, styles, session, padding)
                },
                page = visualPage,
                // The editor's play and stop is over every pane; the note beside it is about the panel's style alone.
                playNote = { padding -> StyleLoopNote(modifier = Modifier.align(Alignment.BottomEnd), session = session, reading = reading, contentPadding = padding) },
            )
        }
    } else {
        Column(modifier = outer.playInvitation(isStopped = !isPlaying, contentPadding = contentPadding)) {
            if (isBackingShown) transport {
                VisualTextToggle(
                    isTextShown = isTextShown,
                    onTextShownChanged = { isShown ->
                        if (!isShown) edits.nameChordsInStandardNotation()
                        isTextShown = isShown
                        controller.setBackingTextShown(isShown)
                    },
                )
            }
            // Switched at once: the field and the page hold nothing in common to carry over, and fading through both
            // only delays the side asked for.
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (textEditing != null) {
                    BackingTextSide(textEditing, draft, settled, reading, session, edits, preferences, onChartReplace, contentPadding)
                } else {
                    visualPage(contentPadding, null)
                }
            }
        }
    }
    if (isChartPickerShown) ChartPickerHost(styles, style, reading, preferences) { isChartPickerShown = false }
}

/** The Text side: the whole draft typed into ([BackingTextPane]), its problems and the loop's playhead marked in it. */
@Composable
private fun BackingTextSide(
    editing: BackingTextEditing,
    draft: String,
    settled: String,
    reading: BackingDraftReading,
    session: BackingSession,
    edits: BackingEdits,
    preferences: UserPreferences?,
    onChartReplace: (() -> Unit)?,
    contentPadding: PaddingValues,
) = BackingTextPane(
    editing = editing,
    draft = draft,
    onTyped = edits::type,
    onUndo = { session.undo() },
    onRedo = { session.redo() },
    problems = rememberChordProProblems(settled),
    playhead = rememberTextPlayhead(settled = reading, player = session.player),
    userPreferences = preferences,
    sheetMusicHeader = rememberSheetMusicHeader(key = reading.namedKey, time = reading.song.metadata.time),
    onChartReplace = onChartReplace,
    contentPadding = contentPadding.only(start = true, end = true, bottom = true),
)

/**
 * [ChartPickerSheet] over the progressions Campfire ships, moved to the draft's key ([chartSongInKeyOf]), and the
 * library's songs holding a chart, a pick taken into the groovebox's draft.
 */
@Composable
private fun ChartPickerHost(
    styles: BackingStyles,
    style: BackingStyle?,
    reading: BackingDraftReading,
    preferences: UserPreferences?,
    onDismiss: () -> Unit,
) {
    val songs by styles.chartSongs.collectAsStateWithLifecycle()
    val presets by styles.chartPresets.collectAsStateWithLifecycle()
    val key = reading.key
    ChartPickerSheet(
        presets = remember(presets, key) { presets?.map { chartSongInKeyOf(it, key) } },
        songs = songs,
        // In the style's meter, else the draft's.
        timeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: reading.timeSignature,
        notation = (preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation(),
        normalizeForSearch = styles.normalizeForSearch,
        onPicked = styles::takeChart,
        onDismiss = onDismiss,
    )
}

/**
 * The Visual side, one page: the style (the [style] edited, the song's or a section's, and where it came from) and the
 * chart (its key, the [tempo], and its sections), in sight while the loop plays, each headed by its name, scrolling under the pinned controls
 * together; the chart alone where the backing is not shown ([isBackingShown]). A song ([isSong]) is headed by its
 * [songHead] ([SongPageHead], or nothing where a wide window's panel holds it, [SongVisualLayout]) in place of the style
 * part, and has no tempo.
 */
@Composable
private fun BackingVisualPage(
    scrollState: ScrollState,
    sectionDragScroll: SectionDragScroll,
    session: BackingSession,
    styles: BackingStyles,
    style: BackingStyle?,
    grid: StepGrid?,
    reading: BackingDraftReading,
    player: BackingPlayer,
    edits: BackingEdits,
    isSong: Boolean,
    isBackingShown: Boolean,
    tempo: (@Composable (reading: BackingDraftReading) -> Unit)?,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
    chartLead: @Composable () -> Unit,
    songHead: (@Composable () -> Unit)?,
    onChartReplace: (() -> Unit)?,
) = Column(
    modifier = Modifier
        .fillMaxSize()
        .fadingTopEdge(scrollState)
        .onGloballyPositioned { sectionDragScroll.viewport = it.boundsInWindow() }
        .bounceVerticalScroll(scrollState)
        .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp),
) {
    if (songHead != null) {
        songHead()
    } else if (isBackingShown) {
        BackingScreenStyle(
            session = session,
            styles = styles,
            style = style,
            grid = grid,
            reading = reading,
            edits = edits,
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
        styles = styles,
        session = session,
        userPreferences = userPreferences,
        contentPadding = contentPadding.only(start = true, end = true),
        lead = chartLead,
        onReplace = onChartReplace,
        tempo = tempo?.let { { it(reading) } },
    )
}

/** The Backing screen's first part, the style (its step grid), shown only with the backing. */
@Composable
private fun BackingScreenStyle(
    session: BackingSession,
    styles: BackingStyles,
    style: BackingStyle?,
    grid: StepGrid?,
    reading: BackingDraftReading,
    edits: BackingEdits,
    contentPadding: PaddingValues,
) = BackingEditedStyle(
    session = session,
    styles = styles,
    reading = reading,
    style = style,
    grid = grid,
    edits = edits,
    isSongs = false,
    title = stringResource(Res.string.backing_style),
    styleControls = { modifier, origin ->
        BackingStyleControls(
            modifier = modifier,
            style = style,
            reading = reading,
            origin = origin,
            styles = styles,
            session = session,
            edits = edits,
        )
    },
    onNewStyle = null,
    contentPadding = contentPadding.only(start = true, end = true),
)
