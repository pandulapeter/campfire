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
 * The grammar of shared links, the one place that reads and writes them:
 *
 * ```
 * https://campfire-songbook.com/s/#1.<kind>.<shareId>.<fileId>.<rlkey>.<title>    (Dropbox)
 * https://campfire-songbook.com/s/#2.gdrive.<kind>.<shareId>.<fileId>.<title>     (Google Drive)
 * https://campfire-songbook.com/s/#2.site.<kind>.<name>.<title>                   (a file on the website itself)
 * https://campfire-songbook.com/app/#<payload>        (the web app)
 * campfire://s/<payload>                              (the landing page's buttons, with any query after it ignored)
 * <payload>                                           (the web shell, the Android install referrer)
 * ```
 *
 * The ids ride in the fragment so that no server ever logs them, and in a path in the scheme form because Android's
 * `intent://` syntax claims the `#`. The grammar is strict, since the parts end up in a download address: anything it
 * does not match is not a link. The website's landing page reads the same grammar with a hand-copied regex.
 *
 * Dropbox's links stay version 1, so that every released version keeps opening them; the others are version 2, which
 * the versions before it read as [SharedLink.FromNewerVersion] in every form and ask to be updated for. Version 2 names
 * where the file is, so a later version may add a place without a version of its own: a version 2 link of one this
 * version does not know is a newer version's too.
 */
object ShareLinks {

    /** The latest format this version reads; a link of a higher version is [SharedLink.FromNewerVersion]. */
    const val VERSION = 2

    /** Dropbox's format, which every released version reads. */
    internal const val DROPBOX_VERSION = 1

    /** The format that names where its file is: Google Drive's, the website's, and that of any place added after them. */
    internal const val PROVIDER_NAMING_VERSION = 2

    /** The landing page a shared link opens, with the payload in its fragment. */
    const val LANDING_PAGE = "https://campfire-songbook.com/s/"

    /** The website's folder of the zips it offers itself. */
    internal const val WEBSITE_FILES = "https://campfire-songbook.com/shared/"

    /** The most UTF-8 bytes of the title a link carries; a longer title is cut short on a character boundary. */
    const val MAX_TITLE_BYTES = 120

    /**
     * Anything longer is not a link, whatever it holds: pasted text is offered to [parse] whole, and this keeps the
     * regexes away from a page of it.
     */
    private const val MAX_ADDRESS_LENGTH = 4096

    /**
     * The forms a payload arrives in. The https forms take a query before the fragment, which the payload never uses,
     * because messengers append their own (`?fbclid=…`) to the links people send through them. The scheme form takes one
     * after the payload for the same reason: Facebook's browser on Android adds it to the address the landing page's
     * button opens. The host is matched whole, so a look-alike such as `campfire-songbook.com.example` is not taken for
     * it. Each form has a group of its own for the payload.
     */
    private val address = Regex("""https://campfire-songbook\.com/(?:s|app)/(?:\?[^#\s]*)?#(\S+)|campfire://s/([^?\s]+)(?:\?\S*)?|(\S+)""")

    /**
     * A version 1 payload. The title is percent-encoded UTF-8 with only the unreserved characters left bare, the `.`
     * excepted, since it separates the parts.
     */
    private val versionOnePayload = Regex(
        """1\.(song|setlist)\.([a-z2-7]{16})\.([A-Za-z0-9_-]{1,64})\.([A-Za-z0-9_-]{1,64})\.((?:[A-Za-z0-9_~-]|%[0-9A-Fa-f]{2})*)""",
    )

    /**
     * A version 2 payload of Google Drive, whose file id is all its download needs; the title is encoded as version 1's.
     */
    private val googleDrivePayload = Regex(
        """2\.gdrive\.(song|setlist)\.([a-z2-7]{16})\.([A-Za-z0-9_-]{20,64})\.((?:[A-Za-z0-9_~-]|%[0-9A-Fa-f]{2})*)""",
    )

