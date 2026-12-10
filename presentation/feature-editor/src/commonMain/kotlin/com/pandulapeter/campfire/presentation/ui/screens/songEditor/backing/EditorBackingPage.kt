/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongGrooveOpener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chart_from_chords
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_suggestion
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.chart.SuggestionRow
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.fieldLineOf
import com.pandulapeter.campfire.presentation.ui.visual.LocalEditOnText
import com.pandulapeter.campfire.presentation.ui.visual.LocalTypingEndFocus
import com.pandulapeter.campfire.presentation.ui.workbench.BackingEdits
import com.pandulapeter.campfire.presentation.ui.workbench.BackingMenu
import com.pandulapeter.campfire.presentation.ui.workbench.BackingTempoPart
import com.pandulapeter.campfire.presentation.ui.workbench.BackingWorkbench
import com.pandulapeter.campfire.presentation.ui.workbench.ChartFromChordsSheet
import com.pandulapeter.campfire.presentation.ui.workbench.GrooveSavingHost
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * The editor's Visual pane: the Backing screen's Visual page (the groove, the tempo, and the chart, `ui/workbench`)
 * on the field's [text], every edit written into the field as one step of its history ([EditorBackingField]) and handed
 * to the player from the next beat, and whatever else the field comes to hold (an undo from the bar) followed. Its menu
 * holds Save as new… (the groove edited kept as a library groove) and the Preferences; the song itself is
 * saved by the editor's Save. Its keys (M, Ctrl / Cmd + Shift + S) reach it through the controller while it is shown,
 * and the backing stops as it is left. A line typed into hands the focus back to the editor's
 * ([EditorBacking.typingEndFocus]) as its typing ends, so the editor's keys are heard again. What the song holds that
 * the pane cannot edit offers Edit on Text ([onEditOnText], a line of the field's text, [fieldLineOf] the draft's).
 *
 * With the Backing tracks switched off ([isBackingShown] false) the pane is the song alone: no transport, groove, tempo,
 * or menu, nothing of the chart's backing, no Chart from chords offered, and no keys handed to the controller, so
 * nothing can play; the song's own sections, chords, and lines are edited as ever.
 */
@Composable
internal fun EditorBackingPage(
    modifier: Modifier = Modifier,
    backing: EditorBacking,
    text: State<String>,
    grooves: BackingGrooves,
    controller: MetronomeController,
    userPreferences: StateFlow<UserPreferences?>,
    dialogHost: DialogHost,
    contentPadding: PaddingValues,
    isBackingShown: Boolean,
    onEditOnText: (line: Int) -> Unit,
) {
    val session = backing.session
    // Followed while composing, not after, so that the page's first frame draws what was typed on the Text page.
    remember(backing) { backing.follow(text.value) }
    LaunchedEffect(backing) {
        snapshotFlow { text.value }.collect(backing::follow)
    }
    if (isBackingShown) BackingHosts(backing = backing, grooves = grooves, controller = controller, userPreferences = userPreferences)
    val edits = remember(session) { BackingEdits(session) }
    val editOnText = remember(session, text, onEditOnText) {
        { line: Int -> onEditOnText(fieldLineOf(draft = session.draft.current.orEmpty(), field = text.value, line = line)) }
    }
    CompositionLocalProvider(
        LocalTypingEndFocus provides backing.typingEndFocus,
        LocalEditOnText provides editOnText,
        LocalSongGrooveOpener provides backing.takeIf { isBackingShown },
    ) {
        BackingWorkbench(
            modifier = modifier,
            session = session,
            grooves = grooves,
            controller = controller,
            userPreferences = userPreferences,
            scrollState = backing.scrollState,
            isSong = true,
            isBackingShown = isBackingShown,
            tempoPart = { reading, padding ->
                BackingTempoPart(
                    bpm = reading.tempo,
                    timeSignature = reading.timeSignature,
                    isDefault = true,
                    onBpmChanged = { bpm ->
                        if (!backing.field.continues(TEMPO_EDIT)) println("Backing tempo set")
                        edits.change(merge = TEMPO_EDIT) { BackingDraftText.withTempo(it, MetronomePattern.coerceBpm(bpm)) }
                    },
                    onReset = null,
                    contentPadding = padding,
                )
            },
            menu = {
                BackingMenu(
                    onSave = null,
                    isSaveEnabled = false,
                    onSaveAsNew = { grooves.saveAsNew(from = session) },
                    onSaveAsSong = null,
                    onNewGroove = null,
                    onStartOver = null,
                    onPreferencesClicked = { dialogHost.showDialog(DialogType.Preferences(PreferencesContext.BACKING, PreferencesPage.BACKING)) },
                )
            },
            contentPadding = contentPadding,
            chartLead = { if (isBackingShown) ChartFromChordsOffer(backing = backing) },
        )
    }
}

