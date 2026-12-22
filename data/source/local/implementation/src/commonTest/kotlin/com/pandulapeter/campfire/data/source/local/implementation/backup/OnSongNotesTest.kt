/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import kotlin.test.Test
import kotlin.test.assertEquals

class OnSongNotesTest {

    @Test
    fun `a property list and JSON say the same`() {
        val propertyList = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plist version=\"1.0\"><dict><key>adjustForCapo</key><true/><key>tempo</key>" +
            "<real>96.0</real><key>timeSignature</key><string>3/4</string></dict></plist>"

        listOf(propertyList, """{"adjustForCapo": true, "tempo": 96.0, "timeSignature": "3/4"}""").forEach { text ->
            val notes = OnSongNotes.read(text)
            assertEquals(Triple(96, "3/4", true), Triple(notes.tempo, notes.time, notes.isCapoOn), text)
        }
    }

    @Test
    fun `notes of no kind that is read say nothing`() = listOf(null, "", "tempo 96", "<plist><dict><key>tempo</key>", "<plist><dict/></plist>", "[96]").forEach { text ->
        val notes = OnSongNotes.read(text)
        assertEquals(listOf(null, null, null, null), listOf(notes.tempo, notes.time, notes.copyright, notes.isCapoOn), text)
    }
}
