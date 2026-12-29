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

import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the app exported it takes back, whatever its files hold: the editor saves what was typed and pasted, which no import has looked at. */
internal class ExportedLibraryImportTest {

    @Test
    fun `a library of any texts and names is whole after its export is imported`() = runBlocking {
        ImportApp().use { app ->
            HardText.entries.forEach { app.writeLibraryFile("songs/river-${it.name.lowercase()}.cho", "{title: ${it.name.lowercase()}}\n{artist: River}\n[G]Down by the river\n${it.text}") }
            HardName.entries.forEach { app.writeLibraryFile("songs/lake-${it.name.lowercase()}.cho", "{title: ${it.name.lowercase()}}\n{artist: Lake}\n{subtitle: ${it.text}}\n[G]${it.text}") }
            HardName.entries.filter { it.text.isNotBlank() }.forEach {
                app.writeLibraryFile("setlists/${it.name.lowercase()}.setlist.json", "{\"title\": ${JsonPrimitive(it.text)}, \"songs\": [{\"file\": \"lake-${it.name.lowercase()}.cho\"}]}")
            }
            ImportApp().use { imported ->
                imported.takeExportOf(app)
                // An import tidies a song, drops the byte order marks of files once joined, and files it by its header.
                assertEquals(emptySet(), app.songs(::tidied) - imported.songs(::tidied))
                assertEquals(emptySet(), app.setlists() - imported.setlists())
                ImportApp().use { again ->
                    again.takeExportOf(imported)
                    assertEquals(imported.library(), again.library(), "What is tidy already comes back byte for byte")
                }
            }
        }
    }

    private suspend fun ImportApp.takeExportOf(app: ImportApp) {
        val outcome = import("library.zip", app.exportLibrary())
        assertEquals(null, outcome.failure)
        assertEquals(emptyList(), outcome.plan?.skippedFiles)
    }

    private fun tidied(text: String) = ChordProPrettifier.prettify(text.replace("\uFEFF", ""))

    private fun ImportApp.songs(read: (String) -> String) = library().keys.filter { it.startsWith("songs/") }.map { read(libraryText(it)) }.toSet()

    private fun ImportApp.setlists() = library().keys.filter { it.startsWith("setlists/") }.map { path -> Json.parseToJsonElement(libraryText(path)).jsonObject.getValue("title") }.toSet()
}
