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

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.groove_loop_only
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import org.jetbrains.compose.resources.painterResource

/**
 * The side panel's "Loop this groove only" ([BackingSession.loopEdited]), a switch of its own under the row of grooves
 * rather than a gesture on a groove's chip, so that the backing is never limited by a press meant for something else; a
 * check and the fill say it is on, and the note beside the play button ([GrooveLoopNote]) says so where play is pressed.
 * The loop ends as the panel leaves (the pane changed, the window narrowed), since nothing would show it any more.
 */
@Composable
internal fun GrooveLoopSwitch(
    modifier: Modifier = Modifier,
    session: BackingSession,
) {
    val isLooped by session.isEditedLooped.collectAsStateWithLifecycle()
    DisposableEffect(session) { onDispose { session.loopEdited(false) } }
    SelectableChip(
        modifier = modifier,
        isSelected = isLooped,
        role = Role.Switch,
        onClick = { session.loopEdited(!isLooped) },
    ) { contentColor ->
        if (isLooped) Icon(
            modifier = Modifier.padding(end = 8.dp).size(18.dp),
            painter = painterResource(Res.drawable.ic_check),
            contentDescription = null,
            tint = contentColor,
        )
        Text(
            text = stringResource(Res.string.groove_loop_only),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
        )
    }
}
