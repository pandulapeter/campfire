/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.ReceivedArchive
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.data.repository.api.ImportStagingRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.data.repository.implementation.base.TEST_NOW
import com.pandulapeter.campfire.data.repository.implementation.base.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.FollowedCopyEnd
import com.pandulapeter.campfire.data.source.local.api.FollowedLocalSource
import com.pandulapeter.campfire.data.source.local.api.FollowedTake
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.ExperimentalTime

/** The versions of a copy are plain words here: what the link serves, what the device keeps, and what the check answers. */
@OptIn(ExperimentalTime::class)
class FollowedRepositoryImplTest {

    private val preferences = FakePreferences()
    private val local = FakeFollowedLocalSource()
    private val web = FakeDownloads()
    private val staging = FakeStaging()

    @Test
    fun `a followed link is listed with its content and unfollowed leaves nothing`() = runTest {
        val repository = repository()
        assertTrue(repository.follow(LINK, web.stagedFile()))

        assertEquals("one", repository.shownTitle())
        assertTrue(repository.follow(LINK, web.stagedFile()), "Followed already.")
        assertEquals(1, preferences.links.size)

        repository.unfollow(KEY)
        assertEquals(emptyList(), repository.items())
        assertEquals(emptyMap(), local.kept)
    }

    @Test
    fun `a link followed on another device is downloaded by the next check and leaves as it is unfollowed there`() = runTest {
        val repository = repository()
        repository.settle(added = listOf(LINK), removedKeys = emptySet(), settledKeys = setOf(KEY))
        assertEquals(null, repository.shownTitle())

        repository.check(setOf(KEY))
        assertEquals("one", repository.shownTitle())

        repository.settle(added = emptyList(), removedKeys = setOf(KEY), settledKeys = emptySet())
        assertEquals(emptyList(), repository.items())
        assertEquals(emptyMap(), local.kept)
        assertEquals(emptySet(), preferences.userPreferences.value.data?.settledFollowedKeys)
    }

    @Test
    fun `a link unfollowed on another device stays while it is read and counts as settled`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        repository.setOpen(setOf(KEY))

