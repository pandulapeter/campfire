/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_library
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_setlist

/** Where a song opened from [setlistFileName] (the library for null) keeps a change, in the words Song defaults uses. */
@Composable
internal fun overridesStatus(setlistFileName: String?) = stringResource(
    if (setlistFileName == null) Res.string.song_details_playing_override_library else Res.string.song_details_playing_override_setlist,
)
