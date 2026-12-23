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
 * Reads the shared links mirror Campfire 6.2.0 left behind (`resources/upgrade-6.2.0`, written by that version's own
 * mirror), from before a share could leave its drawings out.
 */
class SharedLinksUpgradeFrom620Test {

    private val text = File(File(requireNotNull(javaClass.getResource("/upgrade-6.2.0")).toURI()), "preferences/shared-links.json").readText()

    @Test
    fun `the shared links 6_2_0 left behind include their drawings and are written back as 6_2_0 wrote them`() = runTest {
        val localSource = FakeSharedLinksLocalSource(mirror = text)
        val mirror = SharedLinksMirror(localSource, testEnvironment())
        val loaded = mirror.load()

        assertEquals(listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE), loaded.document.links.map { it.providerId })
        assertEquals(listOf(true, true), loaded.document.links.map { it.areDrawingsIncluded })
        mirror.saveWritten(sinceClear = mirror.clears(), revision = loaded.revision, document = loaded.document)

        fun linksOf(mirrorText: String?) = Json.parseToJsonElement(requireNotNull(mirrorText)).jsonObject.getValue("registry").jsonObject.getValue("links").jsonArray
        assertEquals(linksOf(text), linksOf(localSource.mirror))
    }
}
