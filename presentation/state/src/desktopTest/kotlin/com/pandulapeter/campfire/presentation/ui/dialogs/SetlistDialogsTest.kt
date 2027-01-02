/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SetlistDialogsTest {

    @Test
    fun `every dialog that holds a setlist or its file's name follows its renames`() {
        val holding = leavesOf(DialogType::class.java).filter { type ->
            type.declaredFields.any { it.type == Setlist::class.java || it.name.endsWith("setlistFileName", ignoreCase = true) }
        }
        assertEquals(holding.map { it.simpleName }.toSet(), about.map { it::class.simpleName }.toSet(), "The dialogs of this test.")
        about.forEach { dialog ->
            assertEquals(OLD, assertIs<OfSetlist>(dialog).setlistFileName, "$dialog")
            val followed = dialog.followingTo(NEW)
            assertEquals(dialog.toString().replace(OLD, NEW), followed.toString())
            assertEquals(dialog.slotKey, followed.slotKey)
        }
    }

    @Test
    fun `the export of a whole setlist is left as it is`() =
        assertNull(DialogType.Export(setlist = setlist).setlistFileName)

    private val setlist = Setlist(fileName = OLD, title = "Gig", description = "", date = LocalDate(2026, 12, 31), isArchived = false, entries = emptyList(), size = 0)
    private val song = Song(
        fileName = "a.cho",
        title = "A",
        artist = "",
        key = null,
        transpose = 0,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = true,
        canUpdateFileName = false,
        lastModified = 0,
        size = 0,
    )
    private val about: List<DialogType> = listOf(
        DialogType.Export(song = song, songSetlistFileName = OLD),
        DialogType.SetlistPicker(song, OLD),
        DialogType.SongPicker(setlist),
        DialogType.DeleteSetlist(setlist),
        DialogType.RemoveSongFromSetlist("a.cho", "A", OLD),
        DialogType.EditSetlist(setlist),
        DialogType.SetlistDate(setlist),
        DialogType.DuplicateSetlist(setlist),
        DialogType.SetlistBreak(OLD, itemId = null, afterItemId = null),
        DialogType.SetlistNote(OLD, "a.cho", songTitle = "A", note = ""),
        DialogType.ChordShape(song, OLD, "Am"),
        DialogType.Playing(song, OLD),
        DialogType.Tempo(song, OLD),
        DialogType.SetlistSongs(OLD),
        DialogType.SongPlaying(song, OLD, SongEditTarget.File(song.fileName), emptyMap()),
    )

    /** Every class that is [type] and not sealed itself, as the compiler lists a sealed type's subclasses. */
    private fun leavesOf(type: Class<*>): List<Class<*>> = type.permittedSubclasses?.flatMap(::leavesOf) ?: listOf(type)

    private companion object {
        const val OLD = "gig.setlist.json"
        const val NEW = "big_gig.setlist.json"
    }
}
