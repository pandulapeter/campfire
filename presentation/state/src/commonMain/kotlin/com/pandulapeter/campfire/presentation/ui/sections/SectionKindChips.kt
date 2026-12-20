/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sections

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
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip

/**
 * Every [SectionKind] as a chip, [selected] marked, in one radio group with whatever [trailing] adds after them (the
 * Backing section sheet's own name). A kind picked again is told apart ([onSelectedAgain]), as it changes nothing but what
 * a caller has of its own to set right by it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionKindChips(
    modifier: Modifier = Modifier,
    selected: SectionKind?,
    names: Map<SectionKind, String>,
    onSelected: (SectionKind) -> Unit,
    onSelectedAgain: () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) = FlowRow(
    modifier = modifier.fillMaxWidth().selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SectionKind.entries.forEach { kind ->
        SelectableChip(
            isSelected = kind == selected,
            role = Role.RadioButton,
            onClick = { if (kind != selected) onSelected(kind) else onSelectedAgain() },
        ) { contentColor -> Text(text = names[kind].orEmpty(), style = MaterialTheme.typography.labelLarge, color = contentColor) }
    }
    trailing()
}
