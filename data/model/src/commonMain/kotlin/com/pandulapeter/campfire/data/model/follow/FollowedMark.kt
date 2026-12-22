/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.follow

import com.pandulapeter.campfire.data.model.song.Tag

/**
 * What a followed setlist or song is marked with wherever it is listed.
 *
 * @param tagName What the tag filter offers it as.
 */
enum class FollowedMark(val tagName: String) {
    FOLLOWED(Tag.FOLLOWED),
    NO_LONGER_UPDATED(Tag.NO_LONGER_UPDATED),
    ;

    companion object {

        /** The mark of the song or setlist [fileName] names, null for one that is none of [links] (by their keys). */
        fun of(fileName: String, links: Map<String, FollowedLink>): FollowedMark? = if (links.isEmpty()) {
            null
        } else {
            FollowedName.parse(fileName)?.let { links[it.key] }?.let { if (it.isNoLongerUpdated) NO_LONGER_UPDATED else FOLLOWED }
        }
    }
}
