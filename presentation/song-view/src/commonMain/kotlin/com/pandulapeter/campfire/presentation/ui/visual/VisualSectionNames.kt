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
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_name_title
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.backing_section_rename
import com.pandulapeter.campfire.presentation.resources.ic_rename
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.SectionKindChips
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindOf

/**
 * A section's name on its Visual sheet, as a grid's is picked: the kinds as chips, the one it is written as marked, then
 * Other, showing its own label, which opens the shared picker, and Rename under them, opening it on the name as the
 * section reads (its label, else its kind's name). A kind picked makes it that environment with no label of its own
 * (`{start_of_chorus}`), so the song view names it in the reader's language, and so does the picked kind's own name
 * typed (Rename confirmed as it opened); any other name typed is its label, in the kind picked with it, else the one it
 * is, else a verse ([onRenamed]).
 */
@Composable
internal fun VisualSectionNames(
    block: SongBlock,
    onRenamed: (environment: String, label: String?) -> Unit,
) {
    val names = sectionKindNames()
    val kind = kindOf(block)
    // The name the picker opens on, null while it is closed: Other asks for a name of the player's own, Rename changes this one.
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    naming?.let { name ->
        SectionPickerSheet(
            title = stringResource(Res.string.backing_section_name_title),
            kind = kind,
            name = name,
            isNameFocused = true,
            isKindTheName = false,
            onPicked = { picked, typed ->
                val label = typed?.takeUnless { picked != null && sectionKindOf(it, names) == picked }
                onRenamed(picked?.environment ?: block.environment ?: SectionKind.VERSE.environment, label)
            },
            onDismiss = { naming = null },
        )
    }
    SectionKindChips(
        modifier = Modifier.padding(horizontal = 16.dp),
        selected = kind.takeIf { block.label == null },
        names = names,
        onSelected = { onRenamed(it.environment, null) },
    ) {
        val other = block.label ?: block.environment?.takeIf { kind == null }
        SelectableChip(
            isSelected = other != null,
            role = Role.RadioButton,
            onClick = { naming = block.label.orEmpty() },
        ) { contentColor ->
            Text(text = other ?: stringResource(Res.string.backing_section_other_name), style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
    SectionAction(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        icon = Res.drawable.ic_rename,
        label = Res.string.backing_section_rename,
        onClick = { naming = block.label ?: kind?.let(names::get).orEmpty() },
    )
}

/** The kind [block] is written as: its environment's, else a Campfire 3 heading's type's. */
private fun kindOf(block: SongBlock): SectionKind? = SectionKind.entries.firstOrNull { it.environment == block.environment }
    ?: when (block.type) {
        SectionType.Verse -> SectionKind.VERSE
        SectionType.Chorus -> SectionKind.CHORUS
        SectionType.Bridge -> SectionKind.BRIDGE
        else -> null
    }
