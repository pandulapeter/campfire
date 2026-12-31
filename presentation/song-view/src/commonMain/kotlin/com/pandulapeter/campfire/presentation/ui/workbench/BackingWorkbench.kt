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

import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.backing_discard_chart_text
import com.pandulapeter.campfire.presentation.resources.backing_discard_changes_title
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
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
import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.fadingUnderTopOverlay
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.songView.model.LayoutBudget
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * What the Backing screen and the song editor's Visual pane share: the [session]'s text edited and played. The Backing
 * screen is one page of two parts, the style (its step grid) over the chart (the key, the tempo, and the sections),
 * under a pinned floating pill of Undo, Redo, the click, and the [menu] on the search pill's spot, and play and stop (on
 * the New button's spot, as the Metronome's). The style and the time signature head the style ([BackingStylePart]),
 * scrolling with the page, under the parts' titles, which are pinned as a list's section headers are ([PinnedPartTitles]). Every edit is written into the session's ChordPro text (`BackingDraftText`) and, while it
 * plays, reaches the engine from the next beat, the loop keeping its place.
 *
 * The tempo is the [tempo]'s, given the reading of the text (the Backing screen's alone), beside the chart's key. On a song ([isSong]) the
 * page is Visual alone, headed by its styles (its key being the editor's stepper, its capo, tempo, and time signature the
 * row the song editor pins over the page, [SongValuesRow], so that the page edits none of them a second time)
 * and no [menu] given, its play and stop the editor's floating button at the song's bottom end ([BackingPlayFab]): the editor's bar
 * has its text's history and Save, and the style's own Save to your styles… is the style sheet's and the side panel's. The chart has no key (the editor's
 * stepper is the song's), and the sections keep their order. With the Backing tracks switched off ([isBackingShown] false, a song
 * only) the page is the chart alone, the song edited as it is drawn: no style or tempo, and nothing of the chart's backing.
 * The [pageLead] starts the page, over its styles and its chart (the song editor's title and artist), and scrolls with it.
 * The [chartLead] heads the chart's sections (the song editor's offer of Add backing to every section, the Backing screen's
 * note that its draft is no song's), and the [chartTail] ends the chart, for what comes while the song is edited and
 * may push nothing of it away.
 * A song's styles are edited in their style sheet ([SongStylePart]), or in a wide window's side
 * panel ([SongStylePanel]), which a song opened with no backing ([hasBacking] false) has in a still wider one alone. A song's page is taken to the part [takeStartPart] names as it opens, asked once per opening.
 * Read only mode, where [onLockClicked] is given (the Backing screen's), locks the draft: it is played, mixed, and given
 * another style or chart to play, and nothing of it is edited.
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
    menu: @Composable () -> Unit = {},
    contentPadding: PaddingValues,
    pageLead: @Composable (contentPadding: PaddingValues) -> Unit = {},
    chartLead: @Composable () -> Unit = {},
    chartTail: @Composable () -> Unit = {},
    hasBacking: Boolean = true,
    takeStartPart: () -> Int? = { null },
    onLockClicked: (() -> Unit)? = null,
) {
    val player = session.player
    val text by session.draft.text.collectAsStateWithLifecycle()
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
    // After any edit the draft already holds this text's reading, so drawing it parses nothing.
    val reading = remember(session, draft) { session.draft.readingOf(draft) }
    if (isSong && !remember(reading) { LayoutBudget.fits(reading.song) }) return SongTooLongNotice(modifier = modifier, contentPadding = contentPadding)
    val editedStyleName by session.editedStyleName.collectAsStateWithLifecycle()
    val style = reading.styleNamed(editedStyleName)
    val grid = remember(style) { style?.let(::stepGridOf) }
    // Replace… is the groovebox's: a song's chart is the song itself.
    var isChartPickerShown by remember { mutableStateOf(false) }
    val onChartReplace = remember(isSong) { if (isSong) null else ({ isChartPickerShown = true }) }
    val transportReach = remember(isSong) { if (isSong) null else TransportReach() }
    val pinnedTitles = remember(transportReach, scrollState, density) {
        transportReach?.let { PinnedPartTitles(scrollState = scrollState, reach = it, fadeHeight = with(density) { EDGE_FADE_SIZE.roundToPx() }) }
    }
    // A backing is played along with, both hands on the instrument, as a click is.
    val outer = modifier.fillMaxSize().padding(contentPadding.only(top = true)).then(if (isPlaying) Modifier.keepScreenOn() else Modifier)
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
            pageLead = pageLead,
            chartLead = chartLead,
            chartTail = chartTail,
            songHead = songHead,
            onChartReplace = onChartReplace,
            pinnedTitles = pinnedTitles,
            isLocked = onLockClicked != null,
        )
    }
    // On a song one for the song and the side panel, whose note links to the song's parts; on the Backing screen what
    // flashes a section its sheet changed.
    val jumps = remember(sectionDragScroll) { PartJumps(sectionDragScroll) }
    if (isSong) {
        LaunchedEffect(jumps) { takeStartPart()?.let { jumps.jumpOnceShown(PartJump.Lyrics(it)) } }
        CompositionLocalProvider(LocalPartJumps provides jumps) {
            SongVisualLayout(
                modifier = outer,
                isBackingShown = isBackingShown,
                hasBacking = hasBacking,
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
        CompositionLocalProvider(LocalPartJumps provides jumps) {
            BackingScreenLayout(
                modifier = outer,
                transport = {
                    if (isBackingShown) {
                        BackingTopControls(
                            session = session,
                            isPlaying = isPlaying,
                            isClickSounding = isClickSounding,
                            clickBeat = clickBeat,
                            contentPadding = contentPadding.only(start = true, end = true),
                            menu = menu,
                            onLockClicked = onLockClicked,
                            reach = transportReach,
                        )
                    }
                },
                page = { visualPage(contentPadding, null) },
                titles = { if (isBackingShown && pinnedTitles != null) PinnedPartTitlesOverlay(titles = pinnedTitles, contentPadding = contentPadding) },
            )
        }
    }
    ChartPickerHost(isShown = isChartPickerShown, isLocked = onLockClicked != null, styles, style, reading, preferences) { isChartPickerShown = false }
}

@Composable
private fun ChartPickerHost(
    isShown: Boolean,
    isLocked: Boolean,
    styles: BackingStyles,
    style: BackingStyle?,
    reading: BackingDraftReading,
    preferences: UserPreferences?,
    onDismiss: () -> Unit,
) {
    // The chart picked over one changed by hand, held until the loss is confirmed: only in read only mode, which hides Undo.
    var pendingTake by remember { mutableStateOf<(() -> Unit)?>(null) }
    pendingTake?.let { take ->
        ConfirmationDialog(
            title = stringResource(Res.string.backing_discard_changes_title),
            text = stringResource(Res.string.backing_discard_chart_text),
            confirmLabel = stringResource(Res.string.song_editor_discard),
            onDismiss = { pendingTake = null },
            onConfirm = {
                pendingTake = null
                println("Backing chart changes discarded")
                take()
            },
        )
    }
    if (!isShown) return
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
        onPicked = { song, sections, isProgression ->
            val take = { styles.takeChart(song, sections, isProgression) }
            if (isLocked && styles.isChartEdited()) pendingTake = take else take()
        },
        onDismiss = onDismiss,
    )
}

