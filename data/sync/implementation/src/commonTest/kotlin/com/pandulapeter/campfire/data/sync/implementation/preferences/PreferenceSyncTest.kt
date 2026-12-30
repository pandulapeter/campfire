/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.preferences

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.FakeUserPreferencesRepository
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.defaultUserPreferences
import com.pandulapeter.campfire.data.sync.implementation.preferencesDocument
import com.pandulapeter.campfire.data.sync.implementation.merge.FolderDocumentJson
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The preferences several devices of one folder share by category, each device with the base its last run left. */
class PreferenceSyncTest {

    private val folder = FakeSyncProvider()

    @Test
    fun `devices share the categories they picked and keep the others`() = runTest {
        val phone = device { copy(isDockTunerEnabled = false, songLayout = SongLayout.CONTINUOUS) }
        val desktop = device()
        phone.share()
        phone.run()
        desktop.share()
        desktop.run()
        desktop.answer(PreferenceSync.Answer.USE_SHARED)
        desktop.run()

        assertFalse(desktop.current.isDockTunerEnabled)
        assertEquals(SongLayout.AUTOMATIC, desktop.current.songLayout)

        desktop.change { copy(isDockMetronomeEnabled = false, fontScale = 2f) }
        desktop.run()
        phone.run()

        assertFalse(phone.current.isDockMetronomeEnabled)
        assertEquals(1f, phone.current.fontScale)
    }

    @Test
    fun `a device sharing nothing neither changes nor loses what the others share`() = runTest {
        val sharing = device { copy(language = AppLanguage.HUNGARIAN) }
        val other = device { copy(capos = mapOf(SONG to 2)) }
        sharing.share()
        sharing.run()
        val shared = settings()

        other.run()

        assertEquals(shared, settings())
        assertEquals(AppLanguage.SYSTEM_DEFAULT, other.current.language)
    }

    @Test
    fun `a device whose preferences differ asks and touches neither side until it is answered`() = runTest {
        val first = device { copy(areLyricsBold = true) }
        val second = device { copy(lineSpacing = 1) }
        first.share()
        first.run()
        val shared = settings()
        second.share()
        second.run()
        second.run()

        assertEquals(setOf(PreferenceCategory.TEXT), second.current.preferenceSync.undecided)
        assertTrue(second.current.preferenceSync.isQuestionPending)
        assertEquals(shared, settings())
        assertFalse(second.current.areLyricsBold)
        assertEquals(1, second.current.lineSpacing)
    }

    @Test
    fun `answering with this device replaces the preferences everywhere`() = runTest {
        val first = device { copy(areLyricsBold = true) }
        val second = device { copy(lineSpacing = 1) }
        first.share()
        first.run()
        second.share()
        second.run()
        second.answer(PreferenceSync.Answer.USE_THIS_DEVICE)
        second.run()
        first.run()

        assertFalse(first.current.areLyricsBold)
        assertEquals(1, first.current.lineSpacing)
        assertFalse(second.current.preferenceSync.isQuestionPending)
        assertNull(second.current.preferenceSync.answer)
    }

    @Test
    fun `a device that never picked takes the categories the others share`() = runTest {
        val first = device()
        first.share(PreferenceCategory.TEXT, PreferenceCategory.SONG_LAYOUT)
        first.run()
        val second = device()
        second.share()
        second.run()

        assertEquals(setOf(PreferenceCategory.TEXT, PreferenceCategory.SONG_LAYOUT), second.current.preferenceSync.categories)
        assertFalse(second.current.preferenceSync.isQuestionPending)
    }

    @Test
    fun `a category switched back on asks rather than undoing what the others changed meanwhile`() = runTest {
        val first = device()
        val second = device()
        listOf(first, second).forEach { it.share(); it.run() }
        second.change { copy(preferenceSync = preferenceSync.withCategory(PreferenceCategory.TEXT, isSelected = false)) }
        second.run()
        first.change { copy(areLyricsBold = true) }
        first.run()
        second.run()
        assertFalse(second.current.areLyricsBold)

        second.change { copy(preferenceSync = preferenceSync.withCategory(PreferenceCategory.TEXT, isSelected = true)) }
        second.run()

        assertEquals(setOf(PreferenceCategory.TEXT), second.current.preferenceSync.undecided)
        first.run()
        assertTrue(first.current.areLyricsBold)
    }

    @Test
    fun `a device connected again asks rather than overwriting the folder`() = runTest {
        val first = device()
        val second = device()
        listOf(first, second).forEach { it.share(); it.run() }
        second.base = null
        second.change { copy(areLyricsBold = true) }
        first.change { copy(lineSpacing = 2) }
        first.run()
        second.run()

        assertEquals(setOf(PreferenceCategory.TEXT), second.current.preferenceSync.undecided)
        first.run()
        assertFalse(first.current.areLyricsBold)
    }

    @Test
    fun `changes to different settings of one category both survive`() = runTest {
        val first = device()
        val second = device()
        listOf(first, second).forEach { it.share(); it.run() }
        first.change { copy(areLyricsBold = true) }
        second.change { copy(lineSpacing = 2) }
        listOf(first, second, first).forEach { it.run() }

        listOf(first, second).forEach {
            assertTrue(it.current.areLyricsBold)
            assertEquals(2, it.current.lineSpacing)
        }
    }

