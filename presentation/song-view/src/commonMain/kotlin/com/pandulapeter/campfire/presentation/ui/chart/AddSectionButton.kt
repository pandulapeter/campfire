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

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionLabelOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

/**
 * Add section, a dropdown of the usual names and Other, which asks for one: a grid section labelled with the name picked.
 * The song editor's Visual pane names it Add bars ([label]), its Add section adding a lyric section.
 */
@Composable
internal fun AddSectionButton(
    modifier: Modifier = Modifier,
    label: StringResource = Res.string.backing_add_section,
    onSectionAdded: (label: String?) -> Unit,
) {
    val names = sectionKindNames()
    var isNaming by rememberSaveable { mutableStateOf(false) }
    if (isNaming) {
        SectionPickerSheet(
            title = stringResource(label),
            kind = null,
            name = "",
            isNameFocused = true,
            isKindTheName = true,
            onPicked = { kind, name -> onSectionAdded(sectionLabelOf(kind, name, names)) },
            onDismiss = { isNaming = false },
        )
    }
    OverflowMenu(
        modifier = modifier,
        button = { open ->
            FilledTonalButton(onClick = open) {
                Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(label))
            }
        },
    ) { select ->
        names.values.forEach { name ->
            CampfireMenuItem(text = { Text(name) }, onClick = { select { onSectionAdded(name) } })
        }
        CampfireMenuItem(text = { Text(stringResource(Res.string.backing_section_other_name)) }, onClick = { select { isNaming = true } })
    }
}
