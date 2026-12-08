/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Reads the shared links mirror Campfire 5.8.2 left behind (`resources/upgrade-5.8.2`, written by that version's own
 * mirror), from before an entry could name a service other than Dropbox.
 */
class SharedLinksUpgradeFrom582Test {

    private val fixture = File(requireNotNull(javaClass.getResource("/upgrade-5.8.2")).toURI())

    private val text = File(fixture, "preferences/shared-links.json").readText()

    @Test
    fun `the shared links 5_8_2 left behind are Dropbox links with the same addresses`() = runTest {
        val mirrored = SharedLinksMirror(FakeSharedLinksLocalSource(mirror = text), testEnvironment()).load()

        assertEquals("015f2a9c8d400000000004b1", mirrored.revision)
        assertEquals(listOf(SyncProviderId.DROPBOX, SyncProviderId.DROPBOX), mirrored.document.links.map { it.providerId })
        assertEquals(
            listOf(
                "1.song.hq4ztv7wnek3m2pa.AbCdEfGhIjKlMnOpQrStU.q8w7e6r5t4y3u2i1o0p9abcde.Hallelujah",
                "1.setlist.pk7rmd2xqsb5c6yz.BcDeFgHiJkLmNoPqRsTuV.a1s2d3f4g5h6j7k8l9z0qwert.Wedding",
            ),
            mirrored.document.links.map { it.toShare()?.link?.payload },
        )
        assertEquals(listOf(1, 0), mirrored.document.links.map { it.leftOutAttachments })
    }

    @Test
    fun `the shared links 5_8_2 left behind are written back as 5_8_2 wrote them`() = runTest {
        val localSource = FakeSharedLinksLocalSource(mirror = text)
        val mirror = SharedLinksMirror(localSource, testEnvironment())
        val loaded = mirror.load()

        mirror.saveWritten(sinceClear = mirror.clears(), revision = loaded.revision, document = loaded.document)

        fun linksOf(mirrorText: String?) = Json.parseToJsonElement(requireNotNull(mirrorText)).jsonObject.getValue("registry").jsonObject.getValue("links").jsonArray
        assertEquals(linksOf(text), linksOf(localSource.mirror))
    }
}
