/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.songs_clear
import org.jetbrains.compose.resources.painterResource

/**
 * The button that empties a search field, offered only once there is something to clear. [isFocusable] is false where
 * Tab should leave the field for what follows it rather than stop at the button.
 */
@Composable
internal fun SearchClearButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    isFocusable: Boolean,
    onClear: () -> Unit,
) = AnimatedVisibility(
    modifier = modifier,
    visible = isVisible,
    enter = fadeIn() + scaleIn(),
    exit = fadeOut() + scaleOut(),
) {
    // The pill is shorter than a touch target, so the button is laid out at its own size the way the section header
    // pills' actions are.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        // The text field would otherwise show the text cursor over the button on desktop.
        CampfireIconButton(
            modifier = Modifier
                .size(CLEAR_BUTTON_SIZE)
                .pointerHoverIcon(PointerIcon.Default, overrideDescendants = true)
                .then(if (isFocusable) Modifier else Modifier.focusProperties { canFocus = false }),
            icon = painterResource(Res.drawable.ic_clear),
            label = stringResource(Res.string.songs_clear),
            onClick = onClear,
            iconModifier = Modifier.size(CLEAR_ICON_SIZE),
        )
    }
}

private val CLEAR_BUTTON_SIZE = 32.dp
private val CLEAR_ICON_SIZE = 18.dp
