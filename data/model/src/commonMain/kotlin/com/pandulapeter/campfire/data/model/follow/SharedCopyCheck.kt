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

/** What asking a service about a shared copy, without downloading it, came to. */
sealed interface SharedCopyCheck {

    /**
     * The copy is there in the version named [value]: the same name is the same content, another name may be anything.
     * Opaque but for a Dropbox copy's, which [versionOf] makes of a downloaded one too.
     */
    data class Version(val value: String) : SharedCopyCheck

    /** Nothing is shared there, or not anymore; a service may say it for a while of one that comes back. */
    data object Gone : SharedCopyCheck

    /** The service could not be reached or was busy, which says nothing about the copy. */
    data object Unreachable : SharedCopyCheck

    companion object {

        /**
         * The version of a copy of [size] bytes ending in [end], for a service that says nothing of a file's content: a
         * zip ends in its directory, which holds the checksum of every file in it. [end] has to be the whole directory
         * of the copy compared with, and as long on both sides.
         */
        fun versionOf(size: Long, end: ByteArray) = "$size:${Sha256.hashToHex(end)}"
    }
}
