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

import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.namesOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** An OnSong `.backup` picked in the app, whose name is no extension the import knows. */
class OnSongBackupImportTest {

    @Test
    fun `a picked backup brings its songs and both of its sets`() = runBlocking {
        ImportApp().use { app ->
            val outcome = app.importPicked(name = "OnSong.backup", bytes = OnSongLibrary.backup())

            assertEquals(null, outcome.failure)
            assertTrue("{start_of_verse: Verse 1}\n[C]Copper kettle [F]on the flame" in app.libraryText("songs/the_sample_makers-copper_kettle_morning.cho"))
            assertEquals(
                listOf("the_sample_makers-copper_kettle_morning.cho", "invented_band-harbour_test_tune.cho"),
                songsOf(app.libraryText("setlists/evening_by_the_water.setlist.json")).take(2),
            )
            assertEquals(2, outcome.library.keys.count { it.startsWith("setlists/") })
            assertEquals(5, outcome.library.keys.count { it.startsWith("songs/") })
        }
    }

    @Test
    fun `another program's backup is a file of a kind the import does not take`() = runBlocking {
        ImportApp().use { app ->
            val other = ZipWriter.write(listOf(ZipEntry("settings.sqlite3", ByteArray(64)), ZipEntry("photo.jpg", ByteArray(64))))

            val outcome = app.importPicked(name = "phone.backup", bytes = other)

            assertEquals(listOf("phone.backup"), outcome.plan?.skippedFiles?.namesOf(SkippedFile.Reason.UNSUPPORTED))
        }
    }

    private fun songsOf(setlist: String) =
        Json.parseToJsonElement(setlist).jsonObject.getValue("songs").jsonArray.map { it.jsonObject.getValue("file").jsonPrimitive.content }
}
