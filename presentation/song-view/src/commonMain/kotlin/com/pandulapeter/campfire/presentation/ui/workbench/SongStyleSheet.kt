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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_name
import com.pandulapeter.campfire.presentation.resources.style_default
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.name_style
import com.pandulapeter.campfire.presentation.resources.rename_style
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.StyleStart
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleEditing
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.menu.ACTION_BUTTON_OVERLAP
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.menu.overlappingAction
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetContentScope
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TitleEdit
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.stylePicker.StyleStartSheet

/**
 * The song editor's style sheet, which its Visual pane opens: the style a song's [editing] edits, over the song's own grids, and nothing else of the
 * song, titled by the style's name alone (a song's style has no saved version to differ from, so there is no `*`; the automatic style, which
 * has none, is the song's style), which a press renames wherever the song names it ([StyleNameSheet],
 * [SongStyleEditing.rename]), Remove in its header taking the style out of the song
 * ([BackingSession.remove], one undo step; not offered for the automatic style), and Save to your styles… before it, keeping the style as a library style ([BackingStyles.saveAsNew], the song
 * untouched; not for the automatic style either). Pinned under its header, the workbench's transport
 * ([BackingTopControls]: Undo, Redo, and play and stop; no click, which the song editor never sounds) in one row, with no menu and no Visual / Text choice;
 * scrolling under it, the style part alone ([BackingEditedStyle], no heading of its own): the song's styles as chips
 * ending in New style ([SongStyleEditing.create]), the Replace… pill (a starting point poured in,
 * [BackingSession.pour]; Start from… on the automatic style, whose song it gives a style) beside the swing, Default style, which parts play the style ([stylePlaysNoteOf]), and the step grid; no time
 * signature (the chart's, edited in the song editor), tempo, key, or chart. Space plays and stops the loop, as on the
 * song's screen. What the session writes stays in it until the sheet closes, which its host writes ([onDismiss]).
 */
@Composable
fun SongStyleSheet(
    editing: SongStyleEditing,
    styles: BackingStyles,
    onDismiss: () -> Unit,
) {
    val session = editing.session
    val text by session.draft.text.collectAsStateWithLifecycle()
    val editedStyleName by session.editedStyleName.collectAsStateWithLifecycle()
    val reading = remember(session, text) { text?.let(session.draft::readingOf) }
    val name = reading?.styleNamed(editedStyleName)?.name
    val naming by editing.naming.collectAsStateWithLifecycle()
    var renamed by remember { mutableStateOf<String?>(null) }
    val renameLabel = stringResource(Res.string.rename_style)
    CampfireBottomSheet(
        title = name ?: stringResource(Res.string.style_default),
        keyShortcut = KeyShortcut.PLAY to session::toggle,
        // The automatic style has no style to name.
        titleEdit = name?.let { TitleEdit(label = renameLabel, onClick = { renamed = it }) },
        // Removing is one undo step of the sheet's history, so the sheet stays open rather than closing as other sheets'
        // Remove does: closing would write the removal before Undo could take it back.
        actions = name?.let { shown ->
            {
                DuplicateStyleButton(onClick = { editing.duplicate(shown) })
                SaveStyleAsNewButton(onClick = { styles.saveAsNew(from = session) })
                SheetRemoveButton(modifier = Modifier.overlappingAction(start = ACTION_BUTTON_OVERLAP, end = 0.dp), onRemove = { session.remove(shown) }, close = {})
            }
        },
        onDismiss = onDismiss,
    ) { contentPadding ->
        CountAsOverlay()
        // A style just created asks for its name at once, its default offered selected, so a key typed replaces it.
        naming?.let { created ->
            StyleNameSheet(
                title = stringResource(Res.string.name_style),
                label = stringResource(Res.string.backing_style_name),
                name = created,
                confirmLabel = stringResource(Res.string.done),
                isNameFree = { editing.canRename(created, it) },
                isNameReserved = ChordProBacking::isReservedName,
                onNamed = editing::named,
                onDismiss = { editing.named(null) },
            )
        }
        renamed?.let { from ->
            StyleNameSheet(
                title = renameLabel,
                label = stringResource(Res.string.backing_style_name),
                name = from,
                confirmLabel = stringResource(Res.string.done),
                isNameFree = { editing.canRename(from, it) },
                isNameReserved = ChordProBacking::isReservedName,
                onNamed = { named ->
                    renamed = null
                    editing.rename(from = from, name = named)
                },
                onDismiss = { renamed = null },
            )
        }
        // The song's text is read as the sheet opens, which shows only its header for that moment.
        if (reading != null) {
            SongStyleSheetContent(
                editing = editing,
                reading = reading,
                editedStyleName = editedStyleName,
                styles = styles,
                contentPadding = contentPadding,
            )
        }
    }
}

/** The transport pinned and the style scrolling under it. */
@Composable
private fun BottomSheetContentScope.SongStyleSheetContent(
    editing: SongStyleEditing,
    reading: BackingDraftReading,
    editedStyleName: String?,
    styles: BackingStyles,
    contentPadding: PaddingValues,
) {
    val session = editing.session
    val isPlaying by session.player.isPlaying.collectAsStateWithLifecycle()
    val edits = remember(session) { BackingEdits(session) }
    val style = reading.styleNamed(editedStyleName)
    val grid = remember(style) { style?.let(::stepGridOf) }
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    // Its text alone: a link would move the page the sheet covers.
    val note = HeadNote(stylePlaysNoteOf(reading, style?.name, builtIns, session).text)
    var isNewStylePicked by remember { mutableStateOf(false) }
    BackingTopControls(
        session = session,
        isPlaying = isPlaying,
        isClickSounding = false,
        clickBeat = null,
        contentPadding = PaddingValues(),
        menu = {},
    )
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingVerticalEdges(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding.only(bottom = true))
            .padding(top = 8.dp),
    ) {
        BackingEditedStyle(
            session = session,
            styles = styles,
            reading = reading,
            style = style,
            grid = grid,
            edits = edits,
            isSongs = true,
            // The sheet's own title names the style.
            title = null,
            styleControls = { modifier, _ ->
                StyleStartControls(
                    modifier = modifier,
                    reading = reading,
                    style = style,
                    session = session,
                    timeSignature = editing.target.timeSignature,
                    styles = styles,
                    subtitle = "",
                    edits = edits,
                )
            },
            // A sheet opened on the song's style names no section a new style would be made for, so only a song with
            // none is offered one, which becomes its style.
            onNewStyle = if (editing.target.isSong && reading.style != null) null else ({ isNewStylePicked = true }),
            contentPadding = PaddingValues(),
            chipsNote = note,
        )
    }
    if (isNewStylePicked) {
        StyleStartSheet(
            styles = styles,
            timeSignature = editing.target.timeSignature,
            subtitle = "",
            onPicked = { choice, tab -> editing.create(StyleStart.StartingPoint(choice, tab)) },
            onBlank = { editing.create(StyleStart.Blank) },
            onDismiss = { isNewStylePicked = false },
        )
    }
}