    /**
     * A version 2 payload of a file on the website, named in words since the link is written by a person. The name is a
     * plain one, so it can never leave the folder the website keeps these files in.
     */
    private val websiteFilePayload = Regex(
        """2\.site\.(song|setlist)\.([a-z0-9][a-z0-9-]{0,63})\.((?:[A-Za-z0-9_~-]|%[0-9A-Fa-f]{2})*)""",
    )

    /** A version 2 payload naming a service: one this version does not know is a later version's. */
    private val providerNamingPayload = Regex("""2\.([a-z][a-z0-9]{0,15})\.[A-Za-z0-9._~%-]+""")

    /**
     * Any later version's payload, whose parts this version cannot know: only enough of it is checked to tell a link
     * from a newer Campfire from text that merely starts with a number.
     */
    private val laterVersionPayload = Regex("""([1-9][0-9]{0,5})\.[A-Za-z0-9._~%-]+""")

    /**
     * The addresses the app's link claims (the associated domain's `/s/` and the `campfire://s/` scheme) take in, the
     * ones too broken to [parse] included: those only bring the app to the front, never reach the file import, which
     * would report them as an unreadable file. Matched on the text, since the platforms' URL types disagree about the
     * path: iOS's `NSURL.path` gives the landing page's `/s/` as `/s`.
     */
    private val linkAddress = Regex("""(?:https://campfire-songbook\.com/|campfire://)s(?:[/?#]\S*)?""")

    /** Whether [address] is one the app's link claims bring in, a shared link or not, see [linkAddress]. */
    fun isLinkAddress(address: String) = linkAddress.matches(address.trim())

