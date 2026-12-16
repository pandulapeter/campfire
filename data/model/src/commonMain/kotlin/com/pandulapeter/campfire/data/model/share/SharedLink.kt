/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.share

import com.pandulapeter.campfire.data.model.sync.SyncProviderId

/**
 * A link to a song or setlist shared from someone's Dropbox or Google Drive, or offered on Campfire's own website, as
 * [ShareLinks.parse] read it. Only [ShareLinks] makes one, so every instance passed the link grammar.
 */
sealed interface SharedLink {

    /** The link format's version, at most [ShareLinks.VERSION] for a link this version of Campfire can open. */
    val version: Int

    /**
     * A link in the format this version reads.
     *
     * Every part is validated, and [downloadUrl] is built from them rather than taken from the link, so a crafted link
     * cannot point the app at another host.
     */
    sealed interface Readable : SharedLink {

        val kind: SharedLinkKind

        /** The title the item had when it was shared, for display only. */
        val title: String

        /**
         * What an import of this link is remembered by (`UserPreferences.sharedLinkImports`): Dropbox's file id bare, as
         * versions before Google Drive stored it, and any other's qualified by where it is (`gdrive:<id>`,
         * `site:<name>`), so that the ids of two places can never meet.
         */
        val importKey: String

        /** The link's part after the `#` of [landingUrl], or after `campfire://s/`. */
        val payload get() = ShareLinks.payload(this)

        /** The address people are given: the website's landing page, which works with or without Campfire installed. */
        val landingUrl get() = "${ShareLinks.LANDING_PAGE}#$payload"

        /**
         * The shared file's direct download, which answers 403 or 404 rather than a page once the link is gone. Google
         * Drive's needs an API key, [googleDriveApiKey]: that of the "Campfire Links" project, whose quota link downloads
         * spend, so that a link opened by many cannot take sync down. Opening one needs no account.
         */
        fun downloadUrl(googleDriveApiKey: String): String
    }

    /**
     * A link to the copy in the folder of the person who shared it.
     *
     * @param provider The service whose folder holds the shared copy: [SyncProviderId.DROPBOX] or
     *   [SyncProviderId.GOOGLE_DRIVE].
     * @param parts What the service's download needs, in its own order: Dropbox's file id and link key, Google Drive's
     *   file id.
     */
    @ConsistentCopyVisibility
    data class CloudCopy internal constructor(
        val provider: SyncProviderId,
        override val kind: SharedLinkKind,
        val shareId: String,
        val parts: List<String>,
        override val title: String,
    ) : Readable {
        override val version get() = if (provider == SyncProviderId.DROPBOX) ShareLinks.DROPBOX_VERSION else ShareLinks.PROVIDER_NAMING_VERSION

        /** The shared file's id in its service, the first of [parts] for every service. */
        val fileId get() = parts.first()

        override val importKey get() = if (provider == SyncProviderId.DROPBOX) fileId else "$GOOGLE_DRIVE_IMPORT_PREFIX$fileId"

        /** Google Drive's API, never its `uc` or `usercontent` pages, which answer a page or no CORS. */
        override fun downloadUrl(googleDriveApiKey: String) = when (provider) {
            SyncProviderId.DROPBOX -> "https://dl.dropboxusercontent.com/scl/fi/$fileId/$shareId.zip?rlkey=${parts[1]}&dl=1"
            else -> "https://www.googleapis.com/drive/v3/files/$fileId?alt=media&key=$googleDriveApiKey"
        }

        private companion object {
            const val GOOGLE_DRIVE_IMPORT_PREFIX = "gdrive:"
        }
    }

    /**
     * A link to a file Campfire's own website offers everyone. No app makes one: it is written by hand, with the file.
     *
     * @param name The file's name on the website, without its extension.
     */
    @ConsistentCopyVisibility
    data class WebsiteFile internal constructor(
        override val kind: SharedLinkKind,
        val name: String,
        override val title: String,
    ) : Readable {
        override val version get() = ShareLinks.PROVIDER_NAMING_VERSION

        override val importKey get() = "$IMPORT_PREFIX$name"

        override fun downloadUrl(googleDriveApiKey: String) = "${ShareLinks.WEBSITE_FILES}$name.zip"

        private companion object {
            const val IMPORT_PREFIX = "site:"
        }
    }

    /**
     * A link a later version of Campfire made, in a format this one cannot read: the recipient is told to update rather
     * than that the link is broken. Nothing past its version is known.
     */
    @ConsistentCopyVisibility
    data class FromNewerVersion internal constructor(
        override val version: Int,
    ) : SharedLink
}
