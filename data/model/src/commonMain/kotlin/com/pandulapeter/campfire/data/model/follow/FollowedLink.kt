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

import com.pandulapeter.campfire.data.model.share.SharedLink

/**
 * A shared link followed on this device, and how its last checks went; the content is a file of its own
 * (`FollowedBundle`), which may be missing, as after a system backup was restored, until it is downloaded again.
 *
 * @param version The version of the shared copy last taken or refused (`SharedCopyCheck.Version`), null where it is not
 *   known. One refused is remembered too, so that it is not downloaded again at every check.
 * @param updatedAtEpochMillis When the content last changed here.
 * @param failingSinceEpochMillis When a check first found nothing behind the link, null while the link answers.
 * @param lastFailedAtEpochMillis When the last check that found nothing was, with [failingSinceEpochMillis].
 * @param songSettings How the reader plays the link's songs, by their file name inside the shared copy; a song played as it
 *   came has no entry.
 * @param needsNewerCampfire Whether the latest version is one only a newer Campfire reads.
 */
data class FollowedLink(
    val link: SharedLink.CloudCopy,
    val updatedAtEpochMillis: Long,
    val version: String? = null,
    val failingSinceEpochMillis: Long? = null,
    val lastFailedAtEpochMillis: Long? = null,
    val needsNewerCampfire: Boolean = false,
    val songSettings: Map<String, FollowedSongSettings> = emptyMap(),
) {

    val key = FollowedName.keyOf(link)

    /**
     * Whether the link is said to be gone: only once a second check at least [RETRY_AFTER_FAILURE_MILLIS] after the first
     * failed too, since a service refuses a link for a while where it was opened too often.
     */
    val isNoLongerUpdated
        get() = failingSinceEpochMillis != null && lastFailedAtEpochMillis != null &&
            lastFailedAtEpochMillis - failingSinceEpochMillis >= RETRY_AFTER_FAILURE_MILLIS

    /** What the songs and the setlist of the link are marked with. */
    val mark get() = if (isNoLongerUpdated) FollowedMark.NO_LONGER_UPDATED else FollowedMark.FOLLOWED

    /** Whether a link that failed may be asked again at [nowEpochMillis]; a clock set back never stops it. */
    fun mayBeCheckedAt(nowEpochMillis: Long) = lastFailedAtEpochMillis == null ||
        nowEpochMillis - lastFailedAtEpochMillis !in 0 until RETRY_AFTER_FAILURE_MILLIS

    fun failedAt(nowEpochMillis: Long) = copy(
        failingSinceEpochMillis = failingSinceEpochMillis?.takeIf { it <= nowEpochMillis } ?: nowEpochMillis,
        lastFailedAtEpochMillis = nowEpochMillis,
    )

    fun answered() = copy(failingSinceEpochMillis = null, lastFailedAtEpochMillis = null)

    companion object {
        const val RETRY_AFTER_FAILURE_MILLIS = 24 * 60 * 60 * 1000L
    }
}
