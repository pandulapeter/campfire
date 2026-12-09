/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.visual.VisualSectionNames
import com.pandulapeter.campfire.presentation.ui.visual.VisualSectionSheet
import com.pandulapeter.campfire.presentation.ui.visual.blockOffsetOf
import com.pandulapeter.campfire.presentation.ui.visual.visualPartTitleOf

/**
 * The sheet of the part at [opened] of the Visual pane's song ([VisualSectionSheet]), a part that is no grid: every edit
 * written through `ChordProSongBlocks` into the draft's text as it is when it runs ([changeText]), the part found again by
 * its place. The sheet follows a moved part, and one given bars of its own, which then stands a place further on
 * ([onOpened]); what plays under it only with the backing ([isBackingShown]). It moves among the parts drawn
 * ([shownBlocks]), passing any that are not. Once Remove is pressed it shows the part as it was until it has slid out, every control inert.
 */
@Composable
internal fun VisualSectionSheetHost(
    parts: SongChartParts,
    opened: Int?,
    lane: ChordLane?,
    reading: BackingDraftReading,
    grooves: BackingGrooves,
    session: BackingSession,
    changeText: (edit: (String) -> String) -> Unit,
    onOpened: (Int?) -> Unit,
    isBackingShown: Boolean,
    shownBlocks: List<Int>,
) {
    var removed by remember { mutableStateOf<SongPart.Lyrics?>(null) }
    val part = removed ?: opened?.let(parts.parts::getOrNull) as? SongPart.Lyrics ?: return
    val isRemoved = removed != null
    val block = part.songBlock
    val edit = { kind: String, action: (String) -> String ->
        if (!isRemoved) {
            println("Visual section $kind")
            changeText(action)
        }
    }
    val lyric = part.lyric?.takeUnless { it.isRecall }
    VisualSectionSheet(
        title = visualPartTitleOf(parts, part),
        canMoveUp = blockOffsetOf(shownBlocks, part.block, -1) != null,
        canMoveDown = blockOffsetOf(shownBlocks, part.block, 1) != null,
        canRemove = isRemoved || parts.parts.size > 1,
        onDuplicate = { edit("duplicated") { ChordProSongBlocks.withBlockDuplicated(it, part.block) } },
        onRepeat = if (block.type == SectionType.Chorus && block.recall == null) {
            { edit("repeated") { ChordProSongBlocks.withChorusRecalled(it, part.block) } }
        } else {
            null
        },
        onMoved = { offset ->
            blockOffsetOf(shownBlocks, part.block, offset)?.let { by ->
                edit("moved") { ChordProSongBlocks.withBlockMoved(it, part.block, by) }
                if (!isRemoved) onOpened(part.block + by)
            }
        },
        onRemove = {
            edit("removed") { ChordProSongBlocks.withBlockRemoved(it, part.block) }
            removed = part
        },
        onDismiss = {
            removed = null
            onOpened(null)
        },
        names = if (block.recall == null && block.section != null) {
            {
                VisualSectionNames(block = block) { environment, label ->
                    edit("renamed") { ChordProSongBlocks.withBlockRenamed(it, part.block, environment, label) }
                }
            }
        } else {
            null
        },
        backing = if (lyric != null && lane != null && isBackingShown) {
            {
                SungSectionBacking(
                    lane = lane,
                    reading = reading,
                    songParts = parts,
                    lyric = lyric,
                    grooves = grooves,
                    session = session,
                    changeText = { action -> if (!isRemoved) changeText(action) },
                    onOwnBars = { onOpened(part.block + 1) },
                )
            }
        } else {
            null
        },
    )
}
