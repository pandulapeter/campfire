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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_call_split
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.visual_delete_line
import com.pandulapeter.campfire.presentation.resources.visual_new_section_here
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.painterResource

/**
 * The actions of the line typed into on the Visual pane, drawn right under it, where the eyes and the thumb already are:
 * Chord, a chord at the caret ([onChord]); Note, a comment after the line ([onNote]); Move up and Move down, the line
 * past the one beside it, into the next part at its part's edge ([onMoved], each enabled where it can go); Delete line,
 * its words and chords ([onDeleted]); and New section from here, the popup of kinds and the part cut before this line
 * ([onSectionSplit], null on a part's first line). The part sheet's pills, each named in words but the two arrows, which
 * the part sheet's Move up and Move down name in their tooltips, wrapping onto another row where a narrow window has no
 * room for all of them; the longest last, so the smallest phone needs two rows rather than three. Each names its keys
 * where there is a keyboard ([KeyShortcut]); New section from here's split the part as one of its own kind.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TypedLineActions(
    modifier: Modifier = Modifier,
    onChord: () -> Unit,
    onNote: () -> Unit,
    onSectionSplit: ((environment: String, label: String?) -> Unit)?,
    onDeleted: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoved: (isUp: Boolean) -> Unit,
) = FlowRow(
    modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    // No pill takes the focus, as the Text toolbar's buttons take none: the line's field keeps it, and with it the caret
    // the action works at and the touch keyboard, which would otherwise close under the row on every press.
    val unfocused = Modifier.focusProperties { canFocus = false }
    CampfireTooltip(label = null, shortcut = KeyShortcut.ADD_CHORD) {
        SectionAction(modifier = unfocused, icon = Res.drawable.ic_chords, label = Res.string.song_editor_insert_chord, onClick = onChord)
    }
    SectionAction(modifier = unfocused, icon = Res.drawable.ic_edit, label = Res.string.visual_note, onClick = onNote)
    LineMoveButton(modifier = unfocused, isUp = true, isEnabled = canMoveUp, onClick = { onMoved(true) })
    LineMoveButton(modifier = unfocused, isUp = false, isEnabled = canMoveDown, onClick = { onMoved(false) })
    SectionAction(modifier = unfocused, icon = Res.drawable.ic_delete, label = Res.string.visual_delete_line, onClick = onDeleted)
    if (onSectionSplit != null) {
        LyricSectionKindMenu(
            button = { open ->
                SectionAction(modifier = unfocused, icon = Res.drawable.ic_call_split, label = Res.string.visual_new_section_here, onClick = open)
            },
            onPicked = onSectionSplit,
            onChorusRepeated = null,
            isFocusable = false,
        )
    }
}

/** Move up or Move down, the arrow alone in the pills' tone, named by its tooltip, with its keys. */
@Composable
private fun LineMoveButton(
    modifier: Modifier,
    isUp: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit,
) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(if (isUp) Res.drawable.ic_move_up else Res.drawable.ic_move_down),
    label = stringResource(if (isUp) Res.string.setlists_move_up else Res.string.setlists_move_down),
    onClick = onClick,
    enabled = isEnabled,
    shortcut = if (isUp) KeyShortcut.MOVE_LINE_UP else KeyShortcut.MOVE_LINE_DOWN,
    colors = IconButtonDefaults.filledTonalIconButtonColors(),
)
