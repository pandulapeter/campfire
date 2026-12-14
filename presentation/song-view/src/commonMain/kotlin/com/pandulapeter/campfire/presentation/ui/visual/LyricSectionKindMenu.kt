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

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chorus_recall
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames

/**
 * The popup of kinds a lyric section is added in on the Visual pane, opened by [button]: Intro to Outro, each written
 * as its environment with no label of its own so the song view names it in the reader's language, then Other…, the
 * shared picker, a name typed being its label in the kind picked with it, else a verse ([onPicked]). Where a chorus
 * stands before the place ([onChorusRepeated] given), Repeat chorus too, a `{chorus}` there. Not [isFocusable] under
 * a line typed into, as the Text toolbar's menus are not: a menu taking the focus would end its typing. Its [state] is
 * hoisted where another menu's entry opens it.
 */
@Composable
internal fun LyricSectionKindMenu(
    modifier: Modifier = Modifier,
    state: OverflowMenuState = rememberOverflowMenuState(),
    button: @Composable (open: () -> Unit) -> Unit,
    onPicked: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    isFocusable: Boolean = true,
) {
    val names = sectionKindNames()
    var isNaming by rememberSaveable { mutableStateOf(false) }
    if (isNaming) {
        SectionPickerSheet(
            title = stringResource(Res.string.backing_add_section),
            kind = null,
            name = "",
            isNameFocused = true,
            isKindTheName = false,
            onPicked = { kind, name -> onPicked((kind ?: SectionKind.VERSE).environment, name) },
            onDismiss = { isNaming = false },
        )
    }
    val item = Modifier.focusProperties { canFocus = isFocusable }
    OverflowMenu(modifier = modifier, state = state, isFocusable = isFocusable, button = button) { select ->
        names.forEach { (kind, name) ->
            CampfireMenuItem(modifier = item, text = { Text(name) }, onClick = { select { onPicked(kind.environment, null) } })
        }
        CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.backing_section_other_name)) }, onClick = { select { isNaming = true } })
        if (onChorusRepeated != null) {
            CampfireMenuItem(text = { Text(stringResource(Res.string.song_editor_insert_chorus_recall)) }, onClick = { select(onChorusRepeated) })
        }
    }
}
