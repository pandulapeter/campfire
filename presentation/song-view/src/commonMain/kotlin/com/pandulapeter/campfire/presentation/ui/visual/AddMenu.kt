/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key_change
import com.pandulapeter.campfire.presentation.resources.song_editor_section_abc
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_add_bars
import com.pandulapeter.campfire.presentation.resources.visual_bars
import com.pandulapeter.campfire.presentation.resources.visual_add_tempo_change
import com.pandulapeter.campfire.presentation.resources.visual_add_time_change
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.ui.chart.SectionNameMenu
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.rememberSheetMusicHeader
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.menu.PictureSourceMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import com.pandulapeter.campfire.presentation.ui.tabs.emptyTabStaffFor
import com.pandulapeter.campfire.presentation.ui.tabs.tabInstruments
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.resources.visual_section

/**
 * Add, the Visual pane's one menu of what goes after a part but a section, the same wherever it stands: a note (its
 * sheet opened for its words), a picture after the line [pictureAfter] (the picture menu, `PictureSourceMenu`, opening
 * where Add's did, its pictures written once kept; only where the editor picks them, [LocalVisualPicturePick]), a tab
 * (the empty staff the Shortcuts' Tab writes, for the instrument the pane's tabs are read on, in the file's standard
 * notation), sheet music (the Shortcuts' `abc` block, headed in the song's [metadata] key and meter), with the backing
 * ([LocalIsBarsOffered]) bars, named from the dropdown Add bars had ([SectionNameMenu]), which opens where Add's did
 * too, and under a line ([isChangeOffered]) a tempo, time signature, or key change, as the Shortcuts write one at the
 * caret: a line is a place in the song's flow, a part's own tempo and time signature are its sheet's, and a change
 * at the song's end would change nothing. Between two parts ([AddBetweenParts]) changes are offered too, holding from the
 * part under it on, and so is a section ([onSectionAdded]), its kinds' popup ([LyricSectionKindMenu], with Repeat chorus
 * where [onChorusRepeated] is given) opening in Add's place; elsewhere Add section is a button of its own. Its [button] is the song end's own, a part sheet's action, an empty part's, or
 * a line's ([TypedLineActions]), where it is not [isFocusable], so that the line's typing goes on under it; a line's
 * holds the picture menu's [pictures] state, which Ctrl / Cmd + Shift + I opens.
 */
@Composable
internal fun AddMenu(
    metadata: ChordProMetadata,
    pictureAfter: () -> Int,
    onAdded: (PartAddition) -> Unit,
    isFocusable: Boolean = true,
    isChangeOffered: Boolean = false,
    onSectionAdded: ((environment: String, label: String?) -> Unit)? = null,
    onChorusRepeated: (() -> Unit)? = null,
    pictures: OverflowMenuState = rememberOverflowMenuState(),
    button: @Composable (open: () -> Unit) -> Unit = { open -> AddButton(onClick = open) },
) {
    val pick = LocalVisualPicturePick.current
    val onPicture = pick?.let { pictures::open }
    val sections = rememberOverflowMenuState()
    val onSection = onSectionAdded?.let { sections::open }
    val withBars = @Composable { anchor: @Composable (open: () -> Unit) -> Unit ->
        if (LocalIsBarsOffered.current) {
            val bars = rememberOverflowMenuState()
            SectionNameMenu(
                state = bars,
                isFocusable = isFocusable,
                title = stringResource(Res.string.visual_add_bars),
                button = { AddEntries(metadata, onAdded, onSection = onSection, onPicture = onPicture, onBars = bars::open, isChangeOffered = isChangeOffered, isFocusable = isFocusable, button = anchor) },
                onPicked = { onAdded(PartAddition.Bars(it)) },
            )
        } else {
            AddEntries(metadata, onAdded, onSection = onSection, onPicture = onPicture, onBars = null, isChangeOffered = isChangeOffered, isFocusable = isFocusable, button = anchor)
        }
    }
    val withSections = @Composable {
        if (onSectionAdded == null) {
            withBars(button)
        } else {
            LyricSectionKindMenu(state = sections, button = { withBars(button) }, onPicked = onSectionAdded, onChorusRepeated = onChorusRepeated, isFocusable = isFocusable)
        }
    }
    if (pick == null) {
        withSections()
    } else {
        PictureSourceMenu(
            state = pictures,
            isFocusable = isFocusable,
            isMultiple = true,
            hasPhotos = pick.canPickPhotos,
            button = { withSections() },
            onPick = { source ->
                println("Visual picture added: ${source.name.lowercase()}")
                pick.onPick(source, EditorImagePlace.After(pictureAfter()))
            },
            onLink = {
                println("Visual picture added: link")
                pick.onLink(EditorImagePlace.After(pictureAfter()))
            },
        )
    }
}

