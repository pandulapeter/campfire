/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.followed

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.share.SharedLink

/**
 * What a settle of the followed links comes to on both sides.
 *
 * @param document The list as the folder is to hold it.
 * @param added What other devices followed, to be followed here.
 * @param removedKeys What other devices unfollowed, to be unfollowed here.
 */
internal data class FollowedLinksMerge(
    val document: FollowedLinksDocument,
    val added: List<SharedLink.CloudCopy>,
    val removedKeys: Set<String>,
) {

    companion object {

        /**
         * Merges the links followed here ([followed]) with the folder's list ([remote]), telling a link followed on one
         * side from one unfollowed on the other by [settledKeys], what both held when they were last settled. A folder with
         * no list, or one that cannot be read, has unfollowed nothing, so everything followed here goes into it.
         */
        fun of(remote: FollowedLinksDocument?, followed: List<SharedLink.CloudCopy>, settledKeys: Set<String>): FollowedLinksMerge {
            val document = remote ?: FollowedLinksDocument()
            val settled = if (remote == null) emptySet() else settledKeys
            val followedByKey = followed.associateBy(FollowedName::keyOf)
            val remoteKeys = document.keys
            val kept = document.entries.filterNot { it.key != null && it.key in settled && it.key !in followedByKey }
            val followedHere = followedByKey.filterKeys { it !in remoteKeys && it !in settled }.values
            return FollowedLinksMerge(
                document = document.copy(entries = kept + followedHere.map(FollowedLinksDocument.Entry::of)),
                added = kept.filter { it.key != null && it.key !in followedByKey }.mapNotNull { it.link },
                removedKeys = followedByKey.keys.filterTo(mutableSetOf()) { it in settled && it !in remoteKeys },
            )
        }
    }
}
