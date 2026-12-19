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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_sung_suggestion
import com.pandulapeter.campfire.presentation.resources.backing_sung_suggestion_action

/**
 * A hint card above the chart's parts where some lyric sections with no backing have a grid's chords: how many, and
 * the one press that sings them all over it ([onTake]), one edit.
 */
@Composable
internal fun SungSuggestionCard(
    count: Int,
    gridTitle: String,
    onTake: () -> Unit,
) = SuggestionCard(
    text = pluralTextResource(Res.plurals.backing_sung_suggestion, count, count.grouped(), gridTitle),
    action = textResource(Res.string.backing_sung_suggestion_action, gridTitle),
    onAction = onTake,
)
