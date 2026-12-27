/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.share

import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * Whether what is done to the song [fileName] reaches others through a link of the reader's: the song's own, or that of
 * the setlist it is opened from ([setlistFileName]), whose link carries its songs. The keys are
 * [ShareLinkController.sharedSongKeys] and [ShareLinkController.sharedSetlistKeys].
 */
fun isSongShared(
    fileName: String,
    setlistFileName: String?,
    sharedSongKeys: Set<String>,
    sharedSetlistKeys: Set<String>,
) = LibraryFiles.identityKey(fileName) in sharedSongKeys ||
    setlistFileName != null && LibraryFiles.identityKey(setlistFileName) in sharedSetlistKeys
