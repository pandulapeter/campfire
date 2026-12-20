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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.presentation.ui.chart.SectionNameField
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.SectionKindChips
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindOf

/**
 * A section's name on its Visual sheet: the field holding its label, typed into in place ([SectionNameField],
 * [onTyped]), its placeholder the kind's name that heads it while it has none, then the kinds as chips under it, the one
 * it is written as marked. A kind picked makes it that environment ([onRenamed]), clearing a label that only repeats a
 * kind's name, so the song view names it in the reader's language, and keeping a name of the player's own. A name typed
 * is its label, in the kind it is (a verse where it is none); its own kind's name typed is that kind with no label.
 */
@Composable
internal fun VisualSectionNames(
    block: SongBlock,
    onRenamed: (environment: String, label: String?) -> Unit,
    onTyped: (environment: String, label: String?) -> Unit,
) {
    val names = sectionKindNames()
    val kind = kindOf(block)
    // A kind picked starts the field anew, so that it shows what the kind left of the label.
    var picks by remember { mutableIntStateOf(0) }
    key(picks) {
        SectionNameField(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            name = block.label.orEmpty(),
            placeholder = kind?.let(names::get),
            breadcrumb = "Visual section renamed: typed",
            onTyped = { typed ->
                val environment = kind?.environment ?: block.environment ?: SectionKind.VERSE.environment
                onTyped(environment, typed?.takeUnless { kind != null && sectionKindOf(it, names) == kind })
            },
        )
    }
    val onPicked = { picked: SectionKind ->
        picks++
        onRenamed(picked.environment, block.label?.takeUnless { sectionKindOf(it, names) != null })
    }
    SectionKindChips(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        selected = kind,
        names = names,
        onSelected = onPicked,
        // A label that only spells the kind ("chorus", as a pasted song may head it) goes as it does for another kind.
        onSelectedAgain = { if (kind != null && sectionKindOf(block.label, names) == kind) onPicked(kind) },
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