    @Test
    fun `a value a newer version wrote is kept and does not stop the rest`() = runTest {
        put("""{"version":1,"songs":{},"settings":{"text":{"lineSpacing":99,"chordDistance":0,"boldLyrics":false,"font":"serif"},"later":{"a":1}}}""")
        val device = device()
        device.share(PreferenceCategory.TEXT)
        device.run()
        device.change { copy(areLyricsBold = true) }
        device.run()

        assertEquals(json("""{"text":{"lineSpacing":99,"chordDistance":0,"boldLyrics":true,"font":"serif"},"later":{"a":1}}"""), settings())
        assertEquals(0, device.current.lineSpacing)
    }

    @Test
    fun `a setting the last version did not know asks rather than being decided by its default`() = runTest {
        val device = device()
        device.share(PreferenceCategory.TEXT)
        device.run()
        put("""{"version":1,"songs":{},"settings":{"text":{"lineSpacing":0,"boldLyrics":true}}}""")
        device.base = SyncedPreferencesDocument.withoutFieldsNotOwnedBy(
            base = json("""{"version":1,"songs":{},"settings":{"text":{"lineSpacing":0,"boldLyrics":true}}}"""),
            ownedByWriter = SyncedPreferencesDocument.OWNED_FIELDS - "settings.text.boldLyrics",
        )
        device.run()

        assertEquals(setOf(PreferenceCategory.TEXT), device.current.preferenceSync.undecided)
        assertEquals(json("""{"text":{"lineSpacing":0,"boldLyrics":true}}"""), settings())
    }

    @Test
    fun `two devices each leaving out another part of a setlist’s PDF still print its songs`() = runTest {
        val first = device()
        val second = device()
        listOf(first, second).forEach { it.share(); it.run() }
        first.change { copy(printSettings = printSettings.copy(includeSetlistOverview = false)) }
        second.change { copy(printSettings = printSettings.copy(includeSongSheets = false)) }
        repeat(2) { listOf(first, second).forEach { it.run() } }

        listOf(first, second).forEach { assertTrue(it.current.printSettings.includeSongSheets) }
    }

    @Test
    fun `a settled folder is not written again`() = runTest {
        val first = device()
        val second = device()
        repeat(2) { listOf(first, second).forEach { it.share(); it.run() } }
        val revision = folder.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second
        listOf(first, second).forEach { it.run() }

        assertEquals(revision, folder.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second)
    }

    @Test
    fun `every setting reads back what it writes and changes no other`() {
        val preferences = defaultUserPreferences()
        assertEquals(SyncedSettings.all.size, SyncedSettings.all.map { it.path }.toSet().size)
        assertEquals(PreferenceCategory.entries.toSet(), SyncedSettings.all.map { it.category }.toSet())
        SyncedSettings.all.forEach { setting ->
            val before = setting.read(preferences)
            val other = CANDIDATES.firstOrNull { it != before && setting.isReadable(it) } ?: error("No other value for ${setting.path}")
            val changed = setting.write(preferences, other)
            assertEquals(other, setting.read(changed), setting.path)
            assertEquals(preferences, setting.write(changed, before), setting.path)
            SyncedSettings.all.filter { it !== setting }.forEach { assertEquals(it.read(preferences), it.read(changed), "${setting.path} changed ${it.path}") }
        }
    }

    private fun device(preferences: UserPreferences.() -> UserPreferences = { this }) = Sharing(FakeUserPreferencesRepository(defaultUserPreferences().preferences()))

    private fun settings() = FolderDocumentJson.decode(folder.documents.getValue(SyncedPreferencesDocument.FILE_NAME).first)?.get("settings")

    private fun put(document: String) {
        folder.documents[SyncedPreferencesDocument.FILE_NAME] = document.encodeToByteArray() to "put"
    }

    private inner class Sharing(private val repository: FakeUserPreferencesRepository) {

        var base: JsonObject? = null
        val current get() = repository.current
        private val document = preferencesDocument(
            FakeLibraryFileLocalSource(files = mapOf(SyncKey(kind = LibraryCollections.SONGS, name = SONG) to SONG.encodeToByteArray())),
            repository,
        )

        suspend fun change(change: UserPreferences.() -> UserPreferences) = repository.updateUserPreferences { it.change() }

        suspend fun share(vararg categories: PreferenceCategory) = change {
            copy(preferenceSync = preferenceSync.withEnabled(true).let { if (categories.isEmpty()) it else it.copy(categories = categories.toSet()) })
        }

        suspend fun answer(answer: PreferenceSync.Answer) = change { copy(preferenceSync = preferenceSync.copy(answer = answer)) }

        suspend fun run() {
            base = document.synchronize(
                provider = folder,
                base = base,
                unchanged = null,
                keptFileNames = emptyList(),
                heldFiles = emptyList(),
                onLocalSettled = {},
            )?.document
        }
    }

    private companion object {
        const val SONG = "a.cho"

        fun json(text: String) = Json.parseToJsonElement(text).jsonObject

        /** Values of every shape and every id a setting takes, of which each one finds one that is not its default. */
        val CANDIDATES = Json.parseToJsonElement(
            """[true, false, 1, 2, 12, 15, 432, "hu", "red", "dark", "continuous", "flats", "german", "ukulele",
                "letter", {"guitar": "guitar_drop_d"}, {"3/4": ["accent", "normal", "muted"]}]""",
        ).jsonArray + listOf(
            SortingMode.entries.map { it.id },
            SetlistSortingMode.entries.map { it.id },
            LabelSortingMode.entries.map { it.id },
            MatchMode.entries.map { it.id },
            PageTurn.entries.map { it.id },
            ChordNames.entries.map { it.id },
        ).flatten().map(::JsonPrimitive)
    }
}