        repository.settle(added = emptyList(), removedKeys = setOf(KEY), settledKeys = emptySet())
        assertEquals("one", repository.shownTitle())
        assertEquals(setOf(KEY), preferences.userPreferences.value.data?.settledFollowedKeys)
    }

    @Test
    fun `a copy that cannot be read is not followed`() = runTest {
        web.served = "damaged"
        assertFalse(repository().follow(LINK, web.stagedFile()))
        assertEquals(emptyList(), preferences.links)
    }

    @Test
    fun `an unchanged link is never downloaded and a changed one is`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())

        repository.check()
        assertEquals(0, web.downloads)

        web.served = "two"
        advanceTimeBy(MINUTE)
        repository.check()
        assertEquals(1, web.downloads)
        assertEquals("two", repository.shownTitle())
        assertEquals(listOf(web.stagedFile()), staging.settled)

        advanceTimeBy(MINUTE)
        repository.check()
        assertEquals(1, web.downloads)
    }

    @Test
    fun `a link is asked at most once a minute whatever asks`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())

        repository.check()
        repository.check(setOf(KEY))
        advanceTimeBy(MINUTE - 1)
        repository.check()
        assertEquals(1, web.checks)

        advanceTimeBy(1)
        repository.check(setOf("other"))
        assertEquals(1, web.checks)
        repository.check(setOf(KEY))
        assertEquals(2, web.checks)
    }

    @Test
    fun `a link still being downloaded is not downloaded beside itself`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.served = "two"
        web.downloadMillis = 2 * MINUTE

        val first = launch { repository.check() }
        advanceTimeBy(MINUTE + 1)
        repository.check()
        first.join()
        assertEquals(1, web.downloads)

        web.served = "three"
        advanceTimeBy(MINUTE)
        repository.check()
        assertEquals("three", repository.shownTitle())
    }

    @Test
    fun `a check left to a download that was then cancelled is made at the next occasion`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.served = "two"
        web.downloadMillis = 2 * MINUTE

        val first = launch { repository.check() }
        advanceTimeBy(MINUTE + 1)
        repository.check()
        first.cancelAndJoin()
        web.downloadMillis = 0
        repository.check()
        assertEquals("two", repository.shownTitle())
    }

    @Test
    fun `a new version taken as its check is cancelled is shown all the same`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.served = "two"
        local.takeMillis = MINUTE

        val check = launch { repository.check() }
        advanceTimeBy(1)
        check.cancelAndJoin()
        assertEquals("two", repository.shownTitle())
        assertEquals("two", preferences.links.single().version)
    }

    @Test
    fun `a dead link keeps its content and is said to be dead only after failing again a day later`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.answer = SharedCopyCheck.Gone

        repository.check()
        advanceTimeBy(DAY / 2)
        repository.check()
        assertEquals(1, web.checks)
        assertFalse(preferences.links.single().isNoLongerUpdated)

        advanceTimeBy(DAY / 2)
        repository.check()
        assertTrue(preferences.links.single().isNoLongerUpdated)
        assertEquals("one", repository.shownTitle())

        web.answer = null
        advanceTimeBy(DAY)
        repository.check()
        assertFalse(preferences.links.single().isNoLongerUpdated)
    }

    @Test
    fun `a link that cannot be reached is not failing`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.answer = SharedCopyCheck.Unreachable

        repository.check()
        assertEquals(null, preferences.links.single().failingSinceEpochMillis)
    }

    @Test
    fun `a new version waits while the link is open and shows once it is closed`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        repository.setOpen(setOf(KEY))
        web.served = "two"

        repository.check()
        assertEquals("one", repository.shownTitle())
        advanceTimeBy(MINUTE)
        repository.check()
        assertEquals(1, web.downloads)

        local.promoteMillis = MINUTE
        val closing = launch { repository.setOpen(emptySet()) }
        advanceTimeBy(1)
        // The screen that closed it goes as the new version is put in place.
        closing.cancelAndJoin()
        assertEquals("two", repository.shownTitle())
    }

    @Test
    fun `a link closed while another change is under way shows its new version though its screen goes before that ends`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        repository.setOpen(setOf(KEY))
        web.served = "two"
        local.takeMillis = MINUTE

        val checking = launch { repository.check() }
        advanceTimeBy(1)
        val closing = launch { repository.setOpen(emptySet()) }
        advanceTimeBy(1)
        closing.cancelAndJoin()
        checking.join()
        assertEquals("two", repository.shownTitle())
    }

    @Test
    fun `a link closed while the links are first read shows its new version`() = runTest {
        repository().let {
            it.follow(LINK, web.stagedFile())
            it.setOpen(setOf(KEY))
            web.served = "two"
            it.check()
        }

        val restored = repository()
        restored.setOpen(setOf(KEY))
        local.loadMillis = MINUTE
        val reading = launch { restored.loadIfNeeded() }
        advanceTimeBy(1)
        restored.setOpen(emptySet())
        reading.join()
        assertEquals("two", restored.shownTitle())
    }

    @Test
    fun `a version left waiting shows at the next start unless the link is still open`() = runTest {
        repository().let {
            it.follow(LINK, web.stagedFile())
            it.setOpen(setOf(KEY))
            web.served = "two"
            it.check()
        }

        val restored = repository()
        restored.setOpen(setOf(KEY))
        assertEquals("one", restored.shownTitle())
        assertEquals("two", repository().shownTitle())
    }

    @Test
    fun `a version that cannot be read keeps the last one and is not downloaded twice`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.served = "damaged"

        repeat(3) {
            repository.check()
            advanceTimeBy(MINUTE)
        }

        assertEquals("one", repository.shownTitle())
        assertEquals(1, web.downloads)
        assertFalse(preferences.links.single().needsNewerCampfire)
    }

    @Test
    fun `a version that cannot be read is not downloaded twice where no copy is kept either`() = runTest {
        val repository = repository()
        repository.settle(added = listOf(LINK), removedKeys = emptySet(), settledKeys = setOf(KEY))
        web.served = "damaged"
        repeat(3) {
            repository.check()
            advanceTimeBy(MINUTE)
        }
        assertEquals(1, web.downloads)

        web.served = "two"
        repository.check()
        assertEquals("two", repository.shownTitle())
    }

    @Test
    fun `a version of a newer Campfire is said and tried again once at the next start`() = runTest {
        val repository = repository()
        repository.follow(LINK, web.stagedFile())
        web.served = "newer"
        repeat(3) {
            repository.check()
            advanceTimeBy(MINUTE)
        }
        assertTrue(preferences.links.single().needsNewerCampfire)
        assertEquals(1, web.downloads)

        local.canReadNewer = true
        val updated = repository()
        updated.check()
        assertEquals("newer", updated.shownTitle())
        assertFalse(preferences.links.single().needsNewerCampfire)
    }

    @Test
    fun `a Google Drive link learns its version from its first check`() = runTest {
        val repository = repository()
        repository.follow(DRIVE_LINK, web.stagedFile())
        repeat(3) {
            repository.check()
            advanceTimeBy(MINUTE)
        }

        assertEquals("one", preferences.links.single().version)
        assertEquals(1, web.downloads)
        assertEquals(3, web.checks)
    }

    @Test
    fun `a link whose content is missing downloads it whatever version was known`() = runTest {
        repository().follow(LINK, web.stagedFile())
        local.kept.clear()

        val restored = repository()
        assertEquals(null, restored.items().single().bundle)
        restored.check()
        assertEquals("one", restored.shownTitle())
    }

    @Test
    fun `content no link names goes at launch but not where the preferences cannot be read`() = runTest {
        local.kept["stray"] = "one"
        preferences.isFailing = true
        repository().loadIfNeeded()
        assertEquals(setOf("stray"), local.kept.keys)

        preferences.isFailing = false
        repository().loadIfNeeded()
        assertEquals(emptySet(), local.kept.keys)
    }

    @Test
    fun `followed content is read once the preferences can be after a start that could not read them`() = runTest {
        repository().follow(LINK, web.stagedFile())
        val restored = repository()
        val read = preferences.userPreferences.value
        preferences.isFailing = true
        preferences.userPreferences.value = DataState.Failure(null)
        assertEquals(emptyList(), restored.loadIfNeeded())
        assertEquals(DataState.Idle(emptyList()), restored.followed.first(), "The lists do not wait for them.")

        preferences.isFailing = false
        preferences.userPreferences.value = read
        assertEquals("one", restored.followed.first { it is DataState.Idle }.data?.single()?.bundle?.setlist?.title)
        assertEquals("one", restored.shownTitle())
    }

    private fun TestScope.repository() = FollowedRepositoryImpl(
        followedLocalSource = local,
        importDownloadRepository = web,
        importStagingRepository = staging,
        userPreferencesRepository = preferences,
        environment = testEnvironment(clock = clock()),
    )

    /** A wall clock that moves with the test's virtual time. */
    private fun TestScope.clock() = object : Clock {
        override fun now() = TEST_NOW + testScheduler.currentTime.milliseconds
    }

    private suspend fun FollowedRepositoryImpl.items() = loadIfNeeded().let { followed.first { it is DataState.Idle }.data.orEmpty() }

    private suspend fun FollowedRepositoryImpl.shownTitle() = items().single().bundle?.setlist?.title

    private class FakePreferences : UserPreferencesRepository {
        var isFailing = false
        override val userPreferences = MutableStateFlow<DataState<UserPreferences>>(DataState.Idle(PREFERENCES))
        val links: List<FollowedLink> get() = userPreferences.value.data!!.followedLinks

        override suspend fun loadUserPreferencesIfNeeded() = userPreferences.value.data.takeUnless { isFailing }

        override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) {
            userPreferences.value = DataState.Idle(transform(userPreferences.value.data!!))
        }

        override suspend fun ensureStored() = true
    }

    /** Keeps the word a copy is: "damaged" is none it can read, "newer" one only once [canReadNewer]. */
    private class FakeFollowedLocalSource : FollowedLocalSource {
        val kept = mutableMapOf<String, String>()
        val waiting = mutableMapOf<String, String>()
        var canReadNewer = false
        var takeMillis = 0L
        var promoteMillis = 0L
        var loadMillis = 0L

        override suspend fun load(key: String) = kept[key]?.let(::bundleOf).also { delay(loadMillis) }

        override suspend fun take(key: String, kind: SharedLinkKind, file: StagedFile, isWaiting: Boolean) = when (val content = file.name) {
            waiting[key] ?: kept[key] -> FollowedTake.Same
            "damaged" -> FollowedTake.Unreadable
            "newer" if !canReadNewer -> FollowedTake.FromNewerVersion
            else -> {
                (if (isWaiting) waiting else kept)[key] = content
                // As a cancellable dispatch back from the thread the file was written on.
                delay(takeMillis)
                FollowedTake.Taken(bundleOf(content))
            }
        }

        override suspend fun promote(key: String) = (waiting.remove(key)?.let { kept[key] = it } != null).also { delay(promoteMillis) }

        override suspend fun endOf(key: String) = (waiting[key] ?: kept[key])?.let { FollowedCopyEnd(size = 10, version = it) }

        override suspend fun delete(key: String) {
            kept -= key
            waiting -= key
        }

        override suspend fun deleteAllBut(keys: Set<String>) {
            kept.keys.retainAll(keys)
        }

        override suspend fun readSong(name: FollowedName): String? = null
        override suspend fun readSetlistDocument(name: FollowedName): String? = null

        override suspend fun readLibraryFile(key: String, fileName: String): ByteArray? = null

        override suspend fun stage(key: String): StagedFile? = null

        override suspend fun write(key: String, sink: ExportSink) = false

        private fun bundleOf(content: String) = FollowedBundle(
            setlist = Setlist(fileName = "x", title = content, description = "", date = LocalDate(2026, 12, 24), isArchived = false, entries = emptyList(), size = 0),
            songs = emptyList(),
        )
    }

    private class FakeDownloads : ImportDownloadRepository {
        var served = "one"
        var answer: SharedCopyCheck? = null
        var checks = 0
        var downloads = 0
        var downloadMillis = 0L

        fun stagedFile() = StagedFile(name = served, size = 1, sha256Hex = null)

        override suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck {
            checks++
            return answer ?: SharedCopyCheck.Version(served)
        }

        override suspend fun downloadSharedLink(link: SharedLink.Readable, maxSizeBytes: Long, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit): ImportDownload {
            downloads++
            delay(downloadMillis)
            return ImportDownload.File(name = "copy.zip", bytes = ByteArray(0), staged = stagedFile())
        }

        override suspend fun download(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) = throw NotImplementedError("Not expected to be called by this test.")

        override suspend fun downloadPicture(url: String, maxSizeBytes: Long) = throw NotImplementedError("Not expected to be called by this test.")
    }

    private class FakeStaging : ImportStagingRepository {
        val settled = mutableListOf<StagedFile>()

        override suspend fun deleteRequestsOf(files: Collection<StagedFile>) {
            settled += files
        }

        override suspend fun deleteOtherSessions() = Unit

        override suspend fun receiveArchive(announcedSize: Long?): ReceivedArchive = throw NotImplementedError("Not expected to be called by this test.")

        override suspend fun isIntact(file: StagedFile) = true
    }

    private companion object {
        val PREFERENCES = UserPreferences(
            isPerformanceModeEnabled = false,
            shouldShowArchivedSetlists = false,
            areChordsEnabled = true,
            areSetlistsEnabled = true,
            isMetronomeEnabled = true,
            fontScale = 1f,
            sortingMode = SortingMode.BY_TITLE,
            setlistSortingMode = SetlistSortingMode.BY_DATE,
            uiMode = UiMode.SYSTEM_DEFAULT,
            themeColor = UserPreferences.ThemeColor.CAMPFIRE,
            isAppIconThemed = true,
            isCoverArtEnabled = true,
            shouldNumberSections = true,
            language = AppLanguage.SYSTEM_DEFAULT,
            chordSpelling = UserPreferences.ChordSpelling.Default,
            transpositions = emptyMap(),
            foldedSections = emptyMap(),
            tagMatchMode = MatchMode.ANY,
            languageMatchMode = MatchMode.ANY,
            tagSortingMode = LabelSortingMode.BY_USAGE,
            languageSortingMode = LabelSortingMode.BY_USAGE,
        )
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * MINUTE
        val LINK = link(SyncProviderId.DROPBOX, listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"))
        val DRIVE_LINK = link(SyncProviderId.GOOGLE_DRIVE, listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"))
        val KEY = FollowedName.keyOf(LINK)

        fun link(provider: SyncProviderId, parts: List<String>) = checkNotNull(
            ShareLinks.create(provider = provider, kind = SharedLinkKind.SETLIST, shareId = "k3jq7abcdz2m5x6y", parts = parts, title = "Gig"),
        )
    }
}
