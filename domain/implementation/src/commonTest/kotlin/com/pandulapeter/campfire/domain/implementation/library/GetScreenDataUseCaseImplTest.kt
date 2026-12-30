/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.FollowedSongSettings
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.domain.implementation.FollowedRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.text.NormalizeTextUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The screen data is built in two halves, so that a setlist being written does not filter and sort the whole library
 * again; these pin both that and the way the states of the inputs decide the state of the result.
 */
class GetScreenDataUseCaseImplTest {

    private val setlists = MutableStateFlow<DataState<List<Setlist>>>(DataState.Idle(listOf(setlist("b", day = 1), setlist("a", day = 2))))
    private val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Idle(listOf(song("Yesterday"), song("Hey Jude"))))
    private val preferences = MutableStateFlow<DataState<UserPreferences>>(DataState.Idle(TEST_PREFERENCES))
    private val filter = MutableStateFlow(SongFilter())
    private val followed = MutableStateFlow<DataState<List<FollowedItem>>>(DataState.Idle(emptyList()))
    private val texts = mutableMapOf<String, String>()
    private val readFollowed = mutableListOf<String>()
    private val useCase = GetScreenDataUseCaseImpl(
        normalizeText = object : NormalizeTextUseCase {
            override fun invoke(text: String) = text.lowercase()
        },
        setlistRepository = object : SetlistRepositoryStub() {
            override val setlists = this@GetScreenDataUseCaseImplTest.setlists
        },
        songRepository = object : SongRepositoryStub() {
            override val songs = this@GetScreenDataUseCaseImplTest.songs
        },
        userPreferencesRepository = object : UserPreferencesRepositoryStub() {
            override val userPreferences = preferences
        },
        songContentRepository = object : SongContentRepositoryStub() {
            override suspend fun loadSongContent(fileName: String, useCache: Boolean) = texts[fileName]?.let { SongContent(fileName = fileName, text = it) }
        },
        followedRepository = object : FollowedRepositoryStub() {
            override val followed = this@GetScreenDataUseCaseImplTest.followed
            override suspend fun loadSongText(name: FollowedName) = texts[name.toString()].also { readFollowed += name.fileName }
        },
    )

    @Test
    fun `a setlist change does not rebuild the song list`() = runTest {
        val latest = collectScreenData()
        val first = latest.idle()

        setlists.value = DataState.Idle(setlists.value.data.orEmpty() + setlist("c", day = 3))
        val second = latest.first { it?.data?.setlists?.size == 3 }?.data

        assertSame(first.songSections, second?.songSections)
        assertEquals(listOf("Hey Jude", "Yesterday"), second?.songs?.map { it.title })
    }

    @Test
    fun `the setlists follow their own sorting mode without the songs being rebuilt`() = runTest {
        val latest = collectScreenData()
        val first = latest.idle()
        assertEquals(listOf("a", "b"), first.setlists.map { it.title })

        // The setlist first and the preference second, each awaited: the two halves are collected side by side, so two
        // changes made at once may arrive in either order.
        setlists.value = DataState.Idle(setlists.value.data.orEmpty() + setlist("c", day = 3))
        assertEquals(listOf("c", "a", "b"), latest.first { it?.data?.setlists?.size == 3 }?.data?.setlists?.map { it.title })
        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(setlistSortingMode = SetlistSortingMode.BY_TITLE))
        val second = latest.first { it?.data?.setlists?.firstOrNull()?.title == "a" }?.data

        assertEquals(listOf("a", "b", "c"), second?.setlists?.map { it.title })
        assertSame(first.songSections, second?.songSections)
    }

    @Test
    fun `by date the latest day is on top - one day’s setlists by title and the archived ones after`() = runTest {
        setlists.value = DataState.Idle(
            listOf(
                setlist("old", day = 1),
                setlist("zebra", day = 20),
                setlist("archived", day = 30, isArchived = true),
                setlist("Apple", day = 20),
                setlist("new", day = 25),
            ),
        )

        assertEquals(
            listOf("new", "Apple", "zebra", "old", "archived"),
            collectScreenData().idle().setlists.map { it.title },
        )
    }

    @Test
    fun `a song is listed as the player’s instrument reads it`() = runTest {
        val written = song("Yesterday")
        songs.value = DataState.Idle(listOf(written.copy(instrumentReadings = mapOf(UserPreferences.Instrument.UKULELE to written.copy(capo = 3)))))
        val latest = collectScreenData()
        assertEquals(listOf<Int?>(null), latest.idle().songs.map { it.capo })

        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(instrument = UserPreferences.Instrument.UKULELE))

        assertEquals(listOf<Int?>(3), latest.first { it?.data?.songs?.firstOrNull()?.capo != null }?.data?.songs?.map { it.capo })
    }

    @Test
    fun `followed songs and setlists are listed among the library’s and stand for none of it`() = runTest {
        follow(item(share = 1, "Imagine"))
        val data = collectScreenData().idle()

        assertEquals(listOf("Hey Jude", "Imagine", "Yesterday"), data.songs.map { it.title })
        assertEquals(listOf("a", "b", "followed 1"), data.listedSetlists.map { it.title })
        assertEquals(listOf("a", "b"), data.setlists.map { it.title })
        assertEquals(setOf("Hey Jude", "Yesterday"), data.unfilteredSongs.mapTo(mutableSetOf()) { it.title })
        assertEquals(listOf("Hey Jude", "Yesterday"), data.sortedSongs.map { it.title })
        assertEquals(listOf("Imagine"), data.followedSongs.map { it.title })
        assertEquals(emptyList(), readFollowed, "Nothing is alike, so no text is read.")
    }

    @Test
    fun `the marks are the first tags and combine with the others`() = runTest {
        songs.value = DataState.Idle(listOf(song("Yesterday").copy(tags = listOf("Slow")), song("Hey Jude")))
        follow(item(share = 1, "Imagine", tags = listOf("Slow")), item(share = 2, "Help", isDead = true))
        val latest = collectScreenData()

        val first = latest.idle()
        assertEquals(listOf(Tag.FOLLOWED to 1, Tag.NO_LONGER_UPDATED to 1, "Slow" to 2, Tag.NONE to 2), first.tags.map { it.name to it.songCount })
        assertEquals(listOf("Slow", Tag.NONE), first.libraryTags.map { it.name })

        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(tagMatchMode = MatchMode.ALL))
        filter.value = SongFilter(selectedTags = setOf(Tag.FOLLOWED, "Slow"))
        assertEquals(listOf("Imagine"), latest.first { it?.data?.songs?.size == 1 }?.data?.songs?.map { it.title })
    }

    @Test
    fun `the marks are offered where no song has a tag`() = runTest {
        follow(item(share = 1, "Imagine"))
        assertEquals(listOf(Tag.FOLLOWED), collectScreenData().idle().tags.map { it.name })
    }

    @Test
    fun `a followed song the library holds in the same version is listed as the library’s own`() = runTest {
        texts["yesterday.cho"] = "{title: Yesterday}\n[C]One\n"
        val (same, other) = item(share = 1, "Yesterday") to item(share = 2, "Yesterday")
        texts[same.songName()] = "{title:Yesterday}\n\n[C]One"
        texts[other.songName()] = "{title: Yesterday}\n[D]One"
        follow(same, other)

        assertEquals(setOf("hey_jude.cho", "yesterday.cho", other.songName()), collectScreenData().idle().songs.mapTo(mutableSetOf()) { it.fileName })
    }

    @Test
    fun `a song of two links is listed once and as followed while either works`() = runTest {
        val (dead, alive) = item(share = 1, "Imagine", isDead = true) to item(share = 2, "Imagine")
        texts[dead.songName()] = "[C]One"
        texts[alive.songName()] = "[C]One"
        follow(dead, alive)
        val latest = collectScreenData()
        assertEquals(listOf(alive.songName()), latest.idle().songs.filter { it.title == "Imagine" }.map { it.fileName })

        follow(dead)
        assertEquals(listOf(Tag.NO_LONGER_UPDATED), latest.first { it?.data?.followedLinks?.size == 1 }?.data?.tags?.map { it.name })
    }

    @Test
    fun `how a followed song is played does not rebuild the song list`() = runTest {
        val item = item(1, "Imagine")
        follow(item)
        val latest = collectScreenData()
        val first = latest.idle()

        follow(item.copy(link = item.link.copy(songSettings = mapOf("Imagine.cho" to FollowedSongSettings()))))
        setlists.value = DataState.Idle(setlists.value.data.orEmpty() + setlist("c", day = 3))
        val second = latest.first { it?.data?.setlists?.size == 3 }?.data

        assertEquals(3, first.songs.size)
        assertSame(first.songSections, second?.songSections)
    }

    @Test
    fun `the library is not read until the followed links are`() = runTest {
        followed.value = DataState.Loading(null)
        assertIs<DataState.Loading<ScreenData>>(collectScreenData().first { it?.data != null })
    }

    private fun follow(vararg items: FollowedItem) {
        followed.value = DataState.Idle(items.toList())
    }

    private fun FollowedItem.songName() = bundle!!.songs.single().fileName

    private fun item(share: Int, title: String, tags: List<String> = emptyList(), isDead: Boolean = false): FollowedItem {
        val link = checkNotNull(
            ShareLinks.create(
                provider = SyncProviderId.GOOGLE_DRIVE,
                kind = SharedLinkKind.SETLIST,
                shareId = "k3jq7abcdz2m5x6y",
                parts = listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz01234$share"),
                title = "Gig",
            ),
        )
        val key = FollowedName.keyOf(link)
        val dayMillis = 24 * 60 * 60 * 1000L
        return FollowedItem(
            link = FollowedLink(link = link, updatedAtEpochMillis = 0).let { if (isDead) it.failedAt(0).failedAt(dayMillis) else it },
            bundle = FollowedBundle(
                setlist = setlist("followed $share", day = 1).copy(fileName = "followed:$key/gig.setlist.json"),
                songs = listOf(song(title).copy(fileName = "followed:$key/$title.cho", tags = tags)),
            ),
        )
    }

    @Test
    fun `a song preference rebuilds the song list`() = runTest {
        val latest = collectScreenData()
        val first = latest.idle()

        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(sortingMode = SortingMode.BY_ARTIST))
        val second = latest.first { it?.data != null && it.data !== first }?.data

        assertNotSame(first.songSections, second?.songSections)
    }

    @Test
    fun `a failure beats a load which beats every input being idle`() = runTest {
        val latest = collectScreenData()
        latest.idle()

        songs.value = DataState.Loading(songs.value.data)
        latest.first { it is DataState.Loading }
        setlists.value = DataState.Failure(setlists.value.data)
        latest.first { it is DataState.Failure }
    }

    @Test
    fun `a load with no data carries the last good screen data`() = runTest {
        val latest = collectScreenData()
        val last = latest.idle()

        songs.value = DataState.Loading(null)
        val loading = latest.first { it is DataState.Loading }

        assertSame(last, loading?.data)
    }

    @Test
    fun `a filter value the other group counts down to nothing stays on the list with a zero - after the rest`() = runTest {
        songs.value = DataState.Idle(
            listOf(
                song("Yesterday", tags = listOf("Ballad"), languages = listOf("en")),
                song("Kalinka", tags = listOf("Folk"), languages = listOf("ru")),
                song("Katyusha", tags = listOf("Folk", "Ballad"), languages = listOf("ru")),
            )
        )
        filter.value = SongFilter(selectedLanguages = setOf("en"))
        val latest = collectScreenData()
        val screenData = latest.first { it?.data?.songs?.size == 1 }?.data

        assertEquals(listOf("Ballad" to 1, "Folk" to 0), screenData?.tags?.map { it.name to it.songCount })
        assertEquals(listOf("ru" to 2, "en" to 1), screenData?.languages?.map { it.code to it.songCount })

        filter.value = SongFilter(selectedTags = setOf("folk"))
        val narrowedByTag = latest.first { it?.data?.songs?.size == 2 }?.data

        assertEquals(listOf("ru" to 2, "en" to 0), narrowedByTag?.languages?.map { it.code to it.songCount })
    }

    @Test
    fun `a tag filter narrows the counts but leaves the whole library’s tags and languages`() = runTest {
        songs.value = DataState.Idle(
            listOf(
                song("Yesterday", tags = listOf("Ballad"), languages = listOf("en")),
                song("Kalinka", tags = listOf("Folk"), languages = listOf("ru")),
                song("Katyusha", tags = listOf("Folk", "Ballad"), languages = listOf("ru")),
            )
        )
        filter.value = SongFilter(selectedTags = setOf("folk"))
        val screenData = collectScreenData().first { it?.data?.songs?.size == 2 }?.data

        assertEquals(listOf("ru" to 2, "en" to 0), screenData?.languages?.map { it.code to it.songCount })
        assertEquals(listOf("Ballad" to 2, "Folk" to 2), screenData?.libraryTags?.map { it.name to it.songCount })
        assertEquals(listOf("ru" to 2, "en" to 1), screenData?.libraryLanguages?.map { it.code to it.songCount })
    }

    @Test
    fun `the song list carries the filter and the preferences it was built for`() = runTest {
        filter.value = SongFilter(selectedTags = setOf("Folk"), selectedLanguages = setOf("ru"))
        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(tagMatchMode = MatchMode.ALL))

        val screenData = collectScreenData().first { it?.data?.tagMatchMode == MatchMode.ALL }?.data

        assertEquals(SongFilter(selectedTags = setOf("Folk"), selectedLanguages = setOf("ru")), screenData?.songFilter)
        assertEquals(SortingMode.BY_TITLE, screenData?.sortingMode)
        assertEquals(MatchMode.ALL, screenData?.tagMatchMode)
        assertEquals(MatchMode.ANY, screenData?.languageMatchMode)
    }

    @Test
    fun `a filter that leaves the same songs still emits a new value`() = runTest {
        songs.value = DataState.Idle(listOf(song("Yesterday", tags = listOf("Demo")), song("Hey Jude", tags = listOf("Demo"))))
        val latest = collectScreenData()
        val first = latest.idle()

        filter.value = SongFilter(selectedTags = setOf("Demo"))
        val second = latest.first { it?.data?.songFilter?.selectedTags == setOf("Demo") }?.data

        assertEquals(first.songs, second?.songs)
    }

    @Test
    fun `several selected languages mean any of them or every one of them as the preferences say`() = runTest {
        songs.value = DataState.Idle(
            listOf(
                song("Yesterday", languages = listOf("en")),
                song("Kalinka", languages = listOf("ru")),
                song("Moscow Nights", languages = listOf("en", "ru")),
                song("Untitled"),
            )
        )
        filter.value = SongFilter(selectedLanguages = setOf("en", "ru"))
        val latest = collectScreenData()

        assertEquals(listOf("Kalinka", "Moscow Nights", "Yesterday"), latest.first { it?.data?.songs?.size == 3 }?.data?.songs?.map { it.title })

        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(languageMatchMode = MatchMode.ALL))
        assertEquals(listOf("Moscow Nights"), latest.first { it?.data?.songs?.size == 1 }?.data?.songs?.map { it.title })

        filter.value = SongFilter(selectedLanguages = setOf("en", SongLanguage.UNKNOWN))
        assertEquals(emptyList(), latest.first { it?.data?.songs?.isEmpty() == true }?.data?.songs)
    }

    @Test
    fun `the songs without a tag are offered last whatever their number - and only beside a real tag`() = runTest {
        val latest = collectScreenData()
        assertEquals(emptyList(), latest.idle().tags, "A library nobody has tagged")

        songs.value = DataState.Idle(listOf(song("Yesterday", tags = listOf("Ballad")), song("Kalinka"), song("Katyusha")))
        val partlyTagged = latest.first { it?.data?.unfilteredSongs?.size == 3 }?.data
        assertEquals(listOf("Ballad" to 1, Tag.NONE to 2), partlyTagged?.tags?.map { it.name to it.songCount })
        assertEquals(partlyTagged?.tags, partlyTagged?.libraryTags)

        songs.value = DataState.Idle(listOf(song("Yesterday", tags = listOf("Ballad"))))
        assertEquals(listOf("Ballad"), latest.first { it?.data?.unfilteredSongs?.size == 1 }?.data?.tags?.map { it.name }, "Every song tagged")
    }

    @Test
    fun `the songs without a tag are selected like any tag - never beside a real one when every tag is asked for`() = runTest {
        songs.value = DataState.Idle(listOf(song("Yesterday", tags = listOf("Ballad")), song("Kalinka", tags = listOf("Folk")), song("Katyusha")))
        filter.value = SongFilter(selectedTags = setOf(Tag.NONE))
        val latest = collectScreenData()
        assertEquals(listOf("Katyusha"), latest.first { it?.data?.songs?.size == 1 }?.data?.songs?.map { it.title })

        filter.value = SongFilter(selectedTags = setOf(Tag.NONE, "folk"))
        assertEquals(listOf("Kalinka", "Katyusha"), latest.first { it?.data?.songs?.size == 2 }?.data?.songs?.map { it.title })

        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(tagMatchMode = MatchMode.ALL))
        assertEquals(emptyList(), latest.first { it?.data?.songs?.isEmpty() == true }?.data?.songs)
    }

    @Test
    fun `the language filter counts the songs without a tag down to nothing without taking them off the list`() = runTest {
        songs.value = DataState.Idle(
            listOf(
                song("Yesterday", tags = listOf("Ballad"), languages = listOf("en")),
                song("Kalinka", tags = listOf("Folk"), languages = listOf("ru")),
                song("Katyusha", languages = listOf("ru")),
            )
        )
        filter.value = SongFilter(selectedLanguages = setOf("en"))
        val screenData = collectScreenData().first { it?.data?.songs?.size == 1 }?.data

        assertEquals(listOf("Ballad" to 1, "Folk" to 0, Tag.NONE to 0), screenData?.tags?.map { it.name to it.songCount })
    }

    @Test
    fun `the songs without a tag stay selected for nothing once every song has one`() = runTest {
        songs.value = DataState.Idle(listOf(song("Yesterday", tags = listOf("Ballad")), song("Kalinka", tags = listOf("Folk"))))
        filter.value = SongFilter(selectedTags = setOf(Tag.NONE))

        assertEquals(listOf("Kalinka", "Yesterday"), collectScreenData().first { it?.data?.songFilter == filter.value }?.data?.songs?.map { it.title })
    }

    @Test
    fun `an unreadable setlist folder does not hide the songs`() = runTest {
        setlists.value = DataState.Failure(null)

        val screenData = assertIs<DataState.Failure<ScreenData>>(collectScreenData().first { it != null }).data

        assertEquals(listOf("Hey Jude", "Yesterday"), screenData?.songs?.map { it.title })
        assertEquals(emptyList(), screenData?.setlists)
        assertEquals(false, screenData?.isWholeLibrary)
    }

    @Test
    fun `an unreadable song folder does not hide the setlists`() = runTest {
        songs.value = DataState.Failure(null)

        val screenData = assertIs<DataState.Failure<ScreenData>>(collectScreenData().first { it != null }).data

        assertEquals(listOf("a", "b"), screenData?.setlists?.map { it.title })
        assertEquals(emptyList(), screenData?.songs)
        assertEquals(false, screenData?.isWholeLibrary)
    }

    @Test
    fun `unreadable preferences sort by the defaults`() = runTest {
        songs.value = DataState.Idle(listOf(song("Hey Jude", artist = "Zed"), song("Yesterday", artist = "Abba")))
        preferences.value = DataState.Failure(null)

        val screenData = assertIs<DataState.Failure<ScreenData>>(collectScreenData().first { it != null }).data

        assertEquals(listOf("Yesterday", "Hey Jude"), screenData?.songs?.map { it.title })
        assertEquals(listOf("a", "b"), screenData?.setlists?.map { it.title })
        assertEquals(true, screenData?.isWholeLibrary)
    }

    @Test
    fun `a part that is still loading is not filled in`() = runTest {
        setlists.value = DataState.Loading(null)

        val state = assertIs<DataState.Loading<ScreenData>>(collectScreenData().first { it != null })

        assertEquals(null, state.data)
    }

    @Test
    fun `a failure after a complete read carries the complete library`() = runTest {
        val latest = collectScreenData()
        val last = latest.idle()

        setlists.value = DataState.Failure(null)
        val failure = latest.first { it is DataState.Failure }

        assertSame(last, failure?.data)
        assertTrue(last.isWholeLibrary)
    }

    @Test
    fun `a partial value is never cached`() = runTest {
        setlists.value = DataState.Failure(null)
        val latest = collectScreenData()
        assertFalse(assertIs<DataState.Failure<ScreenData>>(latest.first { it != null }).data?.isWholeLibrary ?: true)

        songs.value = DataState.Loading(null)
        latest.first { it is DataState.Failure && it.data == null }

        setlists.value = DataState.Idle(listOf(setlist("a", day = 1)))
        songs.value = DataState.Idle(listOf(song("Yesterday")))
        val complete = assertIs<DataState.Idle<ScreenData>>(latest.first { it is DataState.Idle }).data
        assertTrue(complete.isWholeLibrary)

        setlists.value = DataState.Failure(null)
        assertSame(complete, latest.first { it is DataState.Failure }?.data)
    }

    @Test
    fun `the whole library comes sorted the way the song list is - in both orders`() = runTest {
        songs.value = DataState.Idle(
            listOf(song("Yesterday"), song("1999", artist = "Prince"), song("¿Quién será?", artist = "Pedro Infante"), song("Hey Jude")),
        )
        val latest = collectScreenData()

        val byTitle = latest.idle()
        assertEquals(listOf("1999", "¿Quién será?", "Hey Jude", "Yesterday"), byTitle.sortedSongs.map { it.title })
        assertEquals(byTitle.songs, byTitle.sortedSongs)

        preferences.value = DataState.Idle(TEST_PREFERENCES.copy(sortingMode = SortingMode.BY_ARTIST))
        val byArtist = latest.first { it?.data?.sortingMode == SortingMode.BY_ARTIST }?.data
        assertEquals(byArtist?.songs, byArtist?.sortedSongs)
        // The other two are by The Beatles, sorted under B.
        assertEquals(listOf("Hey Jude", "Yesterday", "¿Quién será?", "1999"), byArtist?.sortedSongs?.map { it.title })
    }

    @Test
    fun `a filter narrows the sorted library without sorting it again`() = runTest {
        songs.value = DataState.Idle(
            listOf(song("Yesterday", tags = listOf("Folk")), song("Kalinka"), song("Hey Jude", tags = listOf("Folk")), song("Bésame mucho")),
        )
        val latest = collectScreenData()
        val first = latest.idle()

        filter.value = SongFilter(selectedTags = setOf("Folk"))
        val narrowed = latest.first { it?.data?.songFilter?.selectedTags == setOf("Folk") }?.data

        assertEquals(listOf("Hey Jude", "Yesterday"), narrowed?.songs?.map { it.title })
        assertEquals(first.sortedSongs.filter { "Folk" in it.tags }, narrowed?.songs)
        assertSame(first.sortedSongs, narrowed?.sortedSongs)
    }

    /**
     * One collection for the whole test, since what is under test is what a collection reuses from one emission to
     * the next. The use case builds on [kotlinx.coroutines.Dispatchers.Default], so the emissions are awaited rather
     * than stepped through.
     */
    private fun TestScope.collectScreenData(): StateFlow<DataState<ScreenData>?> {
        val latest = MutableStateFlow<DataState<ScreenData>?>(null)
        backgroundScope.launch { useCase(filter).collect { latest.value = it } }
        return latest
    }

    private suspend fun StateFlow<DataState<ScreenData>?>.idle() = assertIs<DataState.Idle<ScreenData>>(first { it != null }).data

    private companion object {
        fun setlist(title: String, day: Int = 1, isArchived: Boolean = false) =
            testSetlist(fileName = "$title.setlist.json", date = LocalDate(2026, 9, day), isArchived = isArchived)

        fun song(
            title: String,
            tags: List<String> = emptyList(),
            languages: List<String> = emptyList(),
            artist: String = "The Beatles",
        ) = testSong(fileName = "${title.lowercase().replace(' ', '_')}.cho", title = title, artist = artist, tags = tags, languages = languages)
    }
}
