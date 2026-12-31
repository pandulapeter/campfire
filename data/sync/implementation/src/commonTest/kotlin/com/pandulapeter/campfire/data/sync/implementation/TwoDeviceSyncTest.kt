/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferences
import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesDocument
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksEntry
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksJournal
import com.pandulapeter.campfire.data.sync.implementation.shared.mirrorOf
import com.pandulapeter.campfire.data.sync.implementation.run.folded
import com.pandulapeter.campfire.data.sync.implementation.shared.setlistDocument
import com.pandulapeter.campfire.data.sync.implementation.shared.sharedEntry
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.sync.implementation.merge.FolderDocumentJson
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Two devices taking turns against one cloud folder, each run seeing what the other device's did, through the real
 * engine and the real preferences merge, on every cloud a subclass names. Each test ends with another round on both
 * devices that must change nothing.
 */
abstract class TwoDeviceSyncTest {

    /** The cloud of a test, on the test's scheduler. */
    internal abstract fun TestScope.newCloud(): TestCloud

    /** Another service, which a device moves its library to. */
    internal abstract fun TestScope.otherCloud(): TestCloud

    internal lateinit var cloud: TestCloud
        private set

    internal fun cloudTest(body: suspend TestScope.() -> Unit): TestResult = runTest {
        cloud = newCloud()
        body()
    }

