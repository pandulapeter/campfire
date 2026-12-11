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

import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.resources.backing_grooves
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_name
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.rename_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveTarget
import com.pandulapeter.campfire.presentation.ui.backing.createSongGroove
import com.pandulapeter.campfire.presentation.ui.backing.isGrooveNameFree
import com.pandulapeter.campfire.presentation.ui.backing.renameSongGroove
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.chart.EditPencil
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveStartSheet
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongGrooveOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.songGrooveTargetOf
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.groove_of_section
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveOpening
import com.pandulapeter.campfire.presentation.ui.songBacking.sectionLabelOf

/**
 * A song's grooves edited in a wide window's side panel on the song editor's Visual pane, in place of the
 * groove sheet: under the Grooves heading the row of the song's grooves the narrow page heads the song with
 * ([SongGroovesRow]), here picking the one the panel edits (the song's at first) and ending in New groove; under it the
 * same groove editor as the sheet's ([BackingEditedGroove]: [GrooveResetControls] with the groove's Rename, Save groove
 * as new… (a library groove kept of it, as Ctrl / Cmd + Shift + S does while the pane is shown), and Remove beside the
 * swing, which parts play it, each a link to the part ([groovePlaysNoteOf]), and the step grid) on the pane's own
 * [session], so that every edit is one undo step of the editor's, heard from the next beat.
 *
 * The groove shown is also the one a part's groove chip opened, or the one a row of its sheet edits, the sheet closing
 * ([LocalSongGrooveOpener]'s `editGroovesInPlace`): no groove sheet opens while the panel is there. A groove made for a
 * section there is made here and asked its name. While the backing plays, the panel shows the groove heard, until the
 * panel is touched, which keeps the one chosen until the backing stops.
 */
@Composable
internal fun SongGroovePanel(
    session: BackingSession,
    grooves: BackingGrooves,
    reading: BackingDraftReading,
    edits: BackingEdits,
    contentPadding: PaddingValues,
) {
    val editedGroove by session.editedGroove.collectAsStateWithLifecycle()
    val style = reading.grooveNamed(editedGroove)
    val grid = remember(style) { style?.let(::stepGridOf) }
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    val subtitle = reading.song.metadata.title.orEmpty()
    var naming by remember { mutableStateOf<GrooveNaming?>(null) }
    var isNewGroovePicked by remember { mutableStateOf(false) }
    var isPinned by remember { mutableStateOf(false) }
    // A new groove started for a section in its grooves' sheet, made once the section's label names it.
    var started by remember { mutableStateOf<SongGrooveOpening?>(null) }
    val currentReading by rememberUpdatedState(reading)
    fun songsOrNull(name: String?) = name.takeUnless { it == currentReading.style?.name }
    fun create(start: GrooveStart, target: SongGrooveTarget, sectionGrooveName: String?) {
        val step = Any()
        session.createSongGroove(start, target, sectionGrooveName, merge = step)?.let { naming = GrooveNaming(it, step) }
    }
    val opener = LocalSongGrooveOpener.current
    DisposableEffect(opener, session) {
        opener?.editGroovesInPlace { opening ->
            isPinned = true
            if (opening.start == null) session.edit(songsOrNull(opening.groove)) else started = opening
        }
        onDispose { opener?.editGroovesInPlace(null) }
    }
    started?.let { opening ->
        val sectionGrooveName = sectionLabelOf(opening.pick)?.let { plainTextResource(Res.string.groove_of_section, it) }
        LaunchedEffect(opening) {
            started = null
            opening.start?.let { create(it, songGrooveTargetOf(opening.pick), sectionGrooveName) }
        }
    }
    FollowHeardGroove(session = session, isPinned = { isPinned }, onUnpinned = { isPinned = false }, songsOrNull = ::songsOrNull)
    naming?.let { named ->
        GrooveNamingSheet(
            session = session,
            reading = reading,
            builtIns = builtIns.orEmpty(),
            naming = named,
            onDismiss = { naming = null },
        )
    }
    if (isNewGroovePicked) {
        GrooveStartSheet(
            grooves = grooves,
            timeSignature = reading.timeSignature,
            subtitle = subtitle,
            onPicked = { choice, tab -> create(GrooveStart.StartingPoint(choice, tab), songTargetOf(reading), sectionGrooveName = null) },
            onBlank = { name -> create(GrooveStart.Blank(name), songTargetOf(reading), sectionGrooveName = null) },
            onDismiss = { isNewGroovePicked = false },
        )
    }
    val labels = rememberDefaultSectionLabels()
    // The page's parts, so that the note names them as the page heads them and links to them.
    val parts = remember(reading, labels) {
        songChartPartsOf(ChordProSongBlocks.blocksOf(reading.text), chordLaneOf(reading), reading.lyricSections, reading.song, labels, emptyList())
    }
    val layoutDirection = LocalLayoutDirection.current
    // Any press in the panel keeps the groove it shows, rather than the next one heard taking its place under the finger.
    Column(modifier = Modifier.pointerInput(Unit) { pinOnPress { isPinned = true } }) {
        BackingPart(title = stringResource(Res.string.backing_grooves), contentPadding = contentPadding) {
            SongGroovesRow(
                modifier = Modifier.padding(bottom = 12.dp),
                reading = reading,
                grooves = grooves,
                session = session,
                selected = GrooveRowSelection(editedGroove),
                startPadding = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                endPadding = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                onPicked = session::edit,
                onNewGroove = { isNewGroovePicked = true },
            )
            GrooveLoopSwitch(
                modifier = Modifier.padding(start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN, bottom = 12.dp),
                session = session,
            )
        }
        val note = groovePlaysNoteOf(reading, style?.name, builtIns, parts)
        // A song on the automatic style has no groove to edit there: it is offered one instead.
        AnimatedContent(targetState = style == null, transitionSpec = { fadeIn() togetherWith fadeOut() }) { isAutomatic ->
            if (isAutomatic) {
                SongAutomaticGroove(
                    reading = reading,
                    note = note,
                    contentPadding = contentPadding,
                    onSongGroovePicked = session::nameSongGroove,
                    onNewGroove = { isNewGroovePicked = true },
                )
            } else {
                SongEditedGroove(
                    session = session,
                    grooves = grooves,
                    reading = reading,
                    style = style,
                    grid = grid,
                    edits = edits,
                    subtitle = subtitle,
                    note = note,
                    contentPadding = contentPadding,
                    onRename = { name -> naming = GrooveNaming(name, step = null) },
                )
            }
        }
    }
}

