/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDocument
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Reads the setlist Campfire 6.3.1 wrote (`resources/upgrade-6.3.1`), which knows neither notes nor breaks. */
class UpgradeFrom631Test {

    private val text = requireNotNull(javaClass.getResource("/upgrade-6.3.1/library/setlists/friday_gig.setlist.json")).readText()

    @Test
    fun `a setlist of 6_3_1 is read as it was and written back unchanged`() {
        val setlist = SetlistDocumentFormat.decode(text).toModel("friday_gig.setlist.json", size = 0, undatedDay = LocalDate(2027, 1, 2))

        assertEquals(4, setlist.entries.size)
        assertTrue(setlist.entries.all { it.note.isEmpty() && it.breaks.isEmpty() } && setlist.closingBreaks.isEmpty())
        assertFalse(setlist.needsNewerVersion)
        assertEquals(text, SetlistDocumentFormat.encode(setlist.toDocument()))
    }
}
