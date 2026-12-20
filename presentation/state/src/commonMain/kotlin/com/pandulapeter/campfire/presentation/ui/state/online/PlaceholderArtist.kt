/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.online

import com.pandulapeter.campfire.presentation.localization.LocalizedStrings
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.new_song_placeholder_artist

/** [this] artist, or none where it is only what a new song says of an artist nobody named, which no catalogue knows. */
internal fun String.withoutPlaceholderArtist() = if (isPlaceholderArtist()) "" else this

/** Whether [this] is only what a new song says of an artist nobody named. */
internal fun String.isPlaceholderArtist() = this == LocalizedStrings.get(Res.string.new_song_placeholder_artist)
