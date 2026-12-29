/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.appBar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_lock
import com.pandulapeter.campfire.presentation.resources.read_only_mark
import com.pandulapeter.campfire.presentation.ui.components.menu.overlappingAction
import org.jetbrains.compose.resources.painterResource

/**
 * Says on a main screen's floating pill that read only mode hides something of the screen, and opens the sheet its switch
 * is in, as song details' bar does with a mark of its own: without it, a mode switched on by accident only shows as
 * controls missing.
 */
@Composable
fun ReadOnlyPillMark(
    isShown: Boolean,
    onClick: () -> Unit,
) = AnimatedVisibility(
    modifier = Modifier.overlappingAction(),
    visible = isShown,
    enter = fadeIn() + expandHorizontally(),
    exit = fadeOut() + shrinkHorizontally(),
) {
    val label = stringResource(Res.string.read_only_mark)
    PillIconButton(tooltip = label, onClick = onClick) {
        Icon(painter = painterResource(Res.drawable.ic_lock), contentDescription = label)
    }
}
