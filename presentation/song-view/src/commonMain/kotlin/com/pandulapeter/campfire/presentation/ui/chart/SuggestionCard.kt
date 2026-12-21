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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A quiet card offering one edit that can be made, never made by itself ([SuggestionContent]), in the colors of the
 * editor's other offers (`ChordLinesAboveBanner`): it heads a page, and on the page itself it would read as part of the
 * song under it. At most [SUGGESTION_MAX_WIDTH] wide, so on a wide window the button stays by the words it answers.
 * [dismiss] gives it a second button of that wording ([onDismiss]), for an offer that can be put away for good. Its words stand [textInset] from
 * its edge ([SuggestionContent]), for a card set among lines that keep a keyline of their own.
 */
@Composable
fun SuggestionCard(
    modifier: Modifier = Modifier,
    text: String,
    action: String,
    onAction: () -> Unit,
    dismiss: String? = null,
    onDismiss: () -> Unit = {},
    textInset: Dp = SUGGESTION_TEXT_INSET,
) = Surface(
    modifier = modifier.padding(vertical = 8.dp).widthIn(max = SUGGESTION_MAX_WIDTH).fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    SuggestionContent(
        modifier = Modifier.padding(vertical = 4.dp),
        text = text,
        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
        action = action,
        onAction = onAction,
        dismiss = dismiss,
        onDismiss = onDismiss,
        textInset = textInset,
    )
}