    @Test
    fun `a song created on one device reaches the other and an edit made there comes back`() = cloudTest {
        val a = Device(shared())
        val b = Device()
        a.sync(cloud)
        b.sync(cloud)
        a.library.files[song(4)] = "New".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        assertEquals("New", b.contents["song_4.cho"])
        b.library.files[song(4)] = "Edited on B".encodeToByteArray()
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() + ("song_4.cho" to "Edited on B")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a style saved on one device reaches the other in its own folder and its deletion follows`() = cloudTest {
        val style = SyncKey(kind = LibraryCollections.STYLES, name = "folk.style")
        val (a, b) = devicesInStep()
        a.library.files[style] = "{x_campfire_start_of_style: label=\"Folk\"}".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        assertEquals("{x_campfire_start_of_style: label=\"Folk\"}", b.contents["folk.style"])
        assertTrue(cloud.view().files.any { it.first == style }, "The style in the cloud folder's styles")
        b.library.files[style] = "{x_campfire_start_of_style: label=\"Folk\" time=\"3/4\"}".encodeToByteArray()
        b.sync(cloud)
        a.sync(cloud)
        assertEverywhere(sharedContents() + ("folk.style" to "{x_campfire_start_of_style: label=\"Folk\" time=\"3/4\"}"), a, b)

        a.library.files -= style
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a renamed style arrives on the other device as one style`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(FOLK_STYLE to FOLK.encodeToByteArray()))
        a.library.files -= FOLK_STYLE
        a.library.files[WALTZ_STYLE] = WALTZ.encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("waltz.style" to WALTZ), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a style edited differently on both devices gets one conflict copy everywhere`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(FOLK_STYLE to FOLK.encodeToByteArray()))
        a.library.files[FOLK_STYLE] = "$FOLK{x_campfire_track: bass: R . . .}".encodeToByteArray()
        b.library.files[FOLK_STYLE] = "$FOLK{x_campfire_track: pad: ~}".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() +
            ("folk.style" to "$FOLK{x_campfire_track: pad: ~}") +
            ("folk (2).style" to "$FOLK{x_campfire_track: bass: R . . .}")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit on one device beats a deletion of the same style on the other`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(FOLK_STYLE to FOLK.encodeToByteArray(), WALTZ_STYLE to WALTZ.encodeToByteArray()))
        // Both ways round at once, as for songs: one edit reaches the folder before its deletion does, the other after.
        a.library.files[FOLK_STYLE] = "$FOLK{x_campfire_track: bass: R . . .}".encodeToByteArray()
        b.library.files -= FOLK_STYLE
        a.library.files -= WALTZ_STYLE
        b.library.files[WALTZ_STYLE] = "$WALTZ{x_campfire_track: pad: ~}".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() +
            ("folk.style" to "$FOLK{x_campfire_track: bass: R . . .}") +
            ("waltz.style" to "$WALTZ{x_campfire_track: pad: ~}")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song deleted on one device is deleted on the other and stays deleted`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files -= song(1)
        a.sync(cloud)
        b.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() - "song_1.cho", a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song put back after its deletion reached the other device reaches it again`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.sync(cloud)
        b.sync(cloud)
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song put back after a run cut off once its deletion was sent is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.syncCutOffOnceAWriteLands()
        assertTrue(cloud.view().files.none { it.first == song(1) }, "The deletion landed")
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song put back once another device saved a different one under its name is kept beside it`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.syncCutOffOnceAWriteLands()
        b.sync(cloud)
        b.library.files[song(1)] = "Another song".encodeToByteArray()
        b.sync(cloud)
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Another song") + ("song_1 (2).cho" to "Song 1"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song imported again after sync deleted it is kept though the index predates its deletion`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.sync(cloud)
        b.sync(cloud)
        assertNull(b.library.files[song(1)])
        b.killed(OLDEST_INDEX)
        b.library.files[song(1)] = content
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song put back over one whose upload landed unanswered is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.library.files[song(1)] = "Another song".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        a.library.files -= song(1)
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertTrue("Song 1" in a.contents.values, "The song put back is on device A: ${a.contents}")
        assertEverywhere(a.contents, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a text changed back once its edit landed unanswered is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        // Another device may have typed the same edit, so the one taken back is kept as a copy.
        assertEverywhere(sharedContents() + ("song_1 (2).cho" to "An edit"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a text changed back is kept though the run to send it again is cut off too`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        a.library.files[song(1)] = content
        a.syncCutOffBeforeAWriteLands()
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1 (2).cho" to "An edit"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a full account leaves nothing behind of an edit taken back`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.library.files[song(2)] = "Another edit".encodeToByteArray()
        cloud.onUpload = { key ->
            // Under way when the other one is refused.
            if (key == song(1)) delay(1.seconds)
            throw SyncRemoteStorageFullException("Full")
        }
        assertFailsWith<SyncRemoteStorageFullException> { a.attempt(cloud, SyncDeletionPolicy.ASK) }
        a.library.files[song(1)] = content
        a.library.files[song(2)] = "Song 2".encodeToByteArray()
        a.sync(cloud)
        cloud.onUpload = {}
        b.library.files[song(1)] = "Corrected".encodeToByteArray()
        b.library.files -= song(2)
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() - "song_2.cho" + ("song_1.cho" to "Corrected"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song renamed in a full account keeps its old name everywhere else until there is room`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song(4)] = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.library.files[song(5)] = "Song 5".encodeToByteArray()
        cloud.onUpload = { key ->
            // The renamed song would fit, but what does not is refused first.
            if (key == song(4)) delay(1.seconds) else throw SyncRemoteStorageFullException("Full")
        }
        assertFailsWith<SyncRemoteStorageFullException> { a.attempt(cloud, SyncDeletionPolicy.ASK) }
        b.sync(cloud)
        assertEquals("Song 1", b.contents["song_1.cho"])
        cloud.onUpload = {}
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() - "song_1.cho" + ("song_4.cho" to "Song 1") + ("song_5.cho" to "Song 5"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit taken back unsent is kept for the device whose user typed the same`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.syncCutOffBeforeAWriteLands()
        a.library.files[song(1)] = content
        b.library.files[song(1)] = "An edit".encodeToByteArray()
        b.sync(cloud)
        val c = Device()
        c.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)
        c.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1 (2).cho" to "An edit"), a, b)
        assertEquals(a.contents, c.contents)
        assertConverges(a, b)
    }

    @Test
    fun `a setlist only given its day by a run cut off takes another device’s edit and keeps no copy`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(GIG to "songs:song_1".encodeToByteArray()))
        a.library.files[GIG] = "date:2026-11-01;songs:song_1".encodeToByteArray()
        a.syncCutOffBeforeAWriteLands()
        b.library.files[GIG] = "songs:song_3".encodeToByteArray()
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + (GIG.name to "songs:song_3"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit the service refuses leaves nothing behind once it is taken back`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        val refusing: suspend (SyncKey) -> Unit = { key -> if (key == song(1)) throw Exception("Refused") }
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        cloud.onUpload = refusing
        a.sync(cloud)
        a.library.files[song(1)] = content
        cloud.onUpload = {}
        b.library.files[song(1)] = "Corrected".encodeToByteArray()
        b.sync(cloud)
        cloud.onUpload = refusing
        a.sync(cloud)
        cloud.onUpload = {}

        assertEverywhere(sharedContents() + ("song_1.cho" to "Corrected"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit taken back that a run cut off had not come to takes another device’s and keeps no copy`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        b.library.files[song(2)] = "Another edit".encodeToByteArray()
        b.sync(cloud)
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        cloud.onRequest = { request -> if (request.key == song(2)) throw SyncNetworkException("Offline") }
        assertFailsWith<SyncNetworkException> { a.attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onRequest = {}
        a.library.files[song(1)] = content
        b.library.files[song(1)] = "Corrected".encodeToByteArray()
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Corrected") + ("song_2.cho" to "Another edit"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a setlist changed back with another day once its edit was sent is kept beside another device’s edit`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(GIG to "songs:song_1".encodeToByteArray()))
        a.library.files[GIG] = "songs:song_2".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        b.sync(cloud)
        b.library.files[GIG] = "songs:song_3".encodeToByteArray()
        b.sync(cloud)
        a.library.files[GIG] = "date:2026-11-01;songs:song_1".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)

        assertTrue("date:2026-11-01;songs:song_1" in a.contents.values, "The setlist changed back is on device A: ${a.contents}")
        assertEverywhere(a.contents, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit carried on once it landed unanswered twice makes no copy of what was sent`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        a.library.files[song(1)] = "An edit, carried on".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        a.killed(OLDEST_INDEX)
        a.library.files[song(1)] = "An edit, carried on, done".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "An edit, carried on, done"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a text changed back once its edit landed unanswered is kept beside what another device made of that edit`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        b.sync(cloud)
        b.library.files[song(1)] = "An edit of the edit".encodeToByteArray()
        b.sync(cloud)
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1 (2).cho" to "An edit of the edit"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a text changed back once its edit landed unanswered is kept where another device deleted the song`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.syncCutOffOnceAWriteLands()
        b.sync(cloud)
        b.library.files -= song(1)
        b.sync(cloud)
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a deletion undone before a run heard of it takes another device’s edit of the song`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        b.library.files[song(1)] = "Corrected".encodeToByteArray()
        b.sync(cloud)
        a.library.files -= song(1)
        a.library.files[song(1)] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Corrected"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a deletion undone before a run heard of it takes the day another device gave the setlist`() = cloudTest {
        val (a, b) = devicesInStep(mapOf(GIG to "date:2026-10-01;Gig".encodeToByteArray()))
        val content = a.library.files.getValue(GIG)
        b.library.files[GIG] = "date:2026-10-08;Gig".encodeToByteArray()
        b.sync(cloud)
        a.library.files -= GIG
        a.library.files[GIG] = content
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + (GIG.name to "date:2026-10-08;Gig"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an import that stops early leaves the other songs it announced to the device that holds them`() = cloudTest {
        val (a, b) = devicesInStep()
        val arriving = (4..9).associate { song(it) to "Song $it".encodeToByteArray() }
        b.library.files += arriving
        b.sync(cloud)
        a.library.createdFiles.announce(arriving.keys)
        a.library.files[song(4)] = arriving.getValue(song(4))
        a.sync(cloud)
        b.library.files -= song(8)
        b.library.files -= song(9)
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + (4..7).associate { "song_$it.cho" to "Song $it" }, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song a run brings down before the import that announced it is deleted with the other device’s`() = cloudTest {
        val (a, b) = devicesInStep()
        b.library.files[song(4)] = "Song 4".encodeToByteArray()
        b.sync(cloud)
        cloud.onRequest = { request -> if (request.key == song(4)) a.library.createdFiles.announce(listOf(song(4))) }
        a.sync(cloud)
        cloud.onRequest = {}
        b.library.files -= song(4)
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song put back over one that a killed run brought another device is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = b.library.files.getValue(song(1))
        b.library.files -= song(1)
        b.library.files[song(1)] = "Another song".encodeToByteArray()
        b.sync(cloud)
        a.sync(cloud)
        a.killed(OLDEST_INDEX)
        b.library.files -= song(1)
        b.library.files[song(1)] = content
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertTrue("Song 1" in a.contents.values, "The song put back is on device A: ${a.contents}")
        assertEverywhere(a.contents, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a setlist put back while the run after one cut off goes is kept beside another device’s`() = cloudTest {
        putBackDuringRunAfterCutOff(GIG) { it == GIG }
    }

    @Test
    fun `a song put back while the run after one cut off has not come to it is kept beside another device’s`() = cloudTest {
        // More songs come down than are fetched at once, so that the last ones wait.
        putBackDuringRunAfterCutOff(song(40), new = (10..39).map(::song)) { it in (10..39).map(::song) }
    }

    /** Device A's user deletes [key] after a run cut off, and puts it back as its next run asks for the first file that [isDue], over B's version. */
    private suspend fun putBackDuringRunAfterCutOff(key: SyncKey, new: List<SyncKey> = emptyList(), isDue: (SyncKey) -> Boolean) {
        val (a, b) = devicesInStep(extra = mapOf(key to "songs:song_1".encodeToByteArray()))
        a.library.files[song(2)] = "An edit".encodeToByteArray()
        a.syncCutOffBeforeAWriteLands()
        a.library.files -= key
        b.library.files[key] = "songs:song_3".encodeToByteArray()
        new.forEach { b.library.files[it] = "New".encodeToByteArray() }
        b.sync(cloud)
        cloud.onRequest = { request ->
            if (request.key?.let(isDue) == true && key !in a.library.files) a.library.files[key] = "songs:song_1".encodeToByteArray()
        }
        a.sync(cloud)
        cloud.onRequest = {}
        b.sync(cloud)

        assertTrue(a.contents.values.containsAll(listOf("songs:song_1", "songs:song_3")), "Both versions are kept: ${a.contents}")
        assertEverywhere(a.contents, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit taken back after a killed run brought it to another device is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = b.library.files.getValue(song(1))
        b.library.files[song(1)] = "An edit".encodeToByteArray()
        b.sync(cloud)
        a.sync(cloud)
        a.killed(OLDEST_INDEX)
        b.library.files[song(1)] = content
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertTrue("Song 1" in a.contents.values, "The song as it was is on device A: ${a.contents}")
        assertEverywhere(a.contents, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `songs the folder holds already are taken as they are where its account is full`() = cloudTest {
        val (a, b) = devicesInStep()
        val arriving = (4..5).associate { song(it) to "Song $it".encodeToByteArray() }
        b.library.files += arriving
        b.library.files -= song(1)
        b.sync(cloud)
        a.library.files += song(4) to arriving.getValue(song(4))
        a.library.files -= song(2)
        a.library.files[song(2)] = "Song 2".encodeToByteArray()
        cloud.onUpload = { throw SyncRemoteStorageFullException("Full") }
        a.sync(cloud)

        assertEverywhere(sharedContents() - "song_1.cho" + ("song_4.cho" to "Song 4") + ("song_5.cho" to "Song 5"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an import of songs the folder holds already writes nothing to it`() = cloudTest {
        val (a, b) = devicesInStep()
        val arriving = (4..303).associate { song(it) to "Song $it".encodeToByteArray() }
        b.library.files += arriving
        b.sync(cloud)
        val writes = cloud.writes
        a.library.files += arriving
        a.sync(cloud)

        assertEquals(writes, cloud.writes)
        assertEquals(emptySet(), a.marksLeft())
    }

    @Test
    fun `an edit of a song put back before a run whose upload of it would get no answer goes up alone`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.library.files[song(1)] = content
        cloud.onRequest = { request -> if (request.isWrite == true) request.dropConnection?.invoke() }
        try {
            a.attempt(cloud, SyncDeletionPolicy.ASK)
        } catch (_: SyncNetworkException) {
        }
        cloud.onRequest = {}
        cloud.restoreNetwork()
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "An edit"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a deletion undone takes another device’s edit of the song after a run killed as it listed the folder`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = a.library.files.getValue(song(1))
        b.library.files[song(1)] = "Corrected".encodeToByteArray()
        b.sync(cloud)
        a.library.files -= song(1)
        a.library.files[song(1)] = content
        cloud.onRequest = { request -> request.dropConnection?.invoke() ?: throw SyncNetworkException("Offline") }
        assertFailsWith<SyncNetworkException> { a.attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onRequest = {}
        cloud.restoreNetwork()
        a.killed(OLDEST_INDEX)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Corrected"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song deleted and replaced before a run heard of it goes up under its name alone`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files -= song(1)
        a.library.files[song(1)] = "Corrected".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Corrected"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit on one device beats a deletion of the same song on the other`() = cloudTest {
        val (a, b) = devicesInStep()
        // Both ways round at once: the edit of the first song reaches the folder before its deletion does, and the
        // deletion of the second before its edit.
        a.library.files[song(1)] = "Edited on A".encodeToByteArray()
        b.library.files -= song(1)
        a.library.files -= song(2)
        b.library.files[song(2)] = "Edited on B".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Edited on A") + ("song_2.cho" to "Edited on B"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song edited differently on both devices gets one conflict copy everywhere`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song(1)] = "Edited on A".encodeToByteArray()
        b.library.files[song(1)] = "Edited on B".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        // The device that found the other's edit in the folder keeps its own under the name and the other's as the copy.
        val expected = sharedContents() + ("song_1.cho" to "Edited on B") + ("song_1 (2).cho" to "Edited on A")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a device connected with older copies of the library leaves the other device’s songs as they are`() = cloudTest {
        val a = Device(shared())
        a.sync(cloud)
        val older = shared().mapValues { (_, bytes) -> "Older ".encodeToByteArray() + bytes }
        val b = Device(older + (song(9) to "Only on B".encodeToByteArray()))
        b.sync(cloud)
        a.sync(cloud)

        // Every song the folder held keeps its name and what A wrote; B's versions come down next to them as copies.
        val copies = shared().entries.associate { (key, bytes) ->
            key.name.replace(".cho", " (2).cho") to "Older " + bytes.decodeToString()
        }
        assertEverywhere(sharedContents() + copies + ("song_9.cho" to "Only on B"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a device that switches to another service joins its folder without copies or deletions`() = cloudTest {
        assertSwitchJoins(from = cloud, to = otherCloud())
    }

    @Test
    fun `a device that switches to this service from another joins its folder without copies or deletions`() = cloudTest {
        assertSwitchJoins(from = otherCloud(), to = cloud)
    }

    /**
     * Two devices in step on [from], then each moving to [to], whose folder they find holding what the first to move
     * took there: [to] ends with every song once, as [from] and the move left them.
     */
    private suspend fun assertSwitchJoins(from: TestCloud, to: TestCloud) {
        val a = Device(shared() + (song(9) to "Known to the first service".encodeToByteArray()))
        val b = Device()
        a.sync(from)
        b.sync(from)
        // B moved to the other service first, and took the library there; A's index still describes the first folder,
        // where song 9 is, so read against the new folder it would delete song 9 here.
        b.library.files -= song(9)
        b.library.files[song(4)] = "Only in the other folder".encodeToByteArray()
        b.sync(to)
        a.sync(to)
        b.sync(to)

        val expected = sharedContents() + ("song_9.cho" to "Known to the first service") + ("song_4.cho" to "Only in the other folder")
        assertEquals(expected, a.contents, "Device A")
        assertEquals(expected, b.contents, "Device B")
        assertEquals(expected, to.contents, "The other folder")
        assertTrue(to.view().files.none { "(2)" in it.first.name }, "No conflict copy in the other folder")
        assertConverges(a, b, to)
    }

    @Test
    fun `a conflict settled over a failing network leaves one copy on both devices`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song(1)] = "Edited on A".encodeToByteArray()
        b.library.files[song(1)] = "Edited on B".encodeToByteArray()
        a.sync(cloud)
        cloud.onUpload = { key -> if (key == song(1)) throw SyncNetworkException("Offline") }
        repeat(2) {
            assertFailsWith<SyncNetworkException> { b.syncResult(cloud, SyncDeletionPolicy.ASK) }
        }
        cloud.onUpload = {}
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() + ("song_1.cho" to "Edited on B") + ("song_1 (2).cho" to "Edited on A")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a renamed song arrives on the other device as one song`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song("song_one")] = a.library.files.remove(song(1))!!
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() - "song_1.cho" + ("song_one.cho" to "Song 1"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song renamed on one device and edited under its old name on the other is kept twice`() = cloudTest {
        val (a, b) = devicesInStep()
        // Both ways round at once: the rename of the first song reaches the folder before its edit does, and the edit
        // of the second before its rename.
        a.library.files[song("song_one")] = a.library.files.remove(song(1))!!
        b.library.files[song(1)] = "Edited on B".encodeToByteArray()
        b.library.files[song("song_two")] = b.library.files.remove(song(2))!!
        a.library.files[song(2)] = "Edited on A".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() +
            ("song_1.cho" to "Edited on B") +
            ("song_one.cho" to "Song 1") +
            ("song_2.cho" to "Edited on A") +
            ("song_two.cho" to "Song 2")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song renamed back onto a name the other device deleted meanwhile is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        // A's run uploads the new name but cannot delete the old one, so A's index knows both names holding the song.
        a.library.files[song("song_one")] = a.library.files.remove(song(1))!!
        cloud.refusedDeletions = setOf("song_1.cho")
        a.sync(cloud)
        cloud.refusedDeletions = emptySet()
        b.sync(cloud)
        b.library.files -= song(1)
        b.sync(cloud)
        a.library.files[song(1)] = a.library.files.remove(song("song_one"))!!
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song renamed back over a name whose download failed keeps both versions`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song("song_one")] = a.library.files.remove(song(1))!!
        a.sync(cloud)
        a.library.files[song(1)] = "New on A".encodeToByteArray()
        a.sync(cloud)
        // B makes the same rename, and the new song under the old name cannot be written here, so B's index still knows
        // that name holding the renamed song's bytes.
        b.library.files[song("song_one")] = b.library.files.remove(song(1))!!
        b.library.onWrite = { if (it == song(1)) throw IllegalStateException("Disk full") }
        b.sync(cloud)
        b.library.onWrite = {}
        b.library.files[song(1)] = b.library.files.remove(song("song_one"))!!
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "New on A") + ("song_one.cho" to "Song 1"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a device that sees most of the library deleted elsewhere asks before following`() = cloudTest {
        val a = Device(librarySongs(10))
        val b = Device()
        a.sync(cloud)
        b.sync(cloud)
        (1..6).forEach { a.library.files -= song(it) }
        a.sync(cloud, SyncDeletionPolicy.DELETE_REMOTELY)

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 6, total = 10, direction = SyncDeletionDirection.LOCAL),
            b.syncResult(cloud, SyncDeletionPolicy.ASK),
        )
        val all = librarySongs(10).entries.associate { (key, bytes) -> key.name to bytes.decodeToString() }
        assertEquals(all, b.contents, "Device B")
        assertEquals(all - (1..6).map { song(it).name }.toSet(), cloud.contents, "The cloud folder")

        b.sync(cloud, SyncDeletionPolicy.KEEP_AND_UPLOAD)
        assertEquals(all, cloud.contents, "The cloud folder")
        a.sync(cloud)

        assertEverywhere(all, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song spelled with different case on the two devices settles on one file`() = cloudTest {
        val a = Device(shared() + (song("Hallelujah") to ORIGINAL))
        val b = Device(shared() + (song("hallelujah") to ORIGINAL))
        a.sync(cloud)
        b.sync(cloud)
        b.library.files[song("hallelujah")] = THERE
        b.sync(cloud)
        a.sync(cloud)

        assertEquals(sharedContents() + ("Hallelujah.cho" to THERE.decodeToString()), a.contents)
        assertEquals(sharedContents() + ("hallelujah.cho" to THERE.decodeToString()), b.contents)
        assertTrue(cloud.contents in listOf(a.contents, b.contents), "One file in the folder, in either device’s spelling: ${cloud.contents.keys}")
        assertConverges(a, b, cloud)
    }

    @Test
    fun `a song spelled in two Unicode forms on the two devices settles on one file`() = cloudTest {
        // Escaped, so that no editor or formatter folds the two names into one.
        val composed = "caf\u00e9"
        val decomposed = "cafe\u0301"
        val a = Device(shared() + (song(composed) to ORIGINAL))
        val b = Device(shared() + (song(decomposed) to ORIGINAL))
        a.sync(cloud)
        b.sync(cloud)
        b.library.files[song(decomposed)] = THERE
        b.sync(cloud)
        a.sync(cloud)

        assertEquals(sharedContents() + ("$composed.cho" to THERE.decodeToString()), a.contents)
        assertEquals(sharedContents() + ("$decomposed.cho" to THERE.decodeToString()), b.contents)
        assertTrue(cloud.contents in listOf(a.contents, b.contents), "One file in the folder, in either device’s spelling: ${cloud.contents.keys}")
        assertConverges(a, b, cloud)
    }

    @Test
    fun `an iPhone whose names are listed composed after an update moves nothing and stays in step`() = cloudTest {
        // Escaped, so that no editor or formatter folds the two forms into one.
        val composed = "caf\u00e9"
        val decomposed = "cafe\u0301"
        val setlist = SyncKey(kind = LibraryCollections.SETLISTS, name = "$composed.setlist.json")
        val setlistText = setlistDocument("Gig", "$decomposed.cho", "song_1.cho")
        val a = Device(shared(), naming = FileSystemNaming.IPHONE_LISTING_DECOMPOSED)
        a.library.put(song(composed), ORIGINAL)
        a.library.put(setlist, setlistText)
        val b = Device()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)
        val folder = cloud.contents
        val onB = b.contents
        assertEquals(setOf("$decomposed.cho", "$decomposed.setlist.json"), a.contents.keys - sharedContents().keys)

        a.library.updateNaming(FileSystemNaming.IPHONE)
        a.sync(cloud)
        b.sync(cloud)

        assertEquals(sharedContents() + ("$composed.cho" to ORIGINAL.decodeToString()) + (setlist.name to setlistText.decodeToString()), a.contents)
        assertEquals(onB, b.contents)
        assertEquals(folder, cloud.contents)

        b.library.put(b.library.files.keys.single { it.folded() == song(composed).folded() }, THERE)
        b.sync(cloud)
        a.sync(cloud)
        assertEquals(THERE.decodeToString(), a.contents["$composed.cho"])
        a.library.remove(song(composed))
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(sharedContents().keys + setlist.name, a.contents.keys)
        assertTrue(b.library.files.keys.none { it.folded() == song(composed).folded() }, "Deleted on the other device: ${b.contents.keys}")
        assertConverges(a, b)
    }

    @Test
    fun `a song saved under another spelling of a name while the run downloads it becomes a conflict`() = cloudTest {
        // A file system that tells the spellings apart, as Android, Linux, and the web do, while the service does not.
        val c = Device(mapOf(song("Hallelujah") to ORIGINAL))
        val d = Device()
        c.sync(cloud)
        cloud.onDownload = { d.library.files[song("hallelujah")] = HERE }
        d.sync(cloud)
        cloud.onDownload = {}
        c.sync(cloud)

        val expected = mapOf("Hallelujah (2).cho" to ORIGINAL.decodeToString())
        assertEquals(expected + ("hallelujah.cho" to HERE.decodeToString()), d.contents)
        assertEquals(expected + ("Hallelujah.cho" to HERE.decodeToString()), c.contents)
        assertConverges(c, d, cloud)
    }

    @Test
    fun `a conflict whose incoming version a numbered file still holds here keeps it when the folder changed that file`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(song("song_1 (2)") to "Kept aside".encodeToByteArray()))
        // B takes the version kept aside back under the song's name and writes something new over the numbered file.
        b.library.files[song(1)] = "Kept aside".encodeToByteArray()
        b.library.files[song("song_1 (2)")] = "New on B".encodeToByteArray()
        b.sync(cloud)
        a.library.files[song(1)] = "Edited on A".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)

        val expected = sharedContents() +
            ("song_1.cho" to "Edited on A") +
            ("song_1 (2).cho" to "New on B") +
            ("song_1 (3).cho" to "Kept aside")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a conflict whose incoming version a numbered file also holds keeps it when that file is deleted elsewhere`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(song("song_1 (2)") to "Kept aside".encodeToByteArray()))
        // B takes the version kept aside back under the song's name while A edits the song, and then B deletes the
        // numbered file it no longer needs.
        b.library.files[song(1)] = "Kept aside".encodeToByteArray()
        b.sync(cloud)
        a.library.files[song(1)] = "Edited on A".encodeToByteArray()
        a.sync(cloud)
        b.library.files -= song("song_1 (2)")
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() + ("song_1.cho" to "Edited on A") + ("song_1 (3).cho" to "Kept aside")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `versions the editors of both devices kept aside settle without copies of copies`() = cloudTest {
        val (a, b) = devicesInStep()
        // A's edit reaches B under B's open editor, whose Save keeps it aside, and B's reaches A under A's the same way.
        a.library.files[song(1)] = "Edited on A".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        b.saveInEditor("Typed on B")
        b.sync(cloud)
        a.sync(cloud)
        a.saveInEditor("Typed on A")
        a.sync(cloud)
        b.sync(cloud)

        val expected = sharedContents() +
            ("song_1.cho" to "Typed on A") +
            ("song_1 (2).cho" to "Edited on A") +
            ("song_1 (3).cho" to "Typed on B")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a version the editor kept aside meets the copy sync makes of the same song without losing either`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files[song(1)] = "From a folder on A".encodeToByteArray()
        b.library.files[song(1)] = "From a folder on B".encodeToByteArray()
        a.saveInEditor("Typed on A")
        b.saveInEditor("Typed on B")
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        val versions = setOf("From a folder on A", "From a folder on B", "Typed on A", "Typed on B")
        assertEquals(a.contents, b.contents)
        assertEquals(sharedContents().size + 3, a.contents.size)
        assertEquals(versions, a.contents.filterKeys { it.startsWith("song_1") && it !in sharedContents() - "song_1.cho" }.values.toSet())
        assertConverges(a, b)
    }

    /** What a Save of the editor does to the first song where the file changed since: the copy first, then the [text]. */
    private fun Device.saveInEditor(text: String) {
        val copy = generateSequence(2) { it + 1 }.map { song("song_1 ($it)") }.first { it !in library.files }
        library.files[copy] = library.files.getValue(song(1))
        library.files[song(1)] = text.encodeToByteArray()
    }

    @Test
    fun `a setlist edited differently on both devices gets a conflict copy rather than a merge`() = cloudTest {
        val setlist = "date:2026-10-14;songs:song_1,song_2"
        val (a, b) = devicesInStep(extra = mapOf(GIG to setlist.encodeToByteArray()))
        a.library.files[GIG] = "$setlist,song_3".encodeToByteArray()
        b.library.files[GIG] = "date:2026-10-14;songs:song_2".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        val expected = sharedContents() +
            ("gig.setlist.json" to "date:2026-10-14;songs:song_2") +
            ("gig (2).setlist.json" to "$setlist,song_3")
        assertEverywhere(expected, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `overrides set on either device reach both and a removal travels too`() = cloudTest {
        val a = Device(shared(), FakeUserPreferencesRepository())
        val b = Device(shared(), FakeUserPreferencesRepository())
        a.sync(cloud)
        b.sync(cloud)
        a.preferences!!.updateUserPreferences { it.copy(transpositions = mapOf("song_1.cho" to 2)) }
        b.preferences!!.updateUserPreferences { it.copy(capos = mapOf("song_2.cho" to 3)) }
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        val both = SyncedPreferences(transpositions = mapOf("song_1.cho" to 2), capos = mapOf("song_2.cho" to 3))
        assertPreferencesEverywhere(both, a, b)

        a.preferences.updateUserPreferences { it.copy(transpositions = emptyMap()) }
        a.sync(cloud)
        b.sync(cloud)

        assertPreferencesEverywhere(SyncedPreferences(capos = mapOf("song_2.cho" to 3)), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a device downloads the preferences only when another device changed them`() = cloudTest {
        val a = Device(shared(), FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("song_1.cho" to 2))))
        val b = Device(shared(), FakeUserPreferencesRepository())
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)
        val downloads = cloud.documentDownloadCount

        a.sync(cloud)

        assertEquals(downloads, cloud.documentDownloadCount)

        b.preferences!!.updateUserPreferences { it.copy(capos = it.capos + ("song_2.cho" to 3)) }
        b.sync(cloud)
        val downloadsBefore = cloud.documentDownloadCount
        a.sync(cloud)

        assertEquals(downloadsBefore + 1, cloud.documentDownloadCount)
        assertPreferencesEverywhere(SyncedPreferences(capos = mapOf("song_1.cho" to 2, "song_2.cho" to 3)), a, b)
        assertConverges(a, b)
    }

    /** Three songs both devices have, settled with the cloud: enough that deleting one is not the whole library. */
    private fun shared() = librarySongs(3)

    internal fun sharedContents() = shared().entries.associate { (key, bytes) -> key.name to bytes.decodeToString() }

    @Test
    fun `a shared setlist’s copy follows a song edited on the other device`() = cloudTest {
        val (a, b) = devicesInStep(mapOf(GIG to setlistDocument("Gig", "song_1.cho", "song_2.cho")))
        cloud.share(SHARED_SETLIST)
        a.sync(cloud)
        b.sync(cloud)

        b.library.files[song(1)] = "Edited on B".encodeToByteArray()
        b.sync(cloud)
        val packs = a.sharedContents.packCount
        a.sync(cloud)

        assertTrue("Edited on B" in cloud.view().copyOf(SHARED_SETLIST.shareId))
        assertEquals(SharedLinksEntry.STATE_OK, cloud.view().entryOf(SHARED_SETLIST.shareId).state)
        // What one device built, the other skips: its files are the same once synced.
        assertEquals(packs, a.sharedContents.packCount)
        assertConverges(a, b)
    }

    @Test
    fun `a song shared on one device and renamed on another that had not seen the share keeps its link`() = cloudTest {
        val (a, b) = devicesInStep()
        cloud.share(SHARED_SONG)
        a.sync(cloud)

        b.library.files[song("song_one")] = b.library.files.remove(song(1))!!
        b.journal(SharedLinksJournal.Entry.Rename(from = "song_1.cho", to = "song_one.cho"))
        b.sync(cloud)
        a.sync(cloud)

        val entry = cloud.view().entryOf(SHARED_SONG.shareId)
        assertEquals("song_one.cho", entry.fileName)
        assertEquals(SharedLinksEntry.STATE_OK, entry.state)
        assertEquals(listOf("song_one.cho"), mirrorOf(a.sharedLinks).links.map { it.fileName })
        assertEquals(listOf("song_one.cho"), mirrorOf(b.sharedLinks).links.map { it.fileName })
        assertConverges(a, b)
    }

    @Test
    fun `a shared song renamed on one device keeps its link - under the new name on the other`() = cloudTest {
        val (a, b) = devicesInStep()
        cloud.share(SHARED_SONG)
        a.sync(cloud)
        b.sync(cloud)

        a.library.files[song("song_one")] = a.library.files.remove(song(1))!!
        a.journal(SharedLinksJournal.Entry.Rename(from = "song_1.cho", to = "song_one.cho"))
        a.sync(cloud)
        b.sync(cloud)

        val entry = cloud.view().entryOf(SHARED_SONG.shareId)
        assertEquals("song_one.cho", entry.fileName)
        assertEquals(SharedLinksEntry.STATE_OK, entry.state)
        assertEquals(listOf("song_one.cho"), mirrorOf(b.sharedLinks).links.map { it.fileName })
        assertTrue("[song_one.cho]" in cloud.view().copyOf(SHARED_SONG.shareId))
        assertNull(a.sharedLinks.journal)
        assertConverges(a, b)
    }

    @Test
    fun `a shared setlist deleted in the app stops its share on every device`() = cloudTest {
        val (a, b) = devicesInStep(mapOf(GIG to setlistDocument("Gig", "song_1.cho")))
        cloud.share(SHARED_SETLIST)
        a.sync(cloud)
        b.sync(cloud)

        a.library.files -= GIG
        a.journal(SharedLinksJournal.Entry.Stop(SHARED_SETLIST.shareId))
        a.sync(cloud)
        b.sync(cloud)

        assertTrue(cloud.view().sharedFiles.isEmpty())
        assertTrue(cloud.view().registry().links.isEmpty())
        assertEquals(sharedContents(), b.contents)
        assertNull(a.sharedLinks.journal)
        assertConverges(a, b)
    }

    @Test
    fun `a shared song deleted outside the app is orphaned and shared again once it is back`() = cloudTest {
        val (a, b) = devicesInStep()
        cloud.share(SHARED_SONG)
        a.sync(cloud)
        b.sync(cloud)
        val copy = cloud.view().copyOf(SHARED_SONG.shareId)

        val bytes = b.library.files.remove(song(1))!!
        b.sync(cloud)
        a.sync(cloud)
        assertEquals(SharedLinksEntry.STATE_ORPHANED, cloud.view().entryOf(SHARED_SONG.shareId).state)
        assertEquals(copy, cloud.view().copyOf(SHARED_SONG.shareId))

        a.library.files[song(1)] = bytes
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(SharedLinksEntry.STATE_OK, cloud.view().entryOf(SHARED_SONG.shareId).state)
        assertEquals(copy, cloud.view().copyOf(SHARED_SONG.shareId))
        assertConverges(a, b)
    }

    @Test
    fun `two devices rebuilding one copy at once leave it built once`() = cloudTest {
        val (a, b) = devicesInStep(mapOf(GIG to setlistDocument("Gig", "song_1.cho")))
        cloud.share(SHARED_SETLIST)
        a.sync(cloud)
        b.sync(cloud)

        a.library.files[song(1)] = "Edited on both".encodeToByteArray()
        b.library.files[song(1)] = "Edited on both".encodeToByteArray()
        // B's whole run lands between A building its copy and uploading it, so A's upload meets B's.
        cloud.onUploadSharedFile = {
            cloud.onUploadSharedFile = {}
            b.sync(cloud)
        }
        a.sync(cloud)

        assertTrue(a.areSharedCopiesSettled)
        assertTrue("Edited on both" in cloud.view().copyOf(SHARED_SETLIST.shareId))
        assertEquals(sharedContents() + ("song_1.cho" to "Edited on both") + (GIG.name to "Gig\nsong_1.cho"), a.contents)
        assertConverges(a, b)
    }

    /** A run on this device that goes offline with its first change of the folder, which never gets there. */
    private suspend fun Device.syncCutOffBeforeAWriteLands() {
        cloud.onRequest = { request -> if (request.isWrite == true) throw SyncNetworkException("Offline") }
        assertFailsWith<SyncNetworkException> { attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onRequest = {}
    }

    /** A run on this device whose first change of the folder lands, the device offline from then on. */
    private suspend fun Device.syncCutOffOnceAWriteLands() {
        cloud.onRequest = { request -> if (request.isWrite == true) request.dropConnection?.invoke() }
        assertFailsWith<SyncNetworkException> { attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onRequest = {}
        cloud.restoreNetwork()
    }

    internal suspend fun devicesInStep(extra: Map<SyncKey, ByteArray> = emptyMap()): Pair<Device, Device> {
        val a = Device(shared() + extra)
        val b = Device()
        a.sync(cloud)
        b.sync(cloud)
        assertEverywhere(sharedContents() + extra.entries.associate { (key, bytes) -> key.name to bytes.decodeToString() }, a, b)
        return a to b
    }

    internal fun assertEverywhere(expected: Map<String, String>, a: Device, b: Device) {
        assertEquals(expected, a.contents, "Device A")
        assertEquals(expected, b.contents, "Device B")
        assertEquals(expected, cloud.contents, "The cloud folder")
    }

    private fun assertPreferencesEverywhere(expected: SyncedPreferences, a: Device, b: Device) {
        assertEquals(expected, SyncedPreferences.of(a.preferences!!.current), "Device A")
        assertEquals(expected, SyncedPreferences.of(b.preferences!!.current), "Device B")
        val document = FolderDocumentJson.decode(cloud.view().documents.getValue(SyncedPreferencesDocument.FILE_NAME).bytes)!!
        assertEquals(expected, SyncedPreferencesDocument.preferencesOf(document), "The cloud folder")
    }

    /**
     * One more round on both devices, which a library that has settled comes out of unchanged: the same files and
     * preferences everywhere, and not one upload to the folder, which every file's and document's revision shows.
     */
    internal suspend fun assertConverges(a: Device, b: Device, cloud: TestCloud = this.cloud) {
        val before = listOf(a.state(), b.state(), cloud.state())
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(before, listOf(a.state(), b.state(), cloud.state()))
    }

    private fun TestCloud.state() = view().let { view ->
        listOf(
            contents,
            view.documents.mapValues { it.value.bytes.decodeToString() },
            view.files.associate { (key, file) -> key.name to file.revision },
            view.documents.mapValues { it.value.revision },
            view.sharedFiles.mapValues { (_, file) -> file.bytes.decodeToString() to file.revision },
        )
    }

    private fun Device.state() = contents to preferences?.current?.let(SyncedPreferences::of)

    /** The folder by file name, as text, each name held once. */
    private val TestCloud.contents
        get() = view().files.also { files ->
            assertEquals(files.size, files.distinctBy { it.first.name }.size, "Names the folder holds more than once")
        }.associate { (key, file) -> key.name to file.bytes.decodeToString() }

    internal companion object {
        /** The index a killed run started from, where [Device.killed] picks one of those it wrote. */
        val OLDEST_INDEX = object : Random() {
            override fun nextBits(bitCount: Int) = 0
        }
        val SHARED_SETLIST = sharedEntry(shareId = "setlistshare0001", kind = SharedLinkKind.SETLIST, fileName = GIG.name, title = "Gig")
        val SHARED_SONG = sharedEntry(shareId = "songshare0000001", kind = SharedLinkKind.SONG, fileName = "song_1.cho", title = "Song 1")
        val FOLK_STYLE = SyncKey(kind = LibraryCollections.STYLES, name = "folk.style")
        val WALTZ_STYLE = SyncKey(kind = LibraryCollections.STYLES, name = "waltz.style")
        const val FOLK = "{x_campfire_start_of_style: label=\"Folk\"}\n{x_campfire_track: kick: x . x .}\n"
        const val WALTZ = "{x_campfire_start_of_style: label=\"Waltz\"}\n{x_campfire_track: kick: x . x .}\n"
    }
}

/** Dropbox's real provider on the in-memory folder, which takes two spellings of a name for one file. */
class DropboxTwoDeviceSyncTest : TwoDeviceSyncTest() {

    override fun TestScope.newCloud() = DropboxCloud(StandardTestDispatcher(testScheduler))

    override fun TestScope.otherCloud() = DriveCloud(StandardTestDispatcher(testScheduler))

    @Test
    fun `an edit that lands just before another device’s deletion of the song beats it`() = cloudTest {
        val (a, b) = devicesInStep()
        editJustBeforeDeletion(a, b)
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Edited on B"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit deleted on purpose stays deleted though a run that deleted it here was killed`() = cloudTest {
        val (a, b) = devicesInStep()
        editedThenEnded(a, b) { b.library.files -= song(1) }

        assertEverywhere(sharedContents() - "song_1.cho", a, b)
        assertConverges(a, b)
    }

    @Test
    fun `an edit of a song renamed since stays under its new name alone though a run that followed it was killed`() = cloudTest {
        val (a, b) = devicesInStep()
        editedThenEnded(a, b) { b.library.files[song(9)] = b.library.files.remove(song(1))!! }

        assertEverywhere(sharedContents() - "song_1.cho" + ("song_9.cho" to "Edited on B"), a, b)
        assertConverges(a, b)
    }

    /** Song 1 edited on [b], and then [end]ed there, a run after each, which [a] follows in a run whose index is never written. */
    private suspend fun editedThenEnded(a: Device, b: Device, end: () -> Unit) {
        b.library.files[song(1)] = "Edited on B".encodeToByteArray()
        b.sync(cloud)
        end()
        b.sync(cloud)
        a.sync(cloud)
        a.killed(OLDEST_INDEX)
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)
    }

    @Test
    fun `an edit that lands just before the song is renamed on another device is kept under the old name`() = cloudTest {
        val (a, b) = devicesInStep()
        editJustBeforeDeletion(a, b)
        a.library.files[song(9)] = "Song 1".encodeToByteArray()
        a.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents() + ("song_1.cho" to "Edited on B") + ("song_9.cho" to "Song 1"), a, b)
        assertConverges(a, b)
    }

    /** Song 1 deleted on [a], whose run will delete it from the folder right after a run of [b] uploaded an edit of it. */
    private fun editJustBeforeDeletion(a: Device, b: Device) {
        (cloud as DropboxCloud).dropbox.overlooksWrite = { true }
        a.library.files -= song(1)
        b.library.files[song(1)] = "Edited on B".encodeToByteArray()
        cloud.onDelete = {
            cloud.onDelete = {}
            val onRequest = cloud.onRequest
            cloud.onRequest = {}
            b.sync(cloud)
            cloud.onRequest = onRequest
        }
    }
}

/** Google Drive's real provider on the in-memory Drive, whose names are exact and resolved by its listings. */
class GoogleDriveTwoDeviceSyncTest : TwoDeviceSyncTest() {

    override fun TestScope.newCloud() = DriveCloud(StandardTestDispatcher(testScheduler))

    override fun TestScope.otherCloud() = DropboxCloud(StandardTestDispatcher(testScheduler))

    @Test
    fun `a song imported again while a lagging listing has its deleted copy downloaded is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        val content = b.library.files.getValue(song(1))
        a.library.files -= song(1)
        a.sync(cloud)
        b.sync(cloud)
        cloud.listingFault = ONE_WRITE_BEHIND
        cloud.onDownload = { key -> if (key == song(1)) b.library.files[song(1)] = content }
        b.sync(cloud)
        cloud.onDownload = {}
        b.sync(cloud)
        a.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song restored where a lagging listing had already brought it back is kept`() = cloudTest {
        val (a, b) = devicesInStep()
        a.library.files -= song(1)
        a.sync(cloud)
        a.restarted()
        cloud.listingFault = ONE_WRITE_BEHIND
        a.sync(cloud)
        assertEquals("Song 1", a.contents["song_1.cho"], "The listing brought the song back")
        // Restore finds its text there, writes nothing, and marks the file.
        a.library.createdFiles.mark(song(1))
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents(), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a setlist put back with another day while a lagging listing shows the deleted one is kept`() = cloudTest {
        val (a, b) = devicesInStep(extra = mapOf(GIG to "date:2026-10-14;songs:song_1".encodeToByteArray()))
        a.library.files -= GIG
        a.sync(cloud)
        b.sync(cloud)
        b.library.files[GIG] = "date:2026-11-01;songs:song_1".encodeToByteArray()
        cloud.listingFault = ONE_WRITE_BEHIND
        b.sync(cloud)
        b.sync(cloud)
        a.sync(cloud)

        // The listed one's day is taken, as where any two setlists differ in it alone.
        assertEverywhere(sharedContents() + (GIG.name to "date:2026-10-14;songs:song_1"), a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a text come back to while a lagging listing shows it is kept beside the edit another device made of it`() = cloudTest {
        val (a, b) = devicesInStep()
        twoEdits(b)
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        cloud.listingFault = ONE_EDIT_BEHIND
        a.sync(cloud)

        assertBothEditsAreKept(a, b)
    }

    @Test
    fun `a text saved as a lagging listing shows it before its download is kept beside the later edit`() = cloudTest {
        val (a, b) = devicesInStep()
        twoEdits(b)
        var reads = 0
        // Read once for the plan, and again as the download begins.
        a.library.onRead = { key -> if (key == song(1) && ++reads == 2) a.library.files[song(1)] = "An edit".encodeToByteArray() }
        cloud.listingFault = ONE_EDIT_BEHIND
        a.sync(cloud)
        a.library.onRead = {}

        assertBothEditsAreKept(a, b)
    }

    @Test
    fun `a text saved as a lagging listing shows it while that is downloaded is kept beside the later edit`() = cloudTest {
        val (a, b) = devicesInStep()
        twoEdits(b)
        cloud.onDownload = { key -> if (key == song(1)) a.library.files[song(1)] = "An edit".encodeToByteArray() }
        cloud.listingFault = ONE_EDIT_BEHIND
        a.sync(cloud)
        cloud.onDownload = {}

        assertBothEditsAreKept(a, b)
    }

    @Test
    fun `a song edited and changed back and then deleted elsewhere is not brought back by a device whose listing lags`() = cloudTest {
        val (a, b) = devicesInStep()
        listOf("An edit", "Song 1").forEach { text ->
            b.library.files[song(1)] = text.encodeToByteArray()
            b.sync(cloud)
        }
        b.library.files -= song(1)
        b.sync(cloud)
        cloud.listingFault = ONE_WRITE_BEHIND
        a.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)

        assertEverywhere(sharedContents() - "song_1.cho", a, b)
        assertConverges(a, b)
    }

    private suspend fun twoEdits(device: Device) = listOf("An edit", "A later edit").forEach { text ->
        device.library.files[song(1)] = text.encodeToByteArray()
        device.sync(cloud)
    }

    private suspend fun assertBothEditsAreKept(a: Device, b: Device) {
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(setOf("An edit", "A later edit"), a.contents.filterKeys { it.startsWith("song_1") }.values.toSet())
        assertEverywhere(a.contents, a, b)
        assertConverges(a, b)
    }

    @Test
    fun `a song put on a device still joining while a lagging listing shows it is kept beside another device’s edit of it`() = cloudTest {
        val (a, _) = devicesInStep()
        val joining = Device()
        cloud.onRequest = { request -> request.dropConnection?.invoke() }
        assertFailsWith<SyncNetworkException> { joining.attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onRequest = {}
        cloud.restoreNetwork()
        a.library.files[song(1)] = "An edit".encodeToByteArray()
        a.sync(cloud)
        joining.library.files[song(1)] = "Song 1".encodeToByteArray()
        cloud.listingFault = ONE_EDIT_BEHIND
        joining.sync(cloud)
        joining.sync(cloud)
        a.sync(cloud)

        assertEquals(setOf("Song 1", "An edit"), a.contents.filterKeys { it.startsWith("song_1") }.values.toSet())
        assertEverywhere(a.contents, a, joining)
        assertConverges(a, joining)
    }

    private companion object {
        /** A listing from before the last write, as Drive's may be for some seconds after another device's deletion. */
        val ONE_WRITE_BEHIND = FakeSyncProvider.ListingFault.Stale(writesAgo = 1, notBefore = 0)

        /** The same from before the last edit, which is two writes on Drive: a new file, and the trash of the old one. */
        val ONE_EDIT_BEHIND = FakeSyncProvider.ListingFault.Stale(writesAgo = 2, notBefore = 0)
    }
}
