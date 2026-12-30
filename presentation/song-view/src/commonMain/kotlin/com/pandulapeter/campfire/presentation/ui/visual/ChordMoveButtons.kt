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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_move_left
import com.pandulapeter.campfire.presentation.resources.ic_move_right
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_left
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_right
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

/** What moves a chord by a letter as its line is drawn, each null where it stands at that edge. */
internal class ChordMoves(val left: (() -> Unit)?, val right: (() -> Unit)?)

/** Move left and Move right for the chord shown as [name], a press handing its move to [onMove], left standing on the left in a right-to-left language too. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChordMoveButtons(name: String, moves: ChordMoves, onMove: (move: () -> Unit) -> Unit) {
    val layoutDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (layoutDirection == LayoutDirection.Rtl) Alignment.End else Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChordMoveButton(name = name, icon = Res.drawable.ic_move_left, label = Res.string.visual_chord_move_left, move = moves.left, onMove = onMove)
            ChordMoveButton(name = name, icon = Res.drawable.ic_move_right, label = Res.string.visual_chord_move_right, move = moves.right, onMove = onMove)
        }
    }
}

@Composable
private fun ChordMoveButton(name: String, icon: DrawableResource, label: StringResource, move: (() -> Unit)?, onMove: (move: () -> Unit) -> Unit) =
    FilledTonalButton(enabled = move != null, onClick = { move?.let(onMove) }) {
        Icon(modifier = Modifier.size(18.dp), painter = painterResource(icon), contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(textResource(label, name))
    }