/** The groove picked in the panel's row ([style]), edited as the groove sheet edits it, its [note] under its head. */
@Composable
private fun SongEditedGroove(
    session: BackingSession,
    grooves: BackingGrooves,
    reading: BackingDraftReading,
    style: BackingStyle?,
    grid: StepGrid?,
    edits: BackingEdits,
    subtitle: String,
    note: HeadNote,
    contentPadding: PaddingValues,
    onRename: (name: String) -> Unit,
) = BackingEditedGroove(
    session = session,
    grooves = grooves,
    reading = reading,
    style = style,
    grid = grid,
    edits = edits,
    isSongs = true,
    // The row above names the groove, picked there.
    title = null,
    styleControls = { modifier, _ ->
        GrooveResetControls(
            modifier = modifier,
            style = style,
            session = session,
            timeSignature = reading.timeSignature,
            grooves = grooves,
            subtitle = subtitle,
            edits = edits,
            actions = style?.name?.let { name ->
                {
                    GrooveActions(
                        onRename = { onRename(name) },
                        onSaveAsNew = { grooves.saveAsNew(from = session) },
                        onRemove = { session.remove(name) },
                    )
                }
            },
        )
    },
    onNewGroove = null,
    contentPadding = contentPadding,
    areChipsShown = false,
    chipsNote = note,
)

/** The name sheet of the groove [naming] names: a groove just made, or one renamed, wherever the song names it. */
@Composable
private fun GrooveNamingSheet(
    session: BackingSession,
    reading: BackingDraftReading,
    builtIns: List<Pair<String, BackingStyle>>,
    naming: GrooveNaming,
    onDismiss: () -> Unit,
) = GrooveNameSheet(
    title = stringResource(Res.string.rename_groove),
    label = stringResource(Res.string.backing_groove_name),
    name = naming.name,
    confirmLabel = stringResource(Res.string.done),
    isNameFree = { isGrooveNameFree(reading, from = naming.name, name = it, builtIns = builtIns) },
    isNameReserved = ChordProBacking::isReservedName,
    onNamed = { name ->
        onDismiss()
        if (name != naming.name) session.renameSongGroove(naming.name, name, builtIns, merge = naming.step)
    },
    onDismiss = onDismiss,
)

/** The groove just made or being renamed, asked its name, and the undo step its rename joins (none for a rename alone). */
private data class GrooveNaming(val name: String, val step: Any?)

/** The song's own new groove: made for no section, in the song's meter, the song's where it plays the automatic style. */
private fun songTargetOf(reading: BackingDraftReading) =
    SongGrooveTarget(environments = emptyList(), sung = null, timeSignature = reading.timeSignature, isAutomatic = reading.style == null)

/**
 * The groove's pencil, renaming it, Save groove as new…, and Remove, taking it out of the song (one undo step, as on its
 * sheet).
 */
@Composable
private fun GrooveActions(onRename: () -> Unit, onSaveAsNew: () -> Unit, onRemove: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    EditPencil(label = stringResource(Res.string.rename_groove), onClick = onRename)
    SaveGrooveAsNewButton(onClick = onSaveAsNew, shortcut = KeyShortcut.SAVE_AS_NEW, iconModifier = Modifier.size(18.dp))
    SheetRemoveButton(onRemove = onRemove, close = {}, iconModifier = Modifier.size(18.dp))
}

/**
 * Shows the groove heard while the backing plays ([BackingSession.edit]), as the loop moves between grooves, until the
 * panel is pinned to one ([isPinned]); the backing stopping unpins it ([onUnpinned]).
 */
@Composable
private fun FollowHeardGroove(session: BackingSession, isPinned: () -> Boolean, onUnpinned: () -> Unit, songsOrNull: (String?) -> String?) {
    val isPlaying by session.player.isPlaying.collectAsStateWithLifecycle()
    val currentIsPinned by rememberUpdatedState(isPinned)
    LaunchedEffect(session, isPlaying) {
        if (!isPlaying) return@LaunchedEffect onUnpinned()
        combine(session.player.heardBeat, session.player.loop) { beat, loop -> beat?.accompanimentBar?.let { loop?.grooveAt(it) } }
            .distinctUntilChanged()
            .collect { heard -> if (heard != null && !currentIsPinned()) session.edit(songsOrNull(heard.name)) }
    }
}

/** Waits for each press, noting it ([onPress]) without taking it from what it presses. */
private suspend fun PointerInputScope.pinOnPress(onPress: () -> Unit) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    onPress()
}