/**
 * The line a picture added after [block] is written after: its last, or that of what follows it as the song's tail; the
 * text's end (`Int.MAX_VALUE`) where there is no part.
 */
internal fun pictureLineAfter(block: SongBlock?): Int =
    block?.let { maxOf(it.lastLine, it.contents.maxOfOrNull { content -> content.lastLine } ?: it.lastLine) } ?: Int.MAX_VALUE

/** Whether the Visual pane's Add offers bars: only with the Backing tracks on, as everything of the backing. */
internal val LocalIsBarsOffered = staticCompositionLocalOf { false }

/** Add's own entries; Section ([onSection]), Picture ([onPicture]), and Bars ([onBars]) open the menus hanging from the same place. */
@Composable
private fun AddEntries(
    metadata: ChordProMetadata,
    onAdded: (PartAddition) -> Unit,
    onSection: (() -> Unit)?,
    onPicture: (() -> Unit)?,
    onBars: (() -> Unit)?,
    isChangeOffered: Boolean,
    isFocusable: Boolean,
    button: @Composable (open: () -> Unit) -> Unit,
) {
    val selectors = LocalVisualContentDrawing.current?.tabs?.player?.selectors.orEmpty()
    val instrument = tabInstruments.firstOrNull { it.id in selectors } ?: UserPreferences.Instrument.GUITAR
    val header = rememberSheetMusicHeader(metadata.key, metadata.time)
    val item = Modifier.focusProperties { canFocus = isFocusable }
    OverflowMenu(isFocusable = isFocusable, button = button) { select ->
        if (onSection != null) CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.visual_section)) }, onClick = { select(onSection) })
        CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.visual_note)) }, onClick = { select { onAdded(PartAddition.Note) } })
        if (onPicture != null) CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.song_image)) }, onClick = { select(onPicture) })
        CampfireMenuItem(
            modifier = item,
            text = { Text(stringResource(Res.string.song_editor_section_tab)) },
            onClick = {
                select {
                    val staff = emptyTabStaffFor(tabInstrument = null, instrument = instrument, notation = ChordNotation.STANDARD)
                    onAdded(PartAddition.Written(listOf("{start_of_tab}") + staff + "{end_of_tab}", kind = "tab"))
                }
            },
        )
        CampfireMenuItem(
            modifier = item,
            text = { Text(stringResource(Res.string.song_editor_section_abc)) },
            onClick = { select { onAdded(PartAddition.Written(listOf("{start_of_abc}") + header + "{end_of_abc}", kind = "sheet music")) } },
        )
        if (onBars != null) CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.visual_bars)) }, onClick = { select(onBars) })
        if (isChangeOffered) {
            CHANGES.forEach { (label, setting) ->
                CampfireMenuItem(modifier = item, text = { Text(stringResource(label)) }, onClick = { select { onAdded(PartAddition.Change(setting)) } })
            }
        }
    }
}

/** The changes Add offers under a line, as the Shortcuts name them. */
private val CHANGES = listOf(
    Res.string.visual_add_tempo_change to SongBlockContent.Change.Setting.TEMPO,
    Res.string.visual_add_time_change to SongBlockContent.Change.Setting.TIME,
    Res.string.song_editor_insert_key_change to SongBlockContent.Change.Setting.KEY_CHANGE,
)

/** The button Add stands as at the song's end, as Add section's beside it. */
@Composable
private fun AddButton(onClick: () -> Unit) = FilledTonalButton(onClick = onClick) {
    Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
    Spacer(modifier = Modifier.width(8.dp))
    Text(stringResource(Res.string.visual_add))
}
