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
import com.pandulapeter.campfire.presentation.resources.backing_styles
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
import com.pandulapeter.campfire.presentation.resources.backing_style_name
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.name_style
import com.pandulapeter.campfire.presentation.resources.rename_style
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.NewStyleNames
import com.pandulapeter.campfire.presentation.ui.backing.StyleStart
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleTarget
import com.pandulapeter.campfire.presentation.ui.backing.createSongStyle
import com.pandulapeter.campfire.presentation.ui.backing.duplicateSongStyle
import com.pandulapeter.campfire.presentation.ui.backing.isStyleNameFree
import com.pandulapeter.campfire.presentation.ui.backing.renameSongStyle
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.chart.EditPencil
import com.pandulapeter.campfire.presentation.ui.components.menu.ACTION_BUTTON_OVERLAP
import com.pandulapeter.campfire.presentation.ui.components.menu.overlappingAction
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.stylePicker.StyleStartSheet
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongStyleOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.songStyleTargetOf
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleOpening
import com.pandulapeter.campfire.presentation.ui.songBacking.newStyleNamesOf
import com.pandulapeter.campfire.presentation.ui.songBacking.sectionLabelOf

/**
 * A song's styles edited in a wide window's side panel on the song editor's Visual pane, in place of the
 * style sheet: under the Styles heading the row of the song's styles the narrow page heads the song with
 * ([SongStylesRow]), here picking the one the panel edits (the song's at first) and ending in New style; under it the
 * same style editor as the sheet's ([BackingEditedStyle]: [StyleStartControls] with the style's Rename, Save style
 * as new… (a library style kept of it, as Ctrl / Cmd + Shift + S does while the pane is shown), and Remove beside the
 * swing, which parts play it, each a link to the part ([stylePlaysNoteOf]), and the step grid) on the pane's own
 * [session], so that every edit is one undo step of the editor's, heard from the next beat.
 *
 * The style shown is also the one a part's style chip opened, or the one a row of its sheet edits, the sheet closing
 * ([LocalSongStyleOpener]'s `editStylesInPlace`): no style sheet opens while the panel is there. A style made for a
 * section there is made here and asked its name. While the backing plays, the panel shows the style heard, until the
 * panel is touched, which keeps the one chosen until the backing stops.
 */