/**
 * The Visual side, one page: the style (the [style] edited, the song's or a section's, and where it came from) and the
 * chart (its key, the [tempo], and its sections), in sight while the loop plays, each headed by its name, scrolling under the pinned controls
 * together, after the [pageLead], and on the Backing screen under its [pinnedTitles]; the chart alone where the backing is not shown ([isBackingShown]). A song ([isSong]) is headed by its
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
    pageLead: @Composable (contentPadding: PaddingValues) -> Unit,
    chartLead: @Composable () -> Unit,
    chartTail: @Composable () -> Unit,
    songHead: (@Composable () -> Unit)?,
    onChartReplace: (() -> Unit)?,
    pinnedTitles: PinnedPartTitles?,
    isLocked: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // The Backing screen's page runs on under its transport and its pinned titles, which have nothing behind them:
            // what is scrolled up is gone under them, masked rather than painted over, which would paint over the play
            // button's halo behind the page too.
            .then(
                if (pinnedTitles == null) {
                    Modifier.fadingTopEdge(scrollState)
                } else {
                    Modifier.fadingUnderTopOverlay(scrolledFromTop = { scrollState.value }, overlayHeight = { pinnedTitles.placement.hiddenHeight })
                },
            )
            // A section is held below the Backing screen's transport and the chart's title pinned on or under its line.
            .onGloballyPositioned {
                val underTitle = pinnedTitles?.chart?.pinnedBottom ?: 0
                sectionDragScroll.viewport = it.boundsInWindow().let { bounds -> bounds.copy(top = bounds.top + underTitle) }
            }
            // The edge the parts' pinned titles are placed by, before the scroll so that it is the page's, not its content's.
            .then(if (pinnedTitles == null) Modifier else Modifier.onPlaced { pinnedTitles.viewport = it })
            .bounceVerticalScroll(scrollState)
            .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp),
    ) {
        pageLead(contentPadding.only(start = true, end = true))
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
                pinnedTitle = pinnedTitles?.style,
                isLocked = isLocked,
            )
        }
        BackingChartPart(
            // The chart's title starts its part, so where the part is in the page is where the title is.
            modifier = if (pinnedTitles == null) Modifier else Modifier.onPlaced { pinnedTitles.chartTop = it.positionInParent().y.roundToInt() },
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
            tail = chartTail,
            onReplace = onChartReplace,
            tempo = tempo?.let { { it(reading) } },
            pinnedTitle = pinnedTitles?.chart,
            isLocked = isLocked,
        )
    }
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
    pinnedTitle: PinnedPartTitleState?,
    isLocked: Boolean,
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
            isLocked = isLocked,
        )
    },
    onNewStyle = null,
    contentPadding = contentPadding.only(start = true, end = true),
    pinnedTitle = pinnedTitle,
    isLocked = isLocked,
)

/**
 * The Backing screen: its [page] under its pinned [transport], which stands on the page's first line rather than above
 * it, so that a part's title takes the room beside it. The transport is measured first, since the titles are laid out
 * by the reach it records ([TransportReach]), and placed last, so that it is drawn over the page and takes the presses
 * there; the pinned [titles] are measured after the page, whose own titles write what they are placed by, and drawn
 * between the two.
 */
@Composable
private fun BackingScreenLayout(
    modifier: Modifier,
    transport: @Composable () -> Unit,
    page: @Composable () -> Unit,
    titles: @Composable () -> Unit,
) = Layout(
    modifier = modifier,
    contents = listOf(transport, page, titles),
) { (transportMeasurables, pageMeasurables, titleMeasurables), constraints ->
    val transportPlaceables = transportMeasurables.map { it.measure(constraints.copy(minHeight = 0)) }
    val pagePlaceables = pageMeasurables.map { it.measure(constraints) }
    val titlePlaceables = titleMeasurables.map { it.measure(constraints.copy(minHeight = 0)) }
    layout(constraints.maxWidth, constraints.maxHeight) {
        pagePlaceables.forEach { it.placeRelative(0, 0) }
        titlePlaceables.forEach { it.placeRelative(0, 0) }
        transportPlaceables.forEach { it.placeRelative(0, 0) }
    }
}
