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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.controls.PICKER_CHIP_HEIGHT

/**
 * A value of the Backing screen's draft: its [control], or, while read only mode locks the draft ([isLocked]), only what
 * it is ([value]), with no pill behind it, so that nothing looks pressable that is not.
 *
 * @param name What the value is, for a screen reader, where the value alone does not say.
 */
@Composable
fun LockableValue(
    modifier: Modifier = Modifier,
    isLocked: Boolean,
    value: String,
    name: String? = null,
    control: @Composable () -> Unit,
) = AnimatedContent(
    modifier = modifier,
    targetState = isLocked,
    transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
    contentAlignment = Alignment.CenterStart,
) { isValueAlone ->
    if (isValueAlone) {
        Box(modifier = Modifier.height(PICKER_CHIP_HEIGHT).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(
                modifier = if (name == null) {
                    Modifier
                } else {
                    Modifier.semantics {
                        contentDescription = name
                        stateDescription = value
                    }
                },
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    } else {
        control()
    }
}
