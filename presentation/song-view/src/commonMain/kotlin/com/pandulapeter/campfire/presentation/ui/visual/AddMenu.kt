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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.song_editor_section_abc
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.rememberSheetMusicHeader
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.tabs.emptyTabStaffFor
import com.pandulapeter.campfire.presentation.ui.tabs.tabInstruments
import org.jetbrains.compose.resources.painterResource

/**
 * Add, the Visual pane's one menu of what goes after a part but a section: a note (its sheet opened for its words), a
 * tab (the empty staff the Shortcuts' Tab writes, for the instrument the pane's tabs are read on, in the file's standard
 * notation), and sheet music (the Shortcuts' `abc` block, headed in the song's [metadata] key and meter). Its [button]
 * is the song end's own, a part sheet's action, or a line's ([TypedLineActions]), where it is not [isFocusable], so that
 * the line's typing goes on under it.
 */
@Composable
internal fun AddMenu(
    metadata: ChordProMetadata,
    onAdded: (PartAddition) -> Unit,
    isFocusable: Boolean = true,
    button: @Composable (open: () -> Unit) -> Unit = { open -> AddButton(onClick = open) },
) {
    val selectors = LocalVisualContentDrawing.current?.tabs?.player?.selectors.orEmpty()
    val instrument = tabInstruments.firstOrNull { it.id in selectors } ?: UserPreferences.Instrument.GUITAR
    val header = rememberSheetMusicHeader(metadata.key, metadata.time)
    val item = Modifier.focusProperties { canFocus = isFocusable }
    OverflowMenu(isFocusable = isFocusable, button = button) { select ->
        CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.visual_note)) }, onClick = { select { onAdded(PartAddition.Note) } })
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
    }
}

/** The button Add stands as at the song's end, as Add section's beside it. */
@Composable
private fun AddButton(onClick: () -> Unit) = FilledTonalButton(onClick = onClick) {
    Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
    Spacer(modifier = Modifier.width(8.dp))
    Text(stringResource(Res.string.visual_add))
}
