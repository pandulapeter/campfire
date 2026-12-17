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
import androidx.compose.runtime.CompositionLocalProvider
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.resources.ic_merge
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_add_section_below
import com.pandulapeter.campfire.presentation.resources.visual_merge_above
import com.pandulapeter.campfire.presentation.resources.visual_use_chords_of
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu

/**
 * A part's own actions on its Visual sheet, beside Duplicate and the moves, in their style: Add section below (the popup
 * of kinds, [onSectionAdded], Repeat chorus where [onChorusRepeated] is given), Add ([AddMenu], [onAdded]: a note, a
 * picture, a tab, sheet music, or bars after it, the picture after [pictureAfter], the bars only where
 * [isBarsOffered]), Merge with the one above where it can be merged ([onMerged]), and Use chords of… where another lyric
 * section holds chords ([chordSources], each a block and its title, the same kind first), copying them word by word
 * ([onChordsCopied]).
 */
@Composable
internal fun LyricSectionActions(
    onSectionAdded: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    metadata: ChordProMetadata,
    pictureAfter: () -> Int,
    isBarsOffered: Boolean,
    onAdded: (PartAddition) -> Unit,
    onMerged: (() -> Unit)?,
    chordSources: List<Pair<Int, String>>,
    onChordsCopied: (source: Int) -> Unit,
) {
    LyricSectionKindMenu(
        button = { open -> SectionAction(icon = Res.drawable.ic_add, label = Res.string.visual_add_section_below, onClick = open) },
        onPicked = onSectionAdded,
        onChorusRepeated = onChorusRepeated,
    )
    CompositionLocalProvider(LocalIsBarsOffered provides isBarsOffered) {
        AddMenu(metadata = metadata, pictureAfter = pictureAfter, onAdded = onAdded) { open -> SectionAction(icon = Res.drawable.ic_add, label = Res.string.visual_add, onClick = open) }
    }
    if (onMerged != null) SectionAction(icon = Res.drawable.ic_merge, label = Res.string.visual_merge_above, onClick = onMerged)
    if (chordSources.isNotEmpty()) {
        OverflowMenu(button = { open -> SectionAction(icon = Res.drawable.ic_chords, label = Res.string.visual_use_chords_of, onClick = open) }) { select ->
            chordSources.forEach { (block, title) ->
                CampfireMenuItem(text = { Text(title) }, onClick = { select { onChordsCopied(block) } })
            }
        }
    }
}