/**
 * What only the backing needs: the controller's keys, the player stopped as the pane is left, Save as new's sheet, the
 * sheets of the song's grooves ([EditorGrooveSheets]), and Chart from chords' sheet, which writes a backing grid, while the offer's button has it open.
 */
@Composable
private fun BackingHosts(
    backing: EditorBacking,
    grooves: BackingGrooves,
    controller: MetronomeController,
    userPreferences: StateFlow<UserPreferences?>,
) {
    val session = backing.session
    DisposableEffect(session) {
        controller.editorBackingSession = session
        onDispose {
            if (controller.editorBackingSession == session) controller.editorBackingSession = null
            if (session.player.isPlaying.value) session.player.stop()
        }
    }
    GrooveSavingHost(grooves = grooves)
    EditorGrooveSheets(backing = backing)
    ChartFromChordsHost(backing = backing, userPreferences = userPreferences)
}

/**
 * Chart from chords offered at the head of the chart, never opened by itself: a line saying a chart can be made of the
 * song's chords and a button opening the sheet, while the song has chords and no grid ([chartFromChordsSectionsOf],
 * read from the settled draft). It goes once the song has a grid. The editor opened to make one (the Tempo sheet's offer,
 * the player's own request) opens the sheet once the draft has its first text, where that text has anything to chart.
 */
@Composable
private fun ChartFromChordsOffer(
    backing: EditorBacking,
) {
    val draft = backing.session.draft
    val text by draft.text.collectAsStateWithLifecycle()
    val settled by draft.settled.collectAsStateWithLifecycle()
    val read = settled ?: text
    val sections = remember(read) { read?.let { chartFromChordsSectionsOf(draft.readingOf(it)) } }
    LaunchedEffect(backing) {
        // Null while the draft is still loading, which says nothing yet about the song's chords.
        val opened = draft.text.filterNotNull().first()
        if (!backing.takeChartFromChordsRequest()) return@LaunchedEffect
        val asked = chartFromChordsSectionsOf(draft.readingOf(opened))
        if (asked == null) {
            println("Chart from chords not opened from song details: nothing to chart")
        } else {
            println("Chart from chords opened from song details")
            backing.openChartFromChords(asked)
        }
    }
    AnimatedVisibility(
        visible = sections != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        LaunchedEffect(Unit) { backing.noteChartFromChordsOffered() }
        SuggestionRow(
            text = stringResource(Res.string.chart_from_chords_suggestion),
            action = stringResource(Res.string.chart_from_chords),
            onAction = { sections?.let(backing::openChartFromChords) },
        )
    }
}

/** Chart from chords over the Visual pane of a song with chords but no grid, while it waits on an answer. */
@Composable
private fun ChartFromChordsHost(
    backing: EditorBacking,
    userPreferences: StateFlow<UserPreferences?>,
) {
    val preferences = userPreferences.collectAsStateWithLifecycle().value
    val sections = backing.chartFromChords ?: return
    val draft = backing.session.draft
    // The song has no grid yet, so its chords are counted in the header's meter, which no line of the sheet changes.
    val timeSignature = remember(sections) { draft.text.value?.let { draft.readingOf(it).timeSignature } ?: TimeSignature.COMMON_TIME }
    ChartFromChordsSheet(
        sections = sections,
        notation = (preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation(),
        timeSignature = timeSignature,
        onCreate = backing::createChart,
        onDismiss = backing::skipChart,
    )
}

/** What the tempo's steps, taps, drags, and typed values merge by, so that a run of them is undone as one. */
private const val TEMPO_EDIT = "tempo"
