/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.CrashRecorder
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.offlineFakes
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The screen tour the release builds run on themselves (`ScreenTour`), run on the debug desktop build: every screen and
 * every dialog opened, its menus opened, covered and uncovered, and saved and restored, without a crash or a stop that
 * does not appear. The tour lists the destinations from the code itself; the dialogs are checked here, against every
 * subclass of [DialogType].
 */
class ScreenTourTest {

    @Test
    fun `every screen, dialog, and menu opens, comes back when uncovered, and survives its state being saved and restored`() {
        var result: ScreenTourResult? = null
        CrashRecorder().use { crashes ->
            runAppTest(
                setlists = listOf(DATED_SETLIST),
                // The release builds tour a fresh install, whose songs still ask theirs.
                extraPreferences = mapOf("isChordNamesChosen" to JsonPrimitive(false)),
                extraFakes = listOf(offlineFakes),
                onScreenTourFinished = { result = it },
            ) {
                waitUntil(timeoutMillis = TOUR_TIMEOUT_MILLIS) { result != null }
                crashes.check()
            }
        }
        val finished = checkNotNull(result)
        assertNull(finished.failure, "The screen tour failed.")
        val toured = finished.dialogs.mapTo(mutableSetOf()) { it::class.java }
        assertEquals(emptyList(), leavesOf(DialogType::class.java).filter { it !in toured }.map { it.simpleName }, "Dialogs screenTourStops leaves out.")
    }

    /** Every class that is [type] and not sealed itself, as the compiler lists a sealed type's subclasses. */
    private fun leavesOf(type: Class<*>): List<Class<*>> = type.permittedSubclasses?.flatMap(::leavesOf) ?: listOf(type)

    private companion object {
        const val TOUR_TIMEOUT_MILLIS = 240_000L
    }
}
