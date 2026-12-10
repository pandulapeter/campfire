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

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** A library's grooves brought back by the import of its own backup, the ones its style names nothing for included. */
class GrooveBackupRoundTripTest {

    @Test
    fun `a backup restored into an empty library brings back every groove it listed`() = runBlocking {
        val (library, backup) = ImportApp().use { app ->
            app.writeLibraryFile("grooves/folk.groove", "{x_campfire_start_of_groove: label=\"Folk\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}\n")
            app.writeLibraryFile("grooves/untitled.groove", "{x_campfire_start_of_groove: label=\"\" time=\"3/4\"}\n{x_campfire_track: kick: x . .}\n")
            app.writeLibraryFile("grooves/later.groove", "{x_campfire_rhythm: swing=\"60\"}\n")
            app.library() to app.exportLibrary()
        }

        ImportApp().use { app ->
            val outcome = app.import(name = "backup.zip", archive = backup)
            assertEquals(null, outcome.failure)
            assertEquals(library, app.library())
        }
    }
}
