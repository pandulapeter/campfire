/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What versions up to 6.3.0 left on an iPhone, whose storage listed names decomposed: files and documents naming them so,
 * read by one that lists them composed.
 */
class DecomposedNamesTest {

    private val storage = InMemoryFileStorage(foldsNames = true, listsComposed = true)

    @Test
    fun `songs and setlists and styles are read under their composed names whatever they are asked for by`() = runTest {
        storage.writeText(StorageDirectory.SONGS, "$DECOMPOSED.cho", "{title: Song}")
        storage.writeText(StorageDirectory.SETLISTS, "$DECOMPOSED.setlist.json", """{"title":"Gig","date":"2026-12-24","songs":[{"file":"$DECOMPOSED.cho"}]}""")
        storage.writeText(StorageDirectory.STYLES, "$DECOMPOSED.style", "")
        val songs = SongLocalSourceImpl(storage, Logger.Standard)
        val setlists = SetlistLocalSourceImpl(storage, Logger.Standard)
        val styles = StyleLocalSourceImpl(storage, Logger.Standard)

        assertEquals("$COMPOSED.cho", songs.loadSongs(known = emptyList()) {}.single().fileName)
        assertEquals("$COMPOSED.cho", songs.loadSong("$DECOMPOSED.cho")?.fileName)
        assertEquals("$COMPOSED.setlist.json", setlists.loadSetlists().single().setlist.fileName)
        assertEquals("$COMPOSED.setlist.json", setlists.loadSetlist("$DECOMPOSED.setlist.json")?.fileName)
        assertEquals("$COMPOSED.style", styles.loadStyles().single().fileName)
        assertEquals("$COMPOSED.style", styles.loadStyle("$DECOMPOSED.style")?.fileName)
    }

    @Test
    fun `what the preferences keep for a song follows it and what was set last wins`() = runTest {
        storage.writeText(
            StorageDirectory.PREFERENCES,
            "preferences.json",
            """{"transpositions":{"$COMPOSED.cho":1,"$DECOMPOSED.cho":2,"a.cho":3},"capos":{"$DECOMPOSED.cho":4}}""",
        )

        val preferences = UserPreferencesLocalSourceImpl(storage, Logger.Standard).loadUserPreferences()

        assertEquals(mapOf("$COMPOSED.cho" to 2, "a.cho" to 3), preferences.transpositions)
        assertEquals(mapOf("$COMPOSED.cho" to 4), preferences.capos)
    }

    @Test
    fun `the drafts and what was deleted name their files composed`() = runTest {
        storage.writeText(StorageDirectory.PREFERENCES, "editor-draft.json", """{"fileName":"$DECOMPOSED.cho","text":"Typed"}""")
        storage.writeText(StorageDirectory.PREFERENCES, "backing-draft.cho", "{tempo: 96}")
        storage.writeText(StorageDirectory.PREFERENCES, "backing-draft-origin.json", """{"styleFileName":"$DECOMPOSED.style","styleText":""}""")
        storage.writeText(StorageDirectory.DELETED, "1.json", """{"deletedAt":5,"song":{"fileName":"$DECOMPOSED.cho","text":""}}""" + "\n")
        storage.writeText(StorageDirectory.DELETED, "2.json", """{"deletedAt":5,"setlist":{"fileName":"$DECOMPOSED.setlist.json","text":"{}"}}""" + "\n")

        assertEquals("$COMPOSED.cho", EditorDraftLocalSourceImpl(storage, Logger.Standard).loadEditorDraft()?.fileName)
        assertEquals(StyleOrigin.Library(fileName = "$COMPOSED.style", text = ""), BackingDraftLocalSourceImpl(storage, Logger.Standard).loadBackingDraft()?.origin)
        val deleted = RecentlyDeletedLocalSourceImpl(storage, Logger.Standard).loadRecords().readable
        assertEquals("$COMPOSED.cho", deleted.filterIsInstance<RecentlyDeleted.Song>().single().song.fileName)
        assertEquals("$COMPOSED.setlist.json", deleted.filterIsInstance<RecentlyDeleted.Setlist>().single().setlist.fileName)
    }

    private companion object {
        /** One name in its two Unicode forms, escaped so that no editor or formatter folds them into one. */
        const val COMPOSED = "\u043c\u0456\u0439"
        const val DECOMPOSED = "\u043c\u0456\u0438\u0306"
    }
}
