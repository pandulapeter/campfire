/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.share.SharedLink

/**
 * Downloads a file to import from an address the user opened, or a picture a song names by its address. Nothing is
 * kept but an archive received into the staging folder, whose request the import owns: not the address, not the
 * answer, so asking again is asking again.
 */
interface ImportDownloadRepository {

    /**
     * The file at [url], or why there is none: a zip by its first bytes received into the staging folder within
     * [ImportLimits.MAX_STAGED_ARCHIVE_SIZE] (`ImportDownload.File.staged`, in a request of its own), anything else read
     * into memory within [ImportLimits.MAX_ARCHIVE_SIZE], the bytes received and the length the host declared reported
     * to [onProgress] as they arrive. Only a cancellation is thrown, and, staging, `StagingRefusedException` or the
     * storage's failure where the archive does not fit or cannot be written; whatever does not end in a staged file
     * leaves none.
     */
    suspend fun download(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit): ImportDownload

    /**
     * [link]'s shared copy, downloaded as [download] downloads an address, from the address its service serves it at
     * (built from the link's validated parts, never taken from it), none of it kept past [maxSizeBytes]; no account is needed.
     */
    suspend fun downloadSharedLink(link: SharedLink.Readable, maxSizeBytes: Long, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit): ImportDownload

    /** Whether [link]'s shared copy changed, without downloading it, see `ImportDownloadRemoteSource.checkSharedCopy`. */
    suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck

    /**
     * The picture a song names at [url], no larger than [maxSizeBytes], or why there is none; only a cancellation is
     * thrown. Asked only of public `https` hosts, see `ImportDownloadRemoteSource.downloadPicture`.
     */
    suspend fun downloadPicture(url: String, maxSizeBytes: Long): ImportDownload
}
