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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * What a [SuggestionCard] says and its presses: what the edit would do ([text]) and the one press that does it or opens
 * its sheet ([action], [onAction]), beside it while the text stands there on one line, else under it: a sentence beside a
 * button as long as itself would wrap to a word or two a line on a phone. Then the button that closes the offer, where it
 * can be closed ([onClose]). The sentence, the button's label, and the close button's icon stand on one keyline,
 * [textInset] from either edge: the buttons reach [BUTTON_LABEL_INSET] past what they draw, so their row starts that
 * much nearer the edge.
 */
@Composable
internal fun SuggestionContent(
    modifier: Modifier,
    text: String,
    textColor: Color,
    action: String,
    onAction: () -> Unit,
    onClose: (() -> Unit)?,
    textInset: Dp,
) = FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.padding(horizontal = textInset, vertical = 4.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
    )
    Row(modifier = Modifier.padding(horizontal = textInset - BUTTON_LABEL_INSET), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onAction) {
            Text(action)
        }
        if (onClose != null) {
            CampfireIconButton(icon = painterResource(Res.drawable.ic_clear), label = stringResource(Res.string.close), onClick = onClose)
        }
    }
}

internal val SUGGESTION_MAX_WIDTH = 640.dp

/** How far from a suggestion's edge its words stand where nothing asks for another keyline. */
internal val SUGGESTION_TEXT_INSET = 16.dp

/** How far inside its own bounds a text button's label and an icon button's icon are drawn. */
private val BUTTON_LABEL_INSET = 12.dp
