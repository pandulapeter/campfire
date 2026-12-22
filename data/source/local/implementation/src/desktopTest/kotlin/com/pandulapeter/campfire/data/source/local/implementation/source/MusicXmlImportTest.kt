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
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A notation program's export, picked as either of its two kinds of file. */
class MusicXmlImportTest {

    @Test
    fun `a picked score is imported as a song`() = runBlocking {
        ImportApp().use { app ->
            val outcome = app.importPicked(name = "export.musicxml", bytes = MusicXmlScores.LEAD_SHEET.encodeToByteArray())

            assertEquals(setOf(SONG), outcome.library.keys)
            assertTrue("[G]Lantern light [D7]burns [Em]low" in app.libraryText(SONG))
        }
    }

    @Test
    fun `a picked compressed score is imported as a song`() = runBlocking {
        ImportApp().use { app ->
            val container = "<container><rootfiles><rootfile full-path=\"score.xml\"/></rootfiles></container>"
            val archive = ZipWriter.write(listOf(ZipEntry("META-INF/container.xml", container.encodeToByteArray()), ZipEntry("score.xml", MusicXmlScores.LEAD_SHEET.encodeToByteArray())))

            assertEquals(setOf(SONG), app.importPicked(name = "export.mxl", bytes = archive).library.keys)
        }
    }

    private companion object {
        const val SONG = "songs/anna_bell-lantern_song.cho"
    }
}
