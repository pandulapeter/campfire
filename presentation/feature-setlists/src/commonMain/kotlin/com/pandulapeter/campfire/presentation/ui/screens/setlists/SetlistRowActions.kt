/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_reorder
import com.pandulapeter.campfire.presentation.ui.components.AnimatedVisibilityOnChange
import com.pandulapeter.campfire.presentation.ui.components.DragHandle

/** What stands at the end of a setlist's row: its overflow menu ([menu]), with the grip that drags the row in front of it in reorder mode. */
@Composable
internal fun SetlistRowActions(
    hasActions: Boolean,
    handleVisibility: MutableTransitionState<Boolean>,
    handleModifier: Modifier,
    menu: @Composable () -> Unit,
) = AnimatedVisibilityOnChange(
    visible = hasActions,
    enter = fadeIn() + expandHorizontally(),
    exit = fadeOut() + shrinkHorizontally(),
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The grip goes in front of the overflow button rather than after it, so that
        // the button lands exactly where the songs screen has its own. Composed only while
        // there is a grip to show or to fade, since it is hidden on nearly every row.
        if (handleVisibility.currentState || handleVisibility.targetState) {
            AnimatedVisibility(
                visibleState = handleVisibility,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                DragHandle(modifier = handleModifier, label = stringResource(Res.string.setlists_reorder))
            }
        }
        menu()
    }
}
