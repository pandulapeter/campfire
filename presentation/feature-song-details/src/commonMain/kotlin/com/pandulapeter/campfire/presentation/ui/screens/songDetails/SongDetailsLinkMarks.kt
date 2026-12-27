/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.presentation.ui.components.labels.SongLinkMarks
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.share.isSongShared

/** The marks before the title of the song [fileName] in the app bar; none in an import preview, whose song is not the library's yet. */
@Composable
internal fun SongDetailsLinkMarks(
    holders: SongDetailsHolders,
    destination: CampfireDestination.SongDetails,
    fileName: String,
) {
    if (destination.importPreview != null) return
    val sharedSongKeys by holders.sharedSongKeys.collectAsStateWithLifecycle()
    val sharedSetlistKeys by holders.sharedSetlistKeys.collectAsStateWithLifecycle()
    val followedLinks by holders.libraryState.followedLinks.collectAsStateWithLifecycle()
    SongLinkMarks(
        isShared = isSongShared(fileName, destination.setlistFileName, sharedSongKeys, sharedSetlistKeys),
        followedMark = FollowedMark.of(fileName, followedLinks),
    )
}