    /** Reads a shared link in any of its forms, or returns `null` for anything that is not one. */
    fun parse(address: String): SharedLink? {
        val trimmed = address.trim()
        if (trimmed.length > MAX_ADDRESS_LENGTH) return null
        val payload = this.address.matchEntire(trimmed)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() } ?: return null
        versionOnePayload.matchEntire(payload)?.let { match ->
            val (kind, shareId, fileId, rlkey, title) = match.destructured
            return SharedLink.CloudCopy(
                provider = SyncProviderId.DROPBOX,
                kind = SharedLinkKind.fromId(kind) ?: return null,
                shareId = shareId,
                parts = listOf(fileId, rlkey),
                title = decodeTitle(title) ?: return null,
            )
        }
        googleDrivePayload.matchEntire(payload)?.let { match ->
            val (kind, shareId, fileId, title) = match.destructured
            return SharedLink.CloudCopy(
                provider = SyncProviderId.GOOGLE_DRIVE,
                kind = SharedLinkKind.fromId(kind) ?: return null,
                shareId = shareId,
                parts = listOf(fileId),
                title = decodeTitle(title) ?: return null,
            )
        }
        websiteFilePayload.matchEntire(payload)?.let { match ->
            val (kind, name, title) = match.destructured
            return SharedLink.WebsiteFile(
                kind = SharedLinkKind.fromId(kind) ?: return null,
                name = name,
                title = decodeTitle(title) ?: return null,
            )
        }
        providerNamingPayload.matchEntire(payload)?.let { match ->
            return if (match.groupValues[1] in knownTokens) null else SharedLink.FromNewerVersion(PROVIDER_NAMING_VERSION)
        }
        val version = laterVersionPayload.matchEntire(payload)?.groupValues?.get(1)?.toInt() ?: return null
        return if (version > VERSION) SharedLink.FromNewerVersion(version) else null
    }

    /**
     * The link to a shared item in [provider]'s folder, with [title] cut to [MAX_TITLE_BYTES], or `null` if [parts] do
     * not fit the grammar: a link the app makes is always one it can read back. The parts are the provider's own, in the
     * order its folder answers them (`SharedLinkResult.Created`): Dropbox's file id and link key, Google Drive's file id.
     */
    fun create(
        provider: SyncProviderId,
        kind: SharedLinkKind,
        shareId: String,
        parts: List<String>,
        title: String,
    ) = payload(provider, kind, shareId, parts, title)?.let { parse(it) as? SharedLink.CloudCopy }

    /** Only [parse] makes a readable link, and only of a provider it writes. */
    internal fun payload(link: SharedLink.Readable) = when (link) {
        is SharedLink.CloudCopy -> checkNotNull(payload(link.provider, link.kind, link.shareId, link.parts, link.title))
        is SharedLink.WebsiteFile -> listOf(PROVIDER_NAMING_VERSION.toString(), WEBSITE_TOKEN, link.kind.id, link.name, encodeTitle(link.title)).joinToString(".")
    }

    private fun payload(
        provider: SyncProviderId,
        kind: SharedLinkKind,
        shareId: String,
        parts: List<String>,
        title: String,
    ) = when (provider) {
        SyncProviderId.DROPBOX -> listOf(DROPBOX_VERSION.toString(), kind.id, shareId)
        SyncProviderId.GOOGLE_DRIVE -> listOf(PROVIDER_NAMING_VERSION.toString(), GOOGLE_DRIVE_TOKEN, kind.id, shareId)
        else -> null
    }?.let { (it + parts + encodeTitle(title)).joinToString(".") }

    private fun encodeTitle(title: String): String {
        val bytes = title.encodeToByteArray()
        var end = minOf(bytes.size, MAX_TITLE_BYTES)
        // Backing off over continuation bytes cuts before the character the limit fell inside, never through it.
        if (end < bytes.size) {
            while (end > 0 && bytes[end].toInt() and 0xC0 == 0x80) end--
        }
        return buildString {
            for (index in 0 until end) {
                val byte = bytes[index].toInt() and 0xFF
                val char = byte.toChar()
                if (char.isUnreservedInTitle()) {
                    append(char)
                } else {
                    append('%')
                    append(HEX_DIGITS[byte shr 4])
                    append(HEX_DIGITS[byte and 0xF])
                }
            }
        }
    }

    private fun decodeTitle(encoded: String): String? {
        val bytes = ArrayList<Byte>(encoded.length)
        var index = 0
        while (index < encoded.length) {
            if (encoded[index] == '%') {
                bytes += encoded.substring(index + 1, index + 3).toInt(16).toByte()
                index += 3
            } else {
                bytes += encoded[index].code.toByte()
                index++
            }
        }
        if (bytes.size > MAX_TITLE_BYTES) return null
        return try {
            bytes.toByteArray().decodeToString(throwOnInvalidSequence = true).withoutInvisibleControls()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    /**
     * The title as a screen may show it: anyone can write a link, and a line break or a right-to-left override in its
     * title would break the line it is shown on or turn the text after it around. A control character becomes a space,
     * so that the words it parted stay apart; a format character goes, except the joiners that emoji sequences and some
     * scripts are written with.
     */
    private fun String.withoutInvisibleControls() = buildString {
        for (char in this@withoutInvisibleControls) {
            when {
                char.category == CharCategory.CONTROL -> append(' ')
                char.category == CharCategory.FORMAT && char != ZERO_WIDTH_NON_JOINER && char != ZERO_WIDTH_JOINER -> Unit
                else -> append(char)
            }
        }
    }

    private fun Char.isUnreservedInTitle() =
        this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9' || this == '-' || this == '_' || this == '~'

    private const val GOOGLE_DRIVE_TOKEN = "gdrive"
    private const val WEBSITE_TOKEN = "site"
    private val knownTokens = setOf(GOOGLE_DRIVE_TOKEN, WEBSITE_TOKEN)
    private const val HEX_DIGITS = "0123456789ABCDEF"
    private const val ZERO_WIDTH_NON_JOINER = '\u200C'
    private const val ZERO_WIDTH_JOINER = '\u200D'
}
