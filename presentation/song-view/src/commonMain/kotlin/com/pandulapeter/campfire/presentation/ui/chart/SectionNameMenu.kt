/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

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
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionLabelOf

/**
 * The dropdown a grid section is named from as it is added: the usual names and Other, which asks for one in a sheet
 * headed [title]; [onPicked] gets the name. Hangs from [button], or is opened through its [state] from another menu
 * hanging from the same place (the Visual pane's Add → Bars), where [isFocusable] false keeps it from taking the focus.
 */
@Composable
internal fun SectionNameMenu(
    modifier: Modifier = Modifier,
    state: OverflowMenuState = rememberOverflowMenuState(),
    isFocusable: Boolean = true,
    title: String,
    button: @Composable (open: () -> Unit) -> Unit,
    onPicked: (label: String?) -> Unit,
) {
    val names = sectionKindNames()
    var isNaming by rememberSaveable { mutableStateOf(false) }
    if (isNaming) {
        SectionPickerSheet(
            title = title,
            kind = null,
            name = "",
            isNameFocused = true,
            isKindTheName = true,
            onPicked = { kind, name -> onPicked(sectionLabelOf(kind, name, names)) },
            onDismiss = { isNaming = false },
        )
    }
    OverflowMenu(modifier = modifier, state = state, isFocusable = isFocusable, button = button) { select ->
        val entry = if (isFocusable) Modifier else Modifier.focusProperties { canFocus = false }
        names.values.forEach { name ->
            CampfireMenuItem(modifier = entry, text = { Text(name) }, onClick = { select { onPicked(name) } })
        }
        CampfireMenuItem(modifier = entry, text = { Text(stringResource(Res.string.backing_section_other_name)) }, onClick = { select { isNaming = true } })
    }
}
