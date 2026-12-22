/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedOverride
import com.pandulapeter.campfire.data.model.follow.FollowedPlaying
import com.pandulapeter.campfire.data.model.follow.FollowedSongSettings
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.source.local.implementation.model.FollowedLinkDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.FollowedOverrideDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.FollowedPlayingDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.FollowedSongDocument

/** Null for a link this version cannot open, whose content it could not keep current either. */
internal fun FollowedLinkDocument.toModel() = (ShareLinks.parse(link) as? SharedLink.CloudCopy)?.let {
    FollowedLink(
        link = it,
        updatedAtEpochMillis = updatedAtEpochMillis,
        version = version,
        failingSinceEpochMillis = failingSinceEpochMillis,
        lastFailedAtEpochMillis = lastFailedAtEpochMillis,
        needsNewerCampfire = needsNewerCampfire,
        songSettings = songs.mapValues { (_, song) -> song.toModel() },
    )
}

internal fun FollowedLink.toDocument() = FollowedLinkDocument(
    link = link.landingUrl,
    updatedAtEpochMillis = updatedAtEpochMillis,
    version = version,
    failingSinceEpochMillis = failingSinceEpochMillis,
    lastFailedAtEpochMillis = lastFailedAtEpochMillis,
    needsNewerCampfire = needsNewerCampfire,
    songs = songSettings.mapValues { (_, settings) -> settings.toDocument() },
)

/** A speed out of range, as a document edited by hand may hold, is brought back into it. */
private fun FollowedSongDocument.toModel() = FollowedSongSettings(
    alone = alone.toModel(),
    inSetlist = inSetlist.toModel(),
    autoScrollSpeed = autoScrollSpeed?.coerceIn(SongLayout.AUTO_SCROLL_SPEED_RANGE),
    beatLevels = beatLevels,
    foldedSections = foldedSections.toSet(),
)

private fun FollowedSongSettings.toDocument() = FollowedSongDocument(
    alone = alone.toDocument(),
    inSetlist = inSetlist.toDocument(),
    autoScrollSpeed = autoScrollSpeed,
    beatLevels = beatLevels,
    foldedSections = foldedSections.toList(),
)

private fun FollowedPlayingDocument.toModel() = FollowedPlaying(
    transposition = transposition?.toModel(),
    tempo = tempo?.toModel(),
    capo = capo?.toModel(),
)

private fun FollowedPlaying.toDocument() = FollowedPlayingDocument(
    transposition = transposition?.toDocument(),
    tempo = tempo?.toDocument(),
    capo = capo?.toDocument(),
)

private fun FollowedOverrideDocument.toModel() = FollowedOverride(value = value, over = over)

private fun FollowedOverride.toDocument() = FollowedOverrideDocument(value = value, over = over)