@Composable
internal fun SongStylePanel(
    session: BackingSession,
    styles: BackingStyles,
    reading: BackingDraftReading,
    edits: BackingEdits,
    contentPadding: PaddingValues,
) {
    val editedStyleName by session.editedStyleName.collectAsStateWithLifecycle()
    val style = reading.styleNamed(editedStyleName)
    val grid = remember(style) { style?.let(::stepGridOf) }
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    val subtitle = reading.song.metadata.title.orEmpty()
    var naming by remember { mutableStateOf<StyleNaming?>(null) }
    var isNewStylePicked by remember { mutableStateOf(false) }
    var isPinned by remember { mutableStateOf(false) }
    // A new style started for a section in its styles' sheet, made once the section's label names it.
    var started by remember { mutableStateOf<SongStyleOpening?>(null) }
    val currentReading by rememberUpdatedState(reading)
    fun songsOrNull(name: String?) = name.takeUnless { it == currentReading.style?.name }
    fun create(start: StyleStart, target: SongStyleTarget, names: NewStyleNames) {
        val step = Any()
        session.createSongStyle(start, target, names, merge = step)?.let { naming = StyleNaming(it, step) }
    }
    val opener = LocalSongStyleOpener.current
    DisposableEffect(opener, session) {
        opener?.editStylesInPlace { opening ->
            isPinned = true
            if (opening.start == null) session.edit(songsOrNull(opening.styleName)) else started = opening
        }
        onDispose { opener?.editStylesInPlace(null) }
    }
    started?.let { opening ->
        val sectionNames = newStyleNamesOf(sectionLabelOf(opening.pick))
        LaunchedEffect(opening) {
            started = null
            opening.start?.let { create(it, songStyleTargetOf(opening.pick), sectionNames) }
        }
    }
    FollowHeardStyle(session = session, isPinned = { isPinned }, onUnpinned = { isPinned = false }, songsOrNull = ::songsOrNull)
    naming?.let { named ->
        StyleNamingSheet(
            session = session,
            reading = reading,
            builtIns = builtIns.orEmpty(),
            naming = named,
            onDismiss = { naming = null },
        )
    }
    if (isNewStylePicked) {
        val names = newStyleNamesOf(sectionLabel = null)
        StyleStartSheet(
            styles = styles,
            timeSignature = reading.timeSignature,
            subtitle = subtitle,
            onPicked = { choice, tab -> create(StyleStart.StartingPoint(choice, tab), songTargetOf(reading), names) },
            onBlank = { create(StyleStart.Blank, songTargetOf(reading), names) },
            onDismiss = { isNewStylePicked = false },
        )
    }
    val layoutDirection = LocalLayoutDirection.current
    // Any press in the panel keeps the style it shows, rather than the next one heard taking its place under the finger.
    Column(modifier = Modifier.pointerInput(Unit) { pinOnPress { isPinned = true } }) {
        BackingPart(title = stringResource(Res.string.backing_styles), contentPadding = contentPadding) {
            SongStylesRow(
                modifier = Modifier.padding(bottom = 12.dp),
                reading = reading,
                styles = styles,
                session = session,
                selected = StyleRowSelection(editedStyleName),
                startPadding = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                endPadding = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                onPicked = session::edit,
                onNewStyle = { isNewStylePicked = true },
            )
            StylePlayButton(
                modifier = Modifier.padding(start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN, bottom = 12.dp),
                session = session,
            )
        }
        val note = stylePlaysNoteOf(reading, style?.name, builtIns, session)
        // A song on the automatic style has no style to edit there: it is offered one instead.
        AnimatedContent(targetState = style == null, transitionSpec = { fadeIn() togetherWith fadeOut() }) { isAutomatic ->
            if (isAutomatic) {
                SongAutomaticStyle(
                    reading = reading,
                    note = note,
                    contentPadding = contentPadding,
                    onSongStylePicked = session::nameSongStyle,
                    onNewStyle = { isNewStylePicked = true },
                )
            } else {
                SongEditedStyle(
                    session = session,
                    styles = styles,
                    reading = reading,
                    style = style,
                    grid = grid,
                    edits = edits,
                    subtitle = subtitle,
                    note = note,
                    contentPadding = contentPadding,
                    onRename = { name -> naming = StyleNaming(name, step = null) },
                    onDuplicate = { name ->
                        val step = Any()
                        session.duplicateSongStyle(name, merge = step)?.let { naming = StyleNaming(it, step) }
                    },
                )
            }
        }
    }
}

/** The style picked in the panel's row ([style]), edited as the style sheet edits it, its [note] under its head. */
@Composable
private fun SongEditedStyle(
    session: BackingSession,
    styles: BackingStyles,
    reading: BackingDraftReading,
    style: BackingStyle?,
    grid: StepGrid?,
    edits: BackingEdits,
    subtitle: String,
    note: HeadNote,
    contentPadding: PaddingValues,
    onRename: (name: String) -> Unit,
    onDuplicate: (name: String) -> Unit,
) = BackingEditedStyle(
    session = session,
    styles = styles,
    reading = reading,
    style = style,
    grid = grid,
    edits = edits,
    isSongs = true,
    // The row above names the style, picked there.
    title = null,
    styleControls = { modifier, _ ->
        StyleStartControls(
            modifier = modifier,
            reading = reading,
            style = style,
            session = session,
            timeSignature = reading.timeSignature,
            styles = styles,
            subtitle = subtitle,
            edits = edits,
            actions = style?.name?.let { name ->
                {
                    StyleActions(
                        onRename = { onRename(name) },
                        onDuplicate = { onDuplicate(name) },
                        onSaveAsNew = { styles.saveAsNew(from = session) },
                        onRemove = { session.remove(name) },
                    )
                }
            },
        )
    },
    onNewStyle = null,
    contentPadding = contentPadding,
    areChipsShown = false,
    chipsNote = note,
)

