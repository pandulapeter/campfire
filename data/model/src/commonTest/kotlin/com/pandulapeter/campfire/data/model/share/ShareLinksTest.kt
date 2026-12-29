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
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareLinksTest {

    private val link = assertNotNull(
        ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SETLIST,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"),
            title = "Summer gig",
        ),
    )

    private val driveLink = assertNotNull(
        ShareLinks.create(
            provider = SyncProviderId.GOOGLE_DRIVE,
            kind = SharedLinkKind.SONG,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf(DRIVE_FILE_ID),
            title = "Wonderwall",
        ),
    )

    @Test
    fun `a link reads back from the landing page`() {
        assertEquals(link, ShareLinks.parse(link.landingUrl))
    }

    @Test
    fun `the landing page carries the payload in its fragment`() {
        assertEquals(
            "https://campfire-songbook.com/s/#1.setlist.k3jq7abcdz2m5x6y.abc123def456ghi789jkl.a1b2c3d4e5f6g7h8i9j0k1l2m.Summer%20gig",
            link.landingUrl,
        )
    }

    @Test
    fun `a link reads back from the web app and the scheme and the bare payload`() {
        assertEquals(link, ShareLinks.parse("https://campfire-songbook.com/app/#${link.payload}"))
        assertEquals(link, ShareLinks.parse("campfire://s/${link.payload}"))
        assertEquals(link, ShareLinks.parse(link.payload))
    }

    @Test
    fun `a messenger’s query before the fragment is ignored`() {
        assertEquals(link, ShareLinks.parse("https://campfire-songbook.com/s/?fbclid=IwAR0abc#${link.payload}"))
    }

    @Test
    fun `the query Facebook’s browser adds to the scheme is ignored`() {
        assertEquals(link, ShareLinks.parse("campfire://s/${link.payload}?fbclid=IwSU9FWAWW_abc-1"))
        assertTrue(ShareLinks.isLinkAddress("campfire://s/${link.payload}?fbclid=IwSU9FWAWW_abc-1"))
        assertNull(ShareLinks.parse("campfire://s/?fbclid=IwSU9FWAWW_abc-1"))
        assertNull(ShareLinks.parse("${link.payload}?fbclid=IwSU9FWAWW_abc-1"))
    }

    @Test
    fun `surrounding whitespace is ignored`() {
        assertEquals(link, ShareLinks.parse("  ${link.landingUrl}\n"))
    }

    @Test
    fun `the download is built from the parts on Dropbox’s direct host`() {
        assertEquals(
            "https://dl.dropboxusercontent.com/scl/fi/abc123def456ghi789jkl/k3jq7abcdz2m5x6y.zip?rlkey=a1b2c3d4e5f6g7h8i9j0k1l2m&dl=1",
            link.downloadUrl(googleDriveApiKey = "unused"),
        )
    }

    @Test
    fun `a Dropbox link stays version 1 and is remembered by its bare file id`() {
        assertEquals(1, link.version)
        assertEquals(SyncProviderId.DROPBOX, link.provider)
        assertEquals("abc123def456ghi789jkl", link.importKey)
    }

    @Test
    fun `a Google Drive link is version 2 and names its service`() {
        assertEquals("https://campfire-songbook.com/s/#2.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.Wonderwall", driveLink.landingUrl)
        assertEquals(2, driveLink.version)
        assertEquals(SyncProviderId.GOOGLE_DRIVE, driveLink.provider)
        assertEquals(DRIVE_FILE_ID, driveLink.fileId)
    }

    @Test
    fun `a Google Drive link reads back in every form`() {
        listOf(
            driveLink.landingUrl,
            "https://campfire-songbook.com/app/#${driveLink.payload}",
            "https://campfire-songbook.com/s/?fbclid=IwAR0abc#${driveLink.payload}",
            "campfire://s/${driveLink.payload}",
            driveLink.payload,
        ).forEach { assertEquals(driveLink, ShareLinks.parse(it), it) }
    }

    @Test
    fun `a Google Drive link downloads from Drive’s API with the given key and is remembered apart from Dropbox’s`() {
        assertEquals("https://www.googleapis.com/drive/v3/files/$DRIVE_FILE_ID?alt=media&key=links-key", driveLink.downloadUrl(googleDriveApiKey = "links-key"))
        assertEquals("gdrive:$DRIVE_FILE_ID", driveLink.importKey)
    }

    @Test
    fun `a Google Drive link’s title survives the round trip as a Dropbox link’s does`() {
        val title = "Ünnep — 🔥 campfire 1.2.3"
        val created = assertNotNull(
            ShareLinks.create(provider = SyncProviderId.GOOGLE_DRIVE, kind = SharedLinkKind.SETLIST, shareId = "k3jq7abcdz2m5x6y", parts = listOf(DRIVE_FILE_ID), title = title),
        )
        assertEquals(title, (ShareLinks.parse(created.landingUrl) as SharedLink.Readable).title)
    }

    @Test
    fun `parts Google Drive’s link does not fit the grammar with make no link`() {
        fun drive(parts: List<String>, shareId: String = "k3jq7abcdz2m5x6y") =
            ShareLinks.create(provider = SyncProviderId.GOOGLE_DRIVE, kind = SharedLinkKind.SONG, shareId = shareId, parts = parts, title = "t")
        assertNull(drive(listOf("a".repeat(19))))
        assertNull(drive(listOf("a".repeat(65))))
        assertNull(drive(listOf("$DRIVE_FILE_ID.x")))
        assertNull(drive(listOf("$DRIVE_FILE_ID/../x")))
        assertNull(drive(listOf(DRIVE_FILE_ID, "rlkey")))
        assertNull(drive(emptyList()))
        assertNull(drive(listOf(DRIVE_FILE_ID), shareId = "short"))
        assertNull(ShareLinks.create(provider = SyncProviderId("onedrive"), kind = SharedLinkKind.SONG, shareId = "k3jq7abcdz2m5x6y", parts = listOf(DRIVE_FILE_ID), title = "t"))
    }

    @Test
    fun `a crafted Google Drive payload is no link`() {
        listOf(
            "2.gdrive.song.k3jq7abcdz2m5x6y.${"a".repeat(19)}.t",
            "2.gdrive.song.k3jq7abcdz2m5x6y.${"a".repeat(65)}.t",
            "2.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID",
            "2.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.t.extra",
            "2.gdrive.playlist.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.t",
            "2.gdrive.song.K3JQ7ABCDZ2M5X6Y.$DRIVE_FILE_ID.t",
            "2.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID+.t",
            "2.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.a%zz",
            "2.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.%FF%FE",
            "2.GDRIVE.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.t",
            "1.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.t",
        ).forEach { assertNull(ShareLinks.parse(it), it) }
    }

    @Test
    fun `a link to a file on the website reads back in every form`() {
        val siteLink = SharedLink.WebsiteFile(kind = SharedLinkKind.SETLIST, name = "christmas", title = "Christmas by the Campfire")
        assertEquals("https://campfire-songbook.com/s/#2.site.setlist.christmas.Christmas%20by%20the%20Campfire", siteLink.landingUrl)
        listOf(
            siteLink.landingUrl,
            "https://campfire-songbook.com/app/#${siteLink.payload}",
            "https://campfire-songbook.com/s/?fbclid=IwAR0abc#${siteLink.payload}",
            "campfire://s/${siteLink.payload}",
            siteLink.payload,
        ).forEach { assertEquals(siteLink, ShareLinks.parse(it), it) }
    }

    @Test
    fun `a file on the website downloads from its folder there and is remembered by its name`() {
        val siteLink = ShareLinks.parse("2.site.song.silent-night.Silent%20Night") as SharedLink.Readable
        assertEquals("https://campfire-songbook.com/shared/silent-night.zip", siteLink.downloadUrl(googleDriveApiKey = "unused"))
        assertEquals("site:silent-night", siteLink.importKey)
        assertEquals(2, siteLink.version)
    }

    @Test
    fun `a crafted website payload is no link`() {
        listOf(
            "2.site.setlist.christmas",
            "2.site.setlist..t",
            "2.site.setlist.-christmas.t",
            "2.site.setlist.Christmas.t",
            "2.site.setlist.christmas/../x.t",
            "2.site.setlist.%2E%2E%2Fapp.t",
            "2.site.setlist.christmas.2026.t",
            "2.site.setlist.${"a".repeat(65)}.t",
            "2.site.playlist.christmas.t",
            "2.site.setlist.christmas.%FF%FE",
        ).forEach { assertNull(ShareLinks.parse(it), it) }
    }

    @Test
    fun `a version 2 link of a service this version does not know is a newer version’s`() {
        assertEquals(SharedLink.FromNewerVersion(2), ShareLinks.parse("https://campfire-songbook.com/s/#2.onedrive.song.k3jq7abcdz2m5x6y.abc.t"))
        assertEquals(SharedLink.FromNewerVersion(3), ShareLinks.parse("campfire://s/3.gdrive.song.k3jq7abcdz2m5x6y.$DRIVE_FILE_ID.t"))
    }

    @Test
    fun `the versions before Google Drive read its links as a newer version’s in every form`() {
        listOf(
            driveLink.landingUrl,
            "https://campfire-songbook.com/app/#${driveLink.payload}",
            "campfire://s/${driveLink.payload}",
            driveLink.payload,
        ).forEach { address ->
            val payload = assertNotNull(RELEASED_ADDRESS.matchEntire(address), address).groupValues[1]
            assertFalse(RELEASED_VERSION_ONE.matches(payload), address)
            assertEquals("2", assertNotNull(RELEASED_LATER_VERSION.matchEntire(payload), address).groupValues[1])
        }
    }

    @Test
    fun `a song link keeps its kind`() {
        val song = assertNotNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("f", "r"),
            title = "Wonderwall",
        ))
        assertEquals(SharedLinkKind.SONG, (ShareLinks.parse(song.landingUrl) as SharedLink.Readable).kind)
    }

    @Test
    fun `a title with every kind of character survives the round trip`() = HardName.entries.map { it.text }.plus("A.B.C. 1.2.3").forEach { title ->
        val created = assertNotNull(songLink(title), title)
        // A zero width space is no part of a title, and a long title is cut.
        val shown = title.replace("\u200B", "")
        if (title.encodeToByteArray().size <= ShareLinks.MAX_TITLE_BYTES) assertEquals(shown, created.title) else assertTrue(shown.startsWith(created.title), title)
        assertEquals(created, ShareLinks.parse(created.landingUrl), title)
        assertEquals(6, created.payload.split('.').size, title)
    }

    @Test
    fun `a title holding what no title should is still a link that reads back as it was made`() = HardText.entries.forEach { title ->
        val created = assertNotNull(songLink(title.text), title.name)
        assertEquals(created, ShareLinks.parse(created.landingUrl), title.name)
        assertTrue(created.title.none { it < ' ' }, title.name)
    }

    private fun songLink(title: String) = ShareLinks.create(
        provider = SyncProviderId.DROPBOX,
        kind = SharedLinkKind.SONG,
        shareId = "k3jq7abcdz2m5x6y",
        parts = listOf("f", "r"),
        title = title,
    )

    @Test
    fun `a long title is cut on a character boundary`() {
        val title = "é".repeat(100)
        val created = assertNotNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SETLIST,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("f", "r"),
            title = title,
        ))
        assertEquals("é".repeat(60), created.title)
        val emoji = "a" + "🔥".repeat(40)
        val cut = assertNotNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SETLIST,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("f", "r"),
            title = emoji,
        ))
        assertEquals("a" + "🔥".repeat(29), cut.title)
    }

    @Test
    fun `control characters in a title become spaces and format characters other than the joiners go`() {
        fun titleOf(encoded: String) = (ShareLinks.parse("1.song.k3jq7abcdz2m5x6y.f.r.$encoded") as SharedLink.Readable).title
        assertEquals("one two", titleOf("one%0Atwo"))
        assertEquals("tab here", titleOf("tab%09here"))
        assertEquals("evil", titleOf("%E2%80%AEevil"))
        assertEquals("a b", titleOf("a%E2%80%8B%20b"))
        assertEquals("👨\u200D👩\u200D👧", titleOf("%F0%9F%91%A8%E2%80%8D%F0%9F%91%A9%E2%80%8D%F0%9F%91%A7"))
        assertEquals("tab here", assertNotNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("f", "r"),
            title = "tab\there",
        )).title)
    }

    @Test
    fun `lowercase escapes are read too`() {
        val parsed = ShareLinks.parse("1.song.k3jq7abcdz2m5x6y.f.r.caf%c3%a9") as SharedLink.Readable
        assertEquals("café", parsed.title)
    }

    @Test
    fun `a later version is told apart from a broken link`() {
        assertEquals(SharedLink.FromNewerVersion(3), ShareLinks.parse("https://campfire-songbook.com/s/#3.anything.new-here"))
        assertEquals(SharedLink.FromNewerVersion(15), ShareLinks.parse("campfire://s/15.x"))
    }

    @Test
    fun `parts the Dropbox link does not fit the grammar with make no link`() {
        assertNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("a".repeat(65), "r"),
            title = "t",
        ))
        assertNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("f", "r/../x"),
            title = "t",
        ))
        assertNull(ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "short",
            parts = listOf("f", "r"),
            title = "t",
        ))
    }

    @Test
    fun `every address the link claims bring in is told from a file - a broken link included`() {
        listOf(
            link.landingUrl,
            "https://campfire-songbook.com/s/",
            "https://campfire-songbook.com/s",
            "https://campfire-songbook.com/s#${link.payload}",
            "https://campfire-songbook.com/s/?fbclid=abc#${link.payload}",
            "https://campfire-songbook.com/s/#1.setlist.cut-short",
            "campfire://s/${link.payload}",
            "campfire://s",
        ).forEach { assertTrue(ShareLinks.isLinkAddress(it), it) }
        listOf(
            "",
            "file:///private/var/mobile/Documents/Inbox/s",
            "https://campfire-songbook.com/",
            "https://campfire-songbook.com/songs/",
            "https://campfire-songbook.com/app/#${link.payload}",
            "https://campfire-songbook.com.example/s/",
            "campfire://oauth?code=abc123",
        ).forEach { assertFalse(ShareLinks.isLinkAddress(it), it) }
    }

    @Test
    fun `anything else is not a link`() {
        val payload = link.payload
        listOf(
            "",
            "   ",
            "https://campfire-songbook.com/s/#",
            "campfire://s/",
            "https://example.com/s/#$payload",
            "http://campfire-songbook.com/s/#$payload",
            "https://campfire-songbook.com.example/s/#$payload",
            "https://evil.campfire-songbook.com/s/#$payload",
            "https://campfire-songbook.com:443/s/#$payload",
            "https://campfire-songbook.com/x/#$payload",
            "https://campfire-songbook.com/s/$payload",
            "https://campfire-songbook.com/s/#$payload#",
            "https://campfire-songbook.com/s/#$payload extra words",
            "campfire://oauth?code=abc123",
            "campfire://s/#$payload",
            "campfire://x/$payload",
            "0.setlist.k3jq7abcdz2m5x6y.f.r.t",
            "01.setlist.k3jq7abcdz2m5x6y.f.r.t",
            "v1.setlist.k3jq7abcdz2m5x6y.f.r.t",
            "1.playlist.k3jq7abcdz2m5x6y.f.r.t",
            "1.setlist.k3jq7abcdz2m5x6y.f.r",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.t.extra",
            "1.setlist.k3jq7abcdz2m5x6y..r.t",
            "1.setlist.k3jq7abcdz2m5x6y.f..t",
            "1.setlist.K3JQ7ABCDZ2M5X6Y.f.r.t",
            "1.setlist.k3jq7abcdz2m5x61.f.r.t",
            "1.setlist.k3jq7abcdz2m5x6.f.r.t",
            "1.setlist.k3jq7abcdz2m5x6yy.f.r.t",
            "1.setlist.k3jq7abcdz2m5x6y.f+.r.t",
            "1.setlist.k3jq7abcdz2m5x6y.f.r%2F.t",
            "1.setlist.k3jq7abcdz2m5x6y.${"f".repeat(65)}.r.t",
            "1.setlist.k3jq7abcdz2m5x6y.f.${"r".repeat(65)}.t",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.a b",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.a%2",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.a%zz",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.${"a".repeat(121)}",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.%C3",
            "1.setlist.k3jq7abcdz2m5x6y.f.r.%FF%FE",
            "2",
            "2.",
            "2.a b",
            "Summer gig",
            "https://campfire-songbook.com/s/#$payload".repeat(100),
        ).forEach { address ->
            assertNull(ShareLinks.parse(address), address)
        }
    }

    private companion object {
        const val DRIVE_FILE_ID = "1aBcD_eFgHiJkLmNoPqRsTuVwXyZ-0123"

        /** The grammar of the versions released before Google Drive, which their users keep until they update. */
        val RELEASED_ADDRESS = Regex("""(?:https://campfire-songbook\.com/(?:s|app)/(?:\?[^#\s]*)?#|campfire://s/)?(\S+)""")
        val RELEASED_VERSION_ONE = Regex(
            """1\.(song|setlist)\.([a-z2-7]{16})\.([A-Za-z0-9_-]{1,64})\.([A-Za-z0-9_-]{1,64})\.((?:[A-Za-z0-9_~-]|%[0-9A-Fa-f]{2})*)""",
        )
        val RELEASED_LATER_VERSION = Regex("""([1-9][0-9]{0,5})\.[A-Za-z0-9._~%-]+""")
    }
}
