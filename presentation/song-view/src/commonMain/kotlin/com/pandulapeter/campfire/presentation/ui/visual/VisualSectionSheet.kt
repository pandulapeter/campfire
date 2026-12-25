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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.ic_duplicate
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.ic_redo
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.visual_section_make_repeat
import com.pandulapeter.campfire.presentation.resources.visual_section_repeat
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor

/**
 * What a part of the song opens on the Visual pane, nothing to save, every press written at once: its name (the
 * kinds' chips and Other, [names], where it can be renamed), who it is for ([players], where its start line can say),
 * Duplicate, Turn into a repeat for a chorus the same as the one before it ([onMadeRepeat], a `{chorus}` in its place),
 * Repeat for a chorus ([onRepeat], a `{chorus}` after it), all closing the sheet, as what they wrote stands under it, Move up and Move down, a lyric section's own
 * actions ([lyricActions], handed the sheet's close, as each closes it once done), its tempo and time signature
 * ([timing], a lyric section's, with or without the backing), then what plays under it
 * ([backing], a lyric section on a song with grids), with Remove in the header while another part is left. Every
 * control is set once, so the whole sheet scrolls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VisualSectionSheet(
    title: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onDuplicate: () -> Unit,
    onMadeRepeat: (() -> Unit)?,
    onRepeat: (() -> Unit)?,
    onMoved: (offset: Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    names: (@Composable () -> Unit)?,
    players: (@Composable () -> Unit)?,
    lyricActions: (@Composable (close: () -> Unit) -> Unit)?,
    timing: (@Composable () -> Unit)?,
    backing: (@Composable () -> Unit)?,
) = CampfireBottomSheet(
    title = title,
    actions = if (canRemove) {
        { close ->
            SheetRemoveButton(onRemove = onRemove, close = close)
        }
    } else {
        null
    },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val sheet = this
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(bottom = 16.dp),
    ) {
        names?.invoke()
        players?.invoke()
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionAction(icon = Res.drawable.ic_duplicate, label = Res.string.duplicate, onClick = { onDuplicate().also { sheet.close() } })
            if (onMadeRepeat != null) SectionAction(icon = Res.drawable.ic_redo, label = Res.string.visual_section_make_repeat, onClick = { onMadeRepeat().also { sheet.close() } })
            if (onRepeat != null) SectionAction(icon = Res.drawable.ic_redo, label = Res.string.visual_section_repeat, onClick = { onRepeat().also { sheet.close() } })
            SectionAction(icon = Res.drawable.ic_move_up, label = Res.string.setlists_move_up, isEnabled = canMoveUp, onClick = { onMoved(-1) })
            SectionAction(icon = Res.drawable.ic_move_down, label = Res.string.setlists_move_down, isEnabled = canMoveDown, onClick = { onMoved(1) })
            lyricActions?.invoke { sheet.close() }
        }
        timing?.invoke()
        backing?.invoke()
    }
}
