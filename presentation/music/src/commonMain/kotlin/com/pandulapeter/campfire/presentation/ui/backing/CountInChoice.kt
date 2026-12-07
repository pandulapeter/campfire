/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.BackingCountIn
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_count_in_bars
import com.pandulapeter.campfire.presentation.resources.backing_count_in_off
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice

/** The bars a backing started from silence is counted in with: off, one, or two, as one segmented row. */
@Composable
internal fun CountInChoice(
    selected: Int,
    onSelected: (Int) -> Unit,
) = SegmentedChoice(
    options = BackingCountIn.BARS.map { bars ->
        bars to if (bars == 0) stringResource(Res.string.backing_count_in_off) else pluralTextResource(Res.plurals.backing_count_in_bars, bars, bars.toString())
    },
    selected = selected,
    onSelected = onSelected,
)
