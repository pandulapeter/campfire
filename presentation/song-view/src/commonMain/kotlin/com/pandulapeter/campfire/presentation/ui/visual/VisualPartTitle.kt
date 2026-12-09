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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.sungPartTitleOf
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames

/**
 * What heads [part] on the Visual pane: a lyric section as the chart names it (`sungPartTitleOf`), a recall by its label,
 * else as a chorus; any other block by its label, else its kind's name, else its place.
 */
@Composable
fun visualPartTitleOf(parts: SongChartParts, part: SongPart): String {
    val lyric = (part as? SongPart.Lyrics)?.lyric
    if (lyric != null && !lyric.isRecall) return sungPartTitleOf(parts, lyric.section)
    val block = part.songBlock
    val names = sectionKindNames()
    if (block.recall != null) return block.label ?: names.getValue(SectionKind.CHORUS)
    return block.label
        ?: SectionKind.entries.firstOrNull { it.environment == block.environment }?.let(names::getValue)
        ?: block.environment?.replaceFirstChar { it.uppercaseChar() }
        ?: stringResource(Res.string.backing_section_untitled, part.block + 1)
}
