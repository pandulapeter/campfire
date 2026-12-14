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

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_name_title
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.backing_section_rename
import com.pandulapeter.campfire.presentation.resources.ic_rename
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.sections.SectionKindChips
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindOf
import com.pandulapeter.campfire.presentation.ui.sections.sectionLabelOf

/**
 * The section kinds as chips, the one its label names marked ([sectionKindOf]), then Other, showing a label of the
 * player's own, which opens the shared picker ([SectionPickerSheet]) on the name, and Rename under them, opening it on the
 * label as it reads, so that a name is changed rather than typed anew. A grid has no kind of its own, so a kind picked
 * writes its name as the label, and a name typed is the label alone ([sectionLabelOf]).
 */
@Composable
internal fun SectionNames(
    label: String?,
    onLabelChanged: (String?) -> Unit,
) {
    val names = sectionKindNames()
    val kind = sectionKindOf(label, names)
    // The name the picker opens on, null while it is closed: Other asks for a name of the player's own, Rename changes this one.
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    naming?.let { name ->
        SectionPickerSheet(
            title = stringResource(Res.string.backing_section_name_title),
            kind = kind,
            name = name,
            isNameFocused = true,
            isKindTheName = true,
            onPicked = { picked, typed -> onLabelChanged(sectionLabelOf(picked, typed, names)) },
            onDismiss = { naming = null },
        )
    }
    SectionKindChips(
        modifier = Modifier.padding(horizontal = 16.dp),
        selected = kind,
        names = names,
        onSelected = { onLabelChanged(names[it]) },
    ) {
        val other = label?.takeIf { kind == null }
        SelectableChip(
            isSelected = other != null,
            role = Role.RadioButton,
            onClick = { naming = other.orEmpty() },
        ) { contentColor ->
            Text(text = other ?: stringResource(Res.string.backing_section_other_name), style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
    SectionAction(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        icon = Res.drawable.ic_rename,
        label = Res.string.backing_section_rename,
        onClick = { naming = label.orEmpty() },
    )
}
