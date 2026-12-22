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
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.source.local.implementation.model.FollowedLinkDocument

/** Null for a link this version cannot open, whose content it could not keep current either. */
internal fun FollowedLinkDocument.toModel() = (ShareLinks.parse(link) as? SharedLink.CloudCopy)?.let {
    FollowedLink(
        link = it,
        updatedAtEpochMillis = updatedAtEpochMillis,
        version = version,
        failingSinceEpochMillis = failingSinceEpochMillis,
        lastFailedAtEpochMillis = lastFailedAtEpochMillis,
        needsNewerCampfire = needsNewerCampfire,
    )
}

internal fun FollowedLink.toDocument() = FollowedLinkDocument(
    link = link.landingUrl,
    updatedAtEpochMillis = updatedAtEpochMillis,
    version = version,
    failingSinceEpochMillis = failingSinceEpochMillis,
    lastFailedAtEpochMillis = lastFailedAtEpochMillis,
    needsNewerCampfire = needsNewerCampfire,
)
