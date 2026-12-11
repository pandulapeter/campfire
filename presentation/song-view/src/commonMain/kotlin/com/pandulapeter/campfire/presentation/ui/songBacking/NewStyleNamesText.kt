/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.style_extra_name
import com.pandulapeter.campfire.presentation.resources.style_main_name
import com.pandulapeter.campfire.presentation.resources.style_of_section
import com.pandulapeter.campfire.presentation.ui.backing.NewStyleNames

/** The names a new style of a song is given in the app's language ([NewStyleNames]), a section's for [sectionLabel]. */
@Composable
internal fun newStyleNamesOf(sectionLabel: String?) = NewStyleNames(
    main = stringResource(Res.string.style_main_name),
    section = sectionLabel?.let { plainTextResource(Res.string.style_of_section, it) },
    extra = stringResource(Res.string.style_extra_name),
)
