/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.followed

import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.FakeUserPreferencesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two devices of one user, each following links, over one cloud folder. */
class FollowedLinksStepTest {

    private val folder = FakeSyncProvider()
    private val phone = Device()
    private val tablet = Device()

    @Test
    fun `a link followed on one device is followed on the other and unfollowed with it`() = runTest {
        phone.repository.follow(FIRST_LINK)
        settleAll()
        assertEquals(listOf(FIRST_LINK), tablet.links)

        tablet.repository.unfollow(FIRST_LINK)
        tablet.run()
        phone.run()
        assertEquals(emptyList(), phone.links)
        assertEquals(emptyList(), tablet.links)
    }

    @Test
    fun `links followed on two devices before they met are on both`() = runTest {
        phone.repository.follow(FIRST_LINK)
        tablet.repository.follow(SECOND_LINK)
        settleAll()

        assertEquals(setOf(FIRST_LINK, SECOND_LINK), phone.links.toSet())
        assertEquals(setOf(FIRST_LINK, SECOND_LINK), tablet.links.toSet())
    }

    @Test
    fun `a link followed again after it was unfollowed elsewhere is followed`() = runTest {
        phone.repository.follow(FIRST_LINK)
        settleAll()
        tablet.repository.unfollow(FIRST_LINK)
        settleAll()

        phone.repository.follow(FIRST_LINK)
        settleAll()
        assertEquals(listOf(FIRST_LINK), tablet.links)
    }

    @Test
    fun `a link unfollowed elsewhere stays while it is read and goes once it is not`() = runTest {
        phone.repository.follow(FIRST_LINK)
        settleAll()
        phone.repository.open = setOf(FIRST_LINK)
        tablet.repository.unfollow(FIRST_LINK)
        settleAll()
        assertEquals(listOf(FIRST_LINK), phone.links)
        assertEquals(emptyList(), tablet.links)

        phone.repository.open = emptySet()
        phone.run()
        assertEquals(emptyList(), phone.links)
    }

    @Test
    fun `a list that is gone or damaged unfollows nothing`() = runTest {
        phone.repository.follow(FIRST_LINK)
        settleAll()

        folder.writeDocumentElsewhere(FollowedLinksDocument.FILE_NAME, "damaged".encodeToByteArray())
        phone.run()
        assertEquals(listOf(FIRST_LINK), phone.links)
        assertEquals(listOf(FIRST_LINK), inFolder())

        folder.documents.clear()
        phone.run()
        assertEquals(listOf(FIRST_LINK), phone.links)
        assertEquals(listOf(FIRST_LINK), inFolder())
    }

    @Test
    fun `a list of a newer Campfire is neither followed nor written over`() = runTest {
        val newer = """{"version": 9, "links": []}"""
        folder.writeDocumentElsewhere(FollowedLinksDocument.FILE_NAME, newer.encodeToByteArray())
        phone.repository.follow(FIRST_LINK)

        assertTrue(phone.run())
        assertEquals(listOf(FIRST_LINK), phone.links)
        assertEquals(newer, folder.documents.getValue(FollowedLinksDocument.FILE_NAME).first.decodeToString())
    }

    @Test
    fun `another device’s write in between is settled again and one that never ends is a failure`() = runTest {
        phone.repository.follow(FIRST_LINK)
        var writes = 1
        folder.onUploadDocument = { if (writes-- > 0) folder.writeDocumentElsewhere(FollowedLinksDocument.FILE_NAME, listOf(SECOND_LINK).document().encode().encodeToByteArray()) }
        assertTrue(phone.run())
        assertEquals(setOf(FIRST_LINK, SECOND_LINK), inFolder().toSet())

        tablet.repository.follow(FIRST_LINK)
        folder.documents.clear()
        writes = Int.MAX_VALUE
        assertFalse(tablet.run())
        assertEquals(listOf(FIRST_LINK), tablet.links)
    }

    @Test
    fun `a run with nothing new asks the folder for nothing`() = runTest {
        assertTrue(phone.run())
        assertEquals(0, folder.documentDownloadCount)
        phone.repository.follow(FIRST_LINK)
        phone.run()
        val downloads = folder.documentDownloadCount

        phone.run()
        assertEquals(downloads, folder.documentDownloadCount)
    }

    @Test
    fun `another account’s list joins what is followed here`() = runTest {
        phone.repository.follow(FIRST_LINK)
        phone.run()

        phone.step.forget()
        folder.writeDocumentElsewhere(FollowedLinksDocument.FILE_NAME, listOf(SECOND_LINK).document().encode().encodeToByteArray())
        phone.run()
        assertEquals(setOf(FIRST_LINK, SECOND_LINK), phone.links.toSet())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `only what is not settled yet asks for a run`() = runTest(UnconfinedTestDispatcher()) {
        var requests = 0
        backgroundScope.launch { phone.step.localChanges.collect { requests++ } }
        assertEquals(0, requests)
        phone.repository.follow(FIRST_LINK)
        assertEquals(1, requests)
        phone.run()
        assertEquals(1, requests)
        phone.repository.unfollow(FIRST_LINK)
        assertEquals(2, requests)
    }

    private suspend fun settleAll() {
        repeat(2) {
            phone.run()
            tablet.run()
        }
    }

    private fun inFolder(): List<SharedLink.CloudCopy> {
        val text = folder.documents.getValue(FollowedLinksDocument.FILE_NAME).first.decodeToString()
        return (FollowedLinksDocument.decode(text) as FollowedLinksDocument.Decoded.Readable).document.entries.mapNotNull { it.link }
    }

    private inner class Device {
        private val preferences = FakeUserPreferencesRepository()
        val repository = FakeFollowedRepository(preferences)
        val step = FollowedLinksStep(repository, preferences, Logger.Standard)
        val links get() = repository.links

        suspend fun run() = step.run(
            folder = folder,
            index = emptyMap(),
            documentRevisions = folder.documents.mapValues { it.value.second },
            sharedFiles = emptyList(),
        )
    }
}