/** The name sheet of the style [naming] names: a style just made, or one renamed, wherever the song names it. */
@Composable
private fun StyleNamingSheet(
    session: BackingSession,
    reading: BackingDraftReading,
    builtIns: List<Pair<String, BackingStyle>>,
    naming: StyleNaming,
    onDismiss: () -> Unit,
) = StyleNameSheet(
    title = stringResource(if (naming.step != null) Res.string.name_style else Res.string.rename_style),
    label = stringResource(Res.string.backing_style_name),
    name = naming.name,
    confirmLabel = stringResource(Res.string.done),
    isNameFree = { isStyleNameFree(reading, from = naming.name, name = it, builtIns = builtIns) },
    isNameReserved = ChordProBacking::isReservedName,
    onNamed = { name ->
        onDismiss()
        if (name != naming.name) session.renameSongStyle(naming.name, name, builtIns, merge = naming.step)
    },
    onDismiss = onDismiss,
)

/** The style just made or being renamed, asked its name, and the undo step its rename joins (none for a rename alone). */
private data class StyleNaming(val name: String, val step: Any?)

/** The song's own new style: made for no section, in the song's meter, the song's where it plays the automatic style. */
private fun songTargetOf(reading: BackingDraftReading) =
    SongStyleTarget(environments = emptyList(), sung = null, timeSignature = reading.timeSignature, isAutomatic = reading.style == null)

/**
 * The style's pencil, renaming it, Save to your styles…, and Remove, taking it out of the song (one undo step, as on its
 * sheet): one group, its small icons as far apart as a screen's are, and as near the controls on either side of it.
 */
@Composable
private fun StyleActions(onRename: () -> Unit, onDuplicate: () -> Unit, onSaveAsNew: () -> Unit, onRemove: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    val reach = Modifier.overlappingAction(start = STYLE_ACTION_OVERLAP / 2, end = STYLE_ACTION_OVERLAP / 2)
    EditPencil(modifier = reach, label = stringResource(Res.string.rename_style), onClick = onRename)
    DuplicateStyleButton(modifier = reach, onClick = onDuplicate, iconModifier = Modifier.size(STYLE_ACTION_ICON_SIZE))
    SaveStyleAsNewButton(modifier = reach, onClick = onSaveAsNew, shortcut = KeyShortcut.SAVE_AS_NEW, iconModifier = Modifier.size(STYLE_ACTION_ICON_SIZE))
    SheetRemoveButton(modifier = reach, onRemove = onRemove, close = {}, iconModifier = Modifier.size(STYLE_ACTION_ICON_SIZE))
}

private val STYLE_ACTION_ICON_SIZE = 18.dp

/**
 * How far the panel's style actions reach into each other: [ACTION_BUTTON_OVERLAP] and what their icons are smaller
 * than a bar's by, which leaves the icons as far apart as a bar's are.
 */
private val STYLE_ACTION_OVERLAP = ACTION_BUTTON_OVERLAP + (24.dp - STYLE_ACTION_ICON_SIZE)

/**
 * Shows the style heard while the backing plays ([BackingSession.edit]), as the loop moves between styles, until the
 * panel is pinned to one ([isPinned]); the backing stopping unpins it ([onUnpinned]).
 */
@Composable
private fun FollowHeardStyle(session: BackingSession, isPinned: () -> Boolean, onUnpinned: () -> Unit, songsOrNull: (String?) -> String?) {
    val isPlaying by session.player.isPlaying.collectAsStateWithLifecycle()
    val currentIsPinned by rememberUpdatedState(isPinned)
    LaunchedEffect(session, isPlaying) {
        if (!isPlaying) return@LaunchedEffect onUnpinned()
        combine(session.player.heardBeat, session.player.loop) { beat, loop -> beat?.accompanimentBar?.let { loop?.styleAt(it) } }
            .distinctUntilChanged()
            .collect { heard -> if (heard != null && !currentIsPinned()) session.edit(songsOrNull(heard.name)) }
    }
}

/** Waits for each press, noting it ([onPress]) without taking it from what it presses. */
private suspend fun PointerInputScope.pinOnPress(onPress: () -> Unit) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    onPress()
}
