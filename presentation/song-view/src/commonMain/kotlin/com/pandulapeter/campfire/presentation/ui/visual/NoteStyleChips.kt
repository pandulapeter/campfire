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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_format_italic
import com.pandulapeter.campfire.presentation.resources.visual_note_boxed
import com.pandulapeter.campfire.presentation.resources.visual_note_plain
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip

/** A note's look as the quick buttons' Comment menu offers it: plain, italic, or boxed, in one radio group, [selected] marked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NoteStyleChips(
    modifier: Modifier = Modifier,
    selected: CommentStyle,
    onSelected: (CommentStyle) -> Unit,
) = FlowRow(
    modifier = modifier.fillMaxWidth().selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    CommentStyle.entries.forEach { style ->
        SelectableChip(
            isSelected = style == selected,
            role = Role.RadioButton,
            onClick = { if (style != selected) onSelected(style) },
        ) { contentColor ->
            val name = when (style) {
                CommentStyle.PLAIN -> Res.string.visual_note_plain
                CommentStyle.ITALIC -> Res.string.song_editor_format_italic
                CommentStyle.BOX -> Res.string.visual_note_boxed
            }
            Text(text = stringResource(name), style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
}
