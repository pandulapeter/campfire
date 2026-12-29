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

import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.FakeUserPreferencesRepository
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.defaultUserPreferences
import com.pandulapeter.campfire.data.sync.implementation.preferencesDocument
import com.pandulapeter.campfire.data.sync.implementation.encoded
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDocument
import com.pandulapeter.campfire.data.sync.implementation.merge.FolderDocumentJson
import com.pandulapeter.campfire.testing.HardName
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncedPreferencesTest {

    // The base's writer

    @Test
    fun `a base written by 4_7_0 loses the fields it did not own`() = assertEquals(
        Json.parseToJsonElement(
            """{"version":1,"songs":{"a.cho":{"transposition":1,"tempo":90,"capo":2,"later":true}},"chords":{"guitar":{"F:0.4.7":"x x 3 2 1 1"}},"other":1}""",
        ),
        SyncedPreferencesDocument.withoutFieldsNotOwnedBy(
            Json.parseToJsonElement(
                """{"version":1,"songs":{"a.cho":{"transposition":1,"tempo":90,"capo":2,"later":true,"beatLevels":{"3/4":["accent","normal","muted"]}},""" +
                    """"b.cho":{"beatLevels":{"4/4":["accent","normal","normal","normal"]}}},"chords":{"guitar":{"F:0.4.7":"x x 3 2 1 1"}},""" +
                    """"tags":{"christmas":"red"},"other":1}""",
            ).jsonObject,
            SyncedPreferencesDocument.OWNED_FIELDS_OF_4_7_0,
        ),
    )

    @Test
    fun `a base written by a version that owns every field is kept as it is`() {
        val base = Json.parseToJsonElement(
            """{"version":1,"songs":{"a.cho":{"beatLevels":{"3/4":["accent","normal","muted"]}}},"tags":{"christmas":"red"}}""",
        ).jsonObject
        assertEquals(base, SyncedPreferencesDocument.withoutFieldsNotOwnedBy(base, SyncedPreferencesDocument.OWNED_FIELDS))
    }

    // The merge

    @Test
    fun `two devices that changed different songs both keep their change`() = assertEquals(
        document("""{"a.cho":{"transposition":3},"b.cho":{"capo":2}}"""),
        merge(
            base = """{"a.cho":{"transposition":1}}""",
            local = """{"a.cho":{"transposition":3}}""",
            remote = """{"a.cho":{"transposition":1},"b.cho":{"capo":2}}""",
        ),
    )

    @Test
    fun `two devices that changed songs of any name both keep their changes`() {
        fun songs(vararg songs: Pair<String, Int>) = songs.joinToString(prefix = "{", postfix = "}") { (name, capo) -> "${JsonPrimitive(name)}:{\"capo\":$capo}" }
        HardName.entries.map { "${it.text}.cho" }.zipWithNext().forEach { (mine, theirs) ->
            assertEquals(document(songs(mine to 2, theirs to 3)), merge(base = songs(mine to 1, theirs to 1), local = songs(mine to 2, theirs to 1), remote = songs(mine to 1, theirs to 3)), "$mine and $theirs")
        }
    }

    @Test
    fun `two devices that changed different fields of one song both keep their change`() = assertEquals(
        document("""{"a.cho":{"transposition":3,"tempo":90}}"""),
        merge(
            base = """{"a.cho":{"transposition":1,"tempo":120}}""",
            local = """{"a.cho":{"transposition":3,"tempo":120}}""",
            remote = """{"a.cho":{"transposition":1,"tempo":90}}""",
        ),
    )

    @Test
    fun `a value removed on one side is removed`() = assertEquals(
        document("""{}"""),
        merge(
            base = """{"a.cho":{"capo":2}}""",
            local = """{"a.cho":{"capo":2}}""",
            remote = """{}""",
        ),
    )

    @Test
    fun `a change beats a removal`() = assertEquals(
        document("""{"a.cho":{"capo":4}}"""),
        merge(
            base = """{"a.cho":{"capo":2}}""",
            local = """{}""",
            remote = """{"a.cho":{"capo":4}}""",
        ),
    )

    @Test
    fun `two different changes of one value keep this device’s`() = assertEquals(
        document("""{"a.cho":{"capo":4}}"""),
        merge(
            base = """{"a.cho":{"capo":2}}""",
            local = """{"a.cho":{"capo":4}}""",
            remote = """{"a.cho":{"capo":5}}""",
        ),
    )

    @Test
    fun `without a base nothing is removed`() = assertEquals(
        document("""{"a.cho":{"capo":4},"b.cho":{"tempo":100}}"""),
        merge(
            base = null,
            local = """{"a.cho":{"capo":4}}""",
            remote = """{"b.cho":{"tempo":100}}""",
        ),
    )

    @Test
    fun `a song both sides took a different field off is dropped`() = assertEquals(
        document("""{}"""),
        merge(
            base = """{"a.cho":{"capo":2,"tempo":100}}""",
            local = """{"a.cho":{"tempo":100}}""",
            remote = """{"a.cho":{"capo":2}}""",
        ),
    )

    @Test
    fun `a song reset here keeps the field another device changed`() = assertEquals(
        document("""{"a":{"capo":3}}"""),
        merge(
            base = """{"a":{"transposition":2}}""",
            local = """{}""",
            remote = """{"a":{"transposition":2,"capo":3}}""",
        ),
    )

    @Test
    fun `a song reset elsewhere keeps the field changed here`() = assertEquals(
        document("""{"a":{"capo":3}}"""),
        merge(
            base = """{"a":{"transposition":2}}""",
            local = """{"a":{"transposition":2,"capo":3}}""",
            remote = """{}""",
        ),
    )

    // The document

    @Test
    fun `what this version does not know is carried over from the base`() {
        val base = Json.parseToJsonElement(
            """{"version":2,"settings":{"theme":"dark"},"songs":{"a.cho":{"capo":2,"strumming":"DDU"}}}""",
        ).jsonObject
        assertEquals(
            Json.parseToJsonElement(
                """{"version":2,"settings":{"theme":"dark"},"songs":{"a.cho":{"strumming":"DDU"},"b.cho":{"tempo":90}}}""",
            ),
            SyncedPreferencesDocument.localDocument(base = base, preferences = SyncedPreferences(tempos = mapOf("b.cho" to 90))),
        )
    }

    @Test
    fun `a value this version cannot read is carried over from the base`() = assertEquals(
        document("""{"a.cho":{"tempo":400}}"""),
        SyncedPreferencesDocument.localDocument(base = document("""{"a.cho":{"tempo":400,"capo":2}}"""), preferences = SyncedPreferences()),
    )

    @Test
    fun `a value set here replaces one this version cannot read`() = assertEquals(
        document("""{"a.cho":{"tempo":120,"capo":2}}"""),
        SyncedPreferencesDocument.localDocument(
            base = document("""{"a.cho":{"tempo":400,"capo":2}}"""),
            preferences = SyncedPreferences(tempos = mapOf("a.cho" to 120), capos = mapOf("a.cho" to 2)),
        ),
    )

    @Test
    fun `every value cleared here is left out of what this device holds`() = assertEquals(
        document("""{}"""),
        SyncedPreferencesDocument.localDocument(
            base = document(
                """{"a.cho":{"transposition":1,"tempo":90,"capo":2,"autoScrollSpeed":130,"beatLevels":{"3/4":["accent","normal","muted"]}}}""",
            ),
            preferences = SyncedPreferences(),
        ),
    )

    @Test
    fun `values that could not have been written are not read`() = assertEquals(
        SyncedPreferences(transpositions = mapOf("a.cho" to 2), tempos = mapOf("a.cho" to 120)),
        SyncedPreferencesDocument.preferencesOf(
            Json.parseToJsonElement(
                """{"songs":{"a.cho":{"transposition":2,"tempo":120,"capo":40},"b.cho":{"tempo":"fast","transposition":0},"c.cho":3}}""",
            ).jsonObject,
        ),
    )

    @Test
    fun `the same preferences are always the same bytes`() = assertEquals(
        FolderDocumentJson.encode(Json.parseToJsonElement("""{"songs":{"b.cho":{"tempo":1},"a.cho":{"capo":1}},"version":1}""").jsonObject)
            .decodeToString(),
        FolderDocumentJson.encode(Json.parseToJsonElement("""{"version":1,"songs":{"a.cho":{"capo":1},"b.cho":{"tempo":1}}}""").jsonObject)
            .decodeToString(),
    )

    @Test
    fun `a document that is not one is read as none`() = assertNull(FolderDocumentJson.decode("[1, 2".encodeToByteArray()))

    @Test
    fun `a folder document nested past the bound reads as unreadable`() {
        val text = "{\"songs\":{},\"x\":" + "[".repeat(100_000) + "]".repeat(100_000) + "}"

        assertNull(FolderDocumentJson.decode(text.encodeToByteArray()))
    }

    @Test
    fun `a folder document past the token budget reads as unreadable`() {
        val text = "{\"songs\":{},\"x\":[" + List(600_001) { "0" }.joinToString(",") + "]}"

        assertNull(FolderDocumentJson.decode(text.encodeToByteArray()))
    }

    @Test
    fun `a value changed here during the merge is kept`() {
        val preferences = defaultUserPreferences(transpositions = mapOf("a.cho" to 5, "b.cho" to 1))
        val applied = SyncedPreferences(transpositions = mapOf("a.cho" to 2, "b.cho" to 3)).applyTo(
            preferences = preferences,
            since = SyncedPreferences(transpositions = mapOf("a.cho" to 1, "b.cho" to 1)),
        )
        assertEquals(mapOf("a.cho" to 5, "b.cho" to 3), applied.transpositions)
    }

    @Test
    fun `a song’s accents are read and written beside its other values`() {
        val preferences = SyncedPreferences(tempos = mapOf("a.cho" to 96), beatLevels = mapOf("a.cho" to mapOf("3/4" to listOf("accent", "normal", "muted"))))
        val document = document("""{"a.cho":{"tempo":96,"beatLevels":{"3/4":["accent","normal","muted"]}}}""")
        assertEquals(document, SyncedPreferencesDocument.localDocument(base = null, preferences = preferences))
        assertEquals(preferences, SyncedPreferencesDocument.preferencesOf(document))
    }

    @Test
    fun `a song’s scroll speed is read and written beside its other values - one out of range left out`() {
        val preferences = SyncedPreferences(capos = mapOf("a.cho" to 2), autoScrollSpeeds = mapOf("a.cho" to 130))
        val document = document("""{"a.cho":{"capo":2,"autoScrollSpeed":130}}""")
        assertEquals(document, SyncedPreferencesDocument.localDocument(base = null, preferences = preferences))
        assertEquals(preferences, SyncedPreferencesDocument.preferencesOf(document))
        assertEquals(emptyMap(), SyncedPreferencesDocument.preferencesOf(document("""{"a.cho":{"autoScrollSpeed":4000}}""")).autoScrollSpeeds)
    }

    @Test
    fun `a song’s accents holding a signature this version cannot read pass through whole`() {
        val base = document("""{"a.cho":{"beatLevels":{"3/4":["accent","normal","normal"],"5/4":[1,2,3,4,5]}}}""")
        assertEquals(SyncedPreferences(), SyncedPreferencesDocument.preferencesOf(base))
        assertEquals(base, SyncedPreferencesDocument.localDocument(base = base, preferences = SyncedPreferences()))
    }

    @Test
    fun `two devices that accented different signatures of one song both keep their change`() = assertEquals(
        document("""{"a.cho":{"beatLevels":{"3/4":["accent","muted","muted"],"6/8":["accent","normal","normal","accent","normal","muted"]}}}"""),
        merge(
            base = """{"a.cho":{"beatLevels":{"3/4":["accent","normal","normal"]}}}""",
            local = """{"a.cho":{"beatLevels":{"3/4":["accent","muted","muted"]}}}""",
            remote = """{"a.cho":{"beatLevels":{"3/4":["accent","normal","normal"],"6/8":["accent","normal","normal","accent","normal","muted"]}}}""",
        ),
    )

    // The chords

    private fun chordsDocument(chords: String) = JsonObject(
        mapOf("version" to JsonPrimitive(1), "songs" to JsonObject(emptyMap()), "chords" to Json.parseToJsonElement(chords)),
    )

    @Test
    fun `two devices that chose shapes for different chords both keep their choice and this device’s wins for one chord`() = assertEquals(
        chordsDocument("""{"guitar":{"F:0.4.7":"x x 3 2 1 1","G:0.4.7":"3 2 0 0 3 3","C:0.4.7":"x 3 5 5 5 3"}}"""),
        SyncedPreferencesDocument.merge(
            base = chordsDocument("""{"guitar":{"C:0.4.7":"x 3 2 0 1 0"}}"""),
            local = chordsDocument("""{"guitar":{"C:0.4.7":"x 3 5 5 5 3","F:0.4.7":"x x 3 2 1 1"}}"""),
            remote = chordsDocument("""{"guitar":{"C:0.4.7":"8 10 10 9 8 8","G:0.4.7":"3 2 0 0 3 3"}}"""),
        ),
    )

    @Test
    fun `a choice beats a reset`() = assertEquals(
        chordsDocument("""{"guitar":{"C:0.4.7":"x 3 5 5 5 3"}}"""),
        SyncedPreferencesDocument.merge(
            base = chordsDocument("""{"guitar":{"C:0.4.7":"x 3 2 0 1 0"}}"""),
            local = chordsDocument("""{}"""),
            remote = chordsDocument("""{"guitar":{"C:0.4.7":"x 3 5 5 5 3"}}"""),
        ),
    )

    @Test
    fun `an instrument each side took a different shape off is left out and settling it again changes nothing`() {
        val merged = SyncedPreferencesDocument.merge(
            base = chordsDocument("""{"guitar":{"F":"a","G":"b"}}"""),
            local = chordsDocument("""{"guitar":{"G":"b"}}"""),
            remote = chordsDocument("""{"guitar":{"F":"a"}}"""),
        )
        assertEquals(chordsDocument("""{}"""), merged)
        assertEquals(
            merged,
            SyncedPreferencesDocument.merge(
                base = merged,
                local = SyncedPreferencesDocument.localDocument(base = merged, preferences = SyncedPreferences()),
                remote = merged,
            ),
        )
    }

    @Test
    fun `an instrument still holding a shape is kept - one this version cannot read included`() = assertEquals(
        chordsDocument("""{"guitar":{"C":"c"},"banjo":{"G":7}}"""),
        SyncedPreferencesDocument.merge(
            base = chordsDocument("""{"guitar":{"F":"a","C":"c"},"banjo":{"G":7}}"""),
            local = chordsDocument("""{"guitar":{"C":"c"},"banjo":{"G":7}}"""),
            remote = chordsDocument("""{"guitar":{"F":"a","C":"c"},"banjo":{"G":7}}"""),
        ),
    )

    @Test
    fun `the chords are read and written beside the songs - what this version cannot read passing through`() {
        val base = chordsDocument("""{"guitar":{"C:0.4.7":"x 3 2 0 1 0","D:0.4.7":7},"banjo":{"G:0.4.7":"0 0 0 0 0"}}""")
        assertEquals(
            SyncedPreferences(chords = mapOf("guitar" to mapOf("C:0.4.7" to "x 3 2 0 1 0"), "banjo" to mapOf("G:0.4.7" to "0 0 0 0 0"))),
            SyncedPreferencesDocument.preferencesOf(base),
        )
        assertEquals(
            chordsDocument("""{"guitar":{"D:0.4.7":7,"F:0.4.7":"x x 3 2 1 1"},"banjo":{"G:0.4.7":"0 0 0 0 0"}}"""),
            SyncedPreferencesDocument.localDocument(
                base = base,
                preferences = SyncedPreferences(chords = mapOf("guitar" to mapOf("F:0.4.7" to "x x 3 2 1 1"), "banjo" to mapOf("G:0.4.7" to "0 0 0 0 0"))),
            ),
        )
        assertEquals(document("""{}"""), SyncedPreferencesDocument.localDocument(base = document("""{}"""), preferences = SyncedPreferences()))
    }

    @Test
    fun `a chord’s choice is applied value by value and never dropped with a song`() {
        val preferences = defaultUserPreferences().copy(chordVoicings = mapOf("guitar" to mapOf("C:0.4.7" to "x 3 2 0 1 0", "A:0.4.7" to "x 0 2 2 2 0")))
        val applied = SyncedPreferences(chords = mapOf("guitar" to mapOf("C:0.4.7" to "x 3 5 5 5 3"), "keyboard" to mapOf("C:0.4.7" to "4 7 12"))).applyTo(
            preferences = preferences,
            since = SyncedPreferences(chords = mapOf("guitar" to mapOf("C:0.4.7" to "x 3 2 0 1 0"))),
        )
        assertEquals(
            mapOf("guitar" to mapOf("C:0.4.7" to "x 3 5 5 5 3", "A:0.4.7" to "x 0 2 2 2 0"), "keyboard" to mapOf("C:0.4.7" to "4 7 12")),
            applied.chordVoicings,
        )
        val document = chordsDocument("""{"guitar":{"C:0.4.7":"x 3 5 5 5 3"}}""")
        assertEquals(document["chords"], SyncedPreferencesDocument.withSongsWhere(document) { false }["chords"])
    }

    // The tags

    private fun tagsDocument(tags: String) = JsonObject(
        mapOf("version" to JsonPrimitive(1), "songs" to JsonObject(emptyMap()), "tags" to Json.parseToJsonElement(tags)),
    )

    @Test
    fun `two devices that colored different tags both keep their color and a reset on one side gives way to a change`() = assertEquals(
        tagsDocument("""{"christmas":"green","folk":"blue","rock":"pink"}"""),
        SyncedPreferencesDocument.merge(
            base = tagsDocument("""{"christmas":"red","rock":"red"}"""),
            local = tagsDocument("""{"christmas":"green","folk":"blue","rock":"red"}"""),
            remote = tagsDocument("""{"rock":"pink"}"""),
        ),
    )

    @Test
    fun `the tag colors are read and written beside the songs - what this version cannot read passing through`() {
        val base = tagsDocument("""{"christmas":"red","folk":7}""")
        assertEquals(SyncedPreferences(tags = mapOf("christmas" to "red")), SyncedPreferencesDocument.preferencesOf(base))
        assertEquals(
            tagsDocument("""{"folk":7,"rock":"ultraviolet"}"""),
            SyncedPreferencesDocument.localDocument(base = base, preferences = SyncedPreferences(tags = mapOf("rock" to "ultraviolet"))),
        )
    }

    @Test
    fun `a tag’s color is applied value by value and never dropped with a song`() {
        val preferences = defaultUserPreferences().copy(tagColors = mapOf("christmas" to "red", "folk" to "blue", "rock" to "pink"))
        val applied = SyncedPreferences(tags = mapOf("christmas" to "green", "jazz" to "teal")).applyTo(
            preferences = preferences,
            since = SyncedPreferences(tags = mapOf("christmas" to "red", "folk" to "blue")),
        )
        assertEquals(mapOf("christmas" to "green", "jazz" to "teal", "rock" to "pink"), applied.tagColors)
        val document = tagsDocument("""{"christmas":"green"}""")
        assertEquals(document["tags"], SyncedPreferencesDocument.withSongsWhere(document) { false }["tags"])
    }

    // The run's step

    @Test
    fun `a first run uploads what is set here`() = runTest {
        val provider = FakeSyncProvider()
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        val synced = sync(preferences, library("a.cho")).synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document
        assertEquals(remoteDocumentOf(provider), synced)
        assertEquals(mapOf("a.cho" to 2), SyncedPreferencesDocument.preferencesOf(synced!!).capos)
    }

    @Test
    fun `what another device set arrives here`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"tempo":140}}""") to "r1"
        val preferences = FakeUserPreferencesRepository()
        sync(preferences, library("a.cho")).synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(mapOf("a.cho" to 140), preferences.current.tempos)
        assertEquals("r1", provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second)
    }

    @Test
    fun `a song that is not in the library takes its preferences with it on both sides`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"gone.cho":{"tempo":140},"a.cho":{"capo":1}}""") to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(transpositions = mapOf("deleted.cho" to 2)))
        sync(preferences, library("a.cho")).synchronize(
            provider,
            base = document("""{"gone.cho":{"tempo":140}}"""),
            unchanged = null,
            keptFileNames = emptyList(),
            heldFiles = listOf(SyncKey(kind = LibraryCollections.SONGS, name = "gone.cho")),
            onLocalSettled = {},
        )
        assertEquals(SyncedPreferences(capos = mapOf("a.cho" to 1)), SyncedPreferences.of(preferences.current))
        assertEquals(SyncedPreferences(capos = mapOf("a.cho" to 1)), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)))
    }

    @Test
    fun `a song another device added during the run keeps its preferences on both sides`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1},"s.cho":{"capo":3}}""") to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 1)))
        val synced = sync(preferences, library("a.cho")).synchronize(
            provider,
            base = document("""{"a.cho":{"capo":1}}"""),
            unchanged = null,
            keptFileNames = emptyList(),
            heldFiles = emptyList(),
            onLocalSettled = {},
        )?.document
        assertEquals(mapOf("a.cho" to 1, "s.cho" to 3), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
        assertTrue("s.cho" in SyncedPreferencesDocument.songNamesOf(synced))
    }

    @Test
    fun `a song added elsewhere is kept on the first run too`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1},"s.cho":{"capo":3}}""") to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 1)))
        val synced = sync(preferences, library("a.cho")).synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document
        assertEquals(mapOf("a.cho" to 1, "s.cho" to 3), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
        assertTrue("s.cho" in SyncedPreferencesDocument.songNamesOf(synced))
    }

    @Test
    fun `a song added elsewhere is still kept after a conflict`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1},"s.cho":{"capo":3}}""") to "r1"
        var hasWrittenElsewhere = false
        provider.onUploadDocument = {
            if (!hasWrittenElsewhere) {
                hasWrittenElsewhere = true
                provider.documents[SyncedPreferencesDocument.FILE_NAME] =
                    encoded("""{"a.cho":{"capo":1},"s.cho":{"capo":3},"b.cho":{"tempo":90}}""") to "r9"
            }
        }
        // A change made here, so that the first attempt uploads and meets the document written in between.
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        sync(preferences, library("a.cho", "b.cho")).synchronize(
            provider,
            base = document("""{"a.cho":{"capo":1}}"""),
            unchanged = null,
            keptFileNames = emptyList(),
            heldFiles = emptyList(),
            onLocalSettled = {},
        )
        val folder = SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider))
        assertEquals(mapOf("a.cho" to 2, "s.cho" to 3), folder.capos)
        assertEquals(mapOf("b.cho" to 90), folder.tempos)
    }

    @Test
    fun `a song added elsewhere that this device held and lost by the next run is pruned then`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1},"s.cho":{"capo":3}}""") to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 1)))
        val synchronization = sync(preferences, library("a.cho"))
        val firstBase = synchronization.synchronize(provider, base = document("""{"a.cho":{"capo":1}}"""), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document
        val held = listOf(SyncKey(kind = LibraryCollections.SONGS, name = "s.cho"))
        synchronization.synchronize(provider, base = firstBase, unchanged = null, keptFileNames = emptyList(), heldFiles = held, onLocalSettled = {})
        assertEquals(mapOf("a.cho" to 1), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
        assertEquals(mapOf("a.cho" to 1), preferences.current.capos)
    }

    @Test
    fun `a song the run could not move keeps its preferences`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"Big.cho":{"tempo":140}}""") to "r1"
        val preferences = FakeUserPreferencesRepository()
        sync(preferences, library()).synchronize(provider, base = null, unchanged = null, keptFileNames = listOf("big.cho"), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(mapOf("big.cho" to 140), preferences.current.tempos)
    }

    @Test
    fun `a document written elsewhere during the upload is merged again`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{}""") to "r1"
        var hasWrittenElsewhere = false
        provider.onUploadDocument = {
            if (!hasWrittenElsewhere) {
                hasWrittenElsewhere = true
                provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"b.cho":{"capo":3}}""") to "r9"
            }
        }
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        val synced = sync(preferences, library("a.cho", "b.cho")).synchronize(provider, base = document("{}"), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document
        val expected = SyncedPreferences(capos = mapOf("a.cho" to 2, "b.cho" to 3))
        assertEquals(expected, SyncedPreferences.of(preferences.current))
        assertEquals(expected, SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)))
        assertEquals(remoteDocumentOf(provider), synced)
    }

    @Test
    fun `a document written elsewhere under every attempt is settled by the next run without losing a change`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{}""") to "r1"
        var writesElsewhere = 0
        provider.onUploadDocument = {
            provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"b.cho":{"capo":3}}""") to "elsewhere${writesElsewhere++}"
        }
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        val synchronization = sync(preferences, library("a.cho", "b.cho"))

        assertNull(synchronization.synchronize(provider, base = document("{}"), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {}))

        // The other device has stopped writing, and the next run starts from the base the unsettled one left in place.
        provider.onUploadDocument = {}
        synchronization.synchronize(provider, base = document("{}"), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        val expected = mapOf("a.cho" to 2, "b.cho" to 3)
        assertEquals(expected, preferences.current.capos)
        assertEquals(expected, SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
    }

    @Test
    fun `a document already in step is not uploaded again`() = runTest {
        val provider = FakeSyncProvider()
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        val step = sync(preferences, library("a.cho"))
        val synced = step.synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document
        provider.onUploadDocument = { throw AssertionError("Uploaded a document that was in step.") }
        assertEquals(synced, step.synchronize(provider, base = synced, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document)
    }

    @Test
    fun `a document the folder still holds as the last run left it is not downloaded`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1}}""") to "r1"
        provider.onDownloadDocument = { throw AssertionError("Downloaded an unchanged document.") }
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        val settled = sync(preferences, library("a.cho")).synchronize(
            provider,
            base = document("""{"a.cho":{"capo":1}}"""),
            unchanged = RemoteDocument(encoded("""{"a.cho":{"capo":1}}"""), "r1"),
            keptFileNames = emptyList(),
            heldFiles = emptyList(),
            onLocalSettled = {},
        )
        assertEquals(mapOf("a.cho" to 2), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
        assertEquals(provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second, settled?.revision)
    }

    @Test
    fun `a document written elsewhere after the listing is merged on the second attempt`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1},"b.cho":{"tempo":90}}""") to "r2"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        sync(preferences, library("a.cho", "b.cho")).synchronize(
            provider,
            base = document("""{"a.cho":{"capo":1}}"""),
            unchanged = RemoteDocument(encoded("""{"a.cho":{"capo":1}}"""), "r1"),
            keptFileNames = emptyList(),
            heldFiles = emptyList(),
            onLocalSettled = {},
        )
        val expected = SyncedPreferences(tempos = mapOf("b.cho" to 90), capos = mapOf("a.cho" to 2))
        assertEquals(expected, SyncedPreferences.of(preferences.current))
        assertEquals(expected, SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)))
    }

    @Test
    fun `a document written elsewhere after the listing - with nothing to upload - is not paired with its revision`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":1},"b.cho":{"tempo":90}}""") to "r2"
        provider.onUploadDocument = { throw AssertionError("Uploaded a document that was in step.") }
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 1)))
        val settled = sync(preferences, library("a.cho", "b.cho")).synchronize(
            provider,
            base = document("""{"a.cho":{"capo":1}}"""),
            unchanged = RemoteDocument(encoded("""{"a.cho":{"capo":1}}"""), "r1"),
            keptFileNames = emptyList(),
            heldFiles = emptyList(),
            onLocalSettled = {},
        )
        assertEquals(document("""{"a.cho":{"capo":1}}"""), settled?.document)
        assertEquals("r1", settled?.revision)
    }

    @Test
    fun `a document deleted from the folder removes nothing and is written again`() = runTest {
        val provider = FakeSyncProvider()
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        sync(preferences, library("a.cho")).synchronize(provider, base = document("""{"a.cho":{"capo":2}}"""), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(mapOf("a.cho" to 2), preferences.current.capos)
        assertEquals(mapOf("a.cho" to 2), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
    }

    @Test
    fun `a document that does not parse removes nothing and is replaced`() = assertUnreadableDocumentIsReplaced(
        bytes = """{"version":1,"songs":{"a.cho":{"capo":2},}}""".encodeToByteArray(),
    )

    @Test
    fun `a document whose songs are not an object removes nothing`() = assertUnreadableDocumentIsReplaced(
        bytes = """{"version":1,"songs":[]}""".encodeToByteArray(),
    )

    @Test
    fun `a document of a newer format is left alone`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = """{"version":2,"songs":{}}""".encodeToByteArray() to "r1"
        provider.onUploadDocument = { throw AssertionError("Wrote over a document of a newer format.") }
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        val base = document("""{"a.cho":{"capo":2}}""")
        val settled = sync(preferences, library("a.cho")).synchronize(provider, base = base, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(base, settled?.document)
        assertNull(settled?.revision)
        assertEquals(mapOf("a.cho" to 2), preferences.current.capos)
        assertEquals("r1", provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second)
    }

    @Test
    fun `a document of a newer format with no base yet is not a failure`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = """{"version":2,"songs":{}}""".encodeToByteArray() to "r1"
        provider.onUploadDocument = { throw AssertionError("Wrote over a document of a newer format.") }
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        assertEquals(
            JsonObject(emptyMap()),
            sync(preferences, library("a.cho")).synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document,
        )
    }

    @Test
    fun `a song the base does not name keeps what is set here against an emptied folder`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{}""") to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        sync(preferences, library("a.cho")).synchronize(provider, base = document("""{}"""), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(mapOf("a.cho" to 2), preferences.current.capos)
        assertEquals(mapOf("a.cho" to 2), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
    }

    @Test
    fun `a return to the values the run wrote is a change again`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"a.cho":{"capo":3}}""") to "r1"
        val preferences = FakeUserPreferencesRepository()
        val step = sync(preferences, library("a.cho"))
        var changes = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { step.localChanges.collect { changes++ } }
        val synced = step.synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})?.document
        assertEquals(mapOf("a.cho" to 3), preferences.current.capos)
        assertEquals(0, changes)
        preferences.updateUserPreferences { it.copy(capos = mapOf("a.cho" to 4)) }
        assertEquals(1, changes)
        step.synchronize(provider, base = synced, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        preferences.updateUserPreferences { it.copy(capos = mapOf("a.cho" to 3)) }
        assertEquals(2, changes)
    }

    @Test
    fun `an entry spelled differently in the folder applies to this device’s file`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"Foo.cho":{"capo":3}}""") to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(transpositions = mapOf("foo.cho" to 2)))
        sync(preferences, library("foo.cho")).synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(SyncedPreferences(transpositions = mapOf("foo.cho" to 2), capos = mapOf("foo.cho" to 3)), SyncedPreferences.of(preferences.current))
        assertEquals(document("""{"Foo.cho":{"capo":3,"transposition":2}}"""), remoteDocumentOf(provider))
    }

    @Test
    fun `two spellings of one song in the folder are collapsed`() = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded("""{"Foo.cho":{"capo":3},"foo.cho":{"tempo":90}}""") to "r1"
        val preferences = FakeUserPreferencesRepository()
        sync(preferences, library("foo.cho")).synchronize(provider, base = null, unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(SyncedPreferences(tempos = mapOf("foo.cho" to 90), capos = mapOf("foo.cho" to 3)), SyncedPreferences.of(preferences.current))
        assertEquals(document("""{"Foo.cho":{"capo":3,"tempo":90}}"""), remoteDocumentOf(provider))
    }

    @Test
    fun `a value already stored under the folder’s spelling moves onto this device’s file`() = runTest {
        val provider = FakeSyncProvider()
        val stored = """{"Foo.cho":{"capo":3},"foo.cho":{"transposition":2}}"""
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = encoded(stored) to "r1"
        val preferences = FakeUserPreferencesRepository(
            defaultUserPreferences(transpositions = mapOf("foo.cho" to 2), capos = mapOf("Foo.cho" to 3)),
        )
        sync(preferences, library("foo.cho")).synchronize(provider, base = document(stored), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(SyncedPreferences(transpositions = mapOf("foo.cho" to 2), capos = mapOf("foo.cho" to 3)), SyncedPreferences.of(preferences.current))
        assertEquals(document("""{"Foo.cho":{"capo":3,"transposition":2}}"""), remoteDocumentOf(provider))
    }

    private fun assertUnreadableDocumentIsReplaced(bytes: ByteArray) = runTest {
        val provider = FakeSyncProvider()
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = bytes to "r1"
        val preferences = FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("a.cho" to 2)))
        sync(preferences, library("a.cho")).synchronize(provider, base = document("""{"a.cho":{"capo":2}}"""), unchanged = null, keptFileNames = emptyList(), heldFiles = emptyList(), onLocalSettled = {})
        assertEquals(mapOf("a.cho" to 2), preferences.current.capos)
        assertEquals(mapOf("a.cho" to 2), SyncedPreferencesDocument.preferencesOf(remoteDocumentOf(provider)).capos)
    }

    private fun sync(preferences: FakeUserPreferencesRepository, library: FakeLibraryFileLocalSource) =
        preferencesDocument(library, preferences)

    private fun library(vararg songs: String) = FakeLibraryFileLocalSource(
        files = songs.associate { SyncKey(kind = LibraryCollections.SONGS, name = it) to it.encodeToByteArray() },
    )

    private fun remoteDocumentOf(provider: FakeSyncProvider) =
        FolderDocumentJson.decode(provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).first)!!

    private fun encoded(songs: String) = FolderDocumentJson.encode(document(songs))

    /** A document holding [songs] and nothing else, as this version writes one. */
    private fun document(songs: String) = JsonObject(mapOf("version" to JsonPrimitive(1), "songs" to Json.parseToJsonElement(songs)))

    private fun merge(base: String?, local: String, remote: String) = SyncedPreferencesDocument.merge(
        base = base?.let(::document),
        local = document(local),
        remote = document(remote),
    )
}
