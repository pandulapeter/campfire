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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.ic_duplicate
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up

/** Duplicate, then Move up and Move down where the section can move. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SectionActions(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDuplicate: () -> Unit,
    onMoved: ((offset: Int) -> Unit)?,
) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SectionAction(icon = Res.drawable.ic_duplicate, label = Res.string.duplicate, onClick = onDuplicate)
    if (onMoved != null) {
        SectionAction(icon = Res.drawable.ic_move_up, label = Res.string.setlists_move_up, isEnabled = canMoveUp, onClick = { onMoved(-1) })
        SectionAction(icon = Res.drawable.ic_move_down, label = Res.string.setlists_move_down, isEnabled = canMoveDown, onClick = { onMoved(1) })
    }
}
