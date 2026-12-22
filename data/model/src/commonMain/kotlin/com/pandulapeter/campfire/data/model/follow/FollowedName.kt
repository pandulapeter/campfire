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

import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.share.SharedLink

/**
 * What a song or setlist of a followed link is called wherever the library's own are called by their file name:
 * `followed:<key>/<file name>`, [key] being the link's ([keyOf]) and [fileName] the file's inside the shared copy. Made and
 * read here alone. No storage takes a name with a `/`, so one that strays can never become a library file; a setlist's
 * document and the preferences would take it, and must never be offered one.
 */
data class FollowedName(
    val key: String,
    val fileName: String,
) {

    override fun toString() = "$PREFIX$key$SEPARATOR$fileName"

    companion object {
        private const val PREFIX = "followed:"
        private const val SEPARATOR = '/'
        private const val KEY_LENGTH = 32

        /** The key of [link]: a hash, since the link's own id is as long as its service likes and is not a file name. */
        fun keyOf(link: SharedLink.CloudCopy) = Sha256.hashToHex(link.importKey.encodeToByteArray()).take(KEY_LENGTH)

        /** [name] read as one of a followed link, null for the library's own. */
        fun parse(name: String): FollowedName? {
            if (!name.startsWith(PREFIX)) return null
            val key = name.substring(PREFIX.length).substringBefore(SEPARATOR, "")
            val fileName = name.substringAfter(SEPARATOR, "")
            return FollowedName(key = key, fileName = fileName).takeIf { key.isNotEmpty() && fileName.isNotEmpty() }
        }

        /** Whether [name] is one of a followed link, whose content is only the sender's to change. */
        fun isFollowed(name: String) = parse(name) != null

        /** [name] as it may be shown: the file's own inside the shared copy, or the library's as it is. */
        fun shownFileName(name: String) = parse(name)?.fileName ?: name
    }
}
