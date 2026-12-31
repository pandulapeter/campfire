/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.state.SongLookup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DialogHostTest {

    private val setlist = Setlist(fileName = "gig.setlist.json", title = "Gig", description = "", date = LocalDate(2026, 12, 31), isArchived = false, entries = emptyList(), size = 0)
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

    @Test
    fun `listeners run in order around the change`() = runTest {
        val host = DialogHost(backgroundScope)
        val calls = mutableListOf<String>()
        host.addBeforeDialogChange { previous, next -> calls += "before 1 $previous $next ${host.visibleDialog.value}" }
        host.addBeforeDialogChange { _, _ -> calls += "before 2" }
        host.addAfterDialogChange { _, next -> calls += "after $next ${host.visibleDialog.value}" }
        host.showDialog(DialogType.ConfirmExit)
        assertEquals(
            listOf("before 1 null ConfirmExit null", "before 2", "after ConfirmExit ConfirmExit"),
            calls,
        )
    }

    @Test
    fun `a dialog about a song stays up until the whole library is read without the song`() = runTest {
        val lookup = MutableStateFlow(SongLookup.Empty)
        val host = DialogHost(backgroundScope)
        host.startClosingWithSong(songLookup = lookup, songsBeingRenamed = flowOf(emptyMap()))
        host.showDialog(DialogType.SetlistPicker(song = song, setlistFileName = null))
        runCurrent()
        assertEquals(DialogType.SetlistPicker(song = song, setlistFileName = null), host.visibleDialog.value)
        lookup.value = SongLookup(mapOf(song.fileName to song), isLibraryRead = true)
        runCurrent()
        assertEquals(DialogType.SetlistPicker(song = song, setlistFileName = null), host.visibleDialog.value)
        lookup.value = SongLookup(emptyMap(), isLibraryRead = true)
        runCurrent()
        assertNull(host.visibleDialog.value)
    }

    @Test
    fun `what follows a write opens in the place of the form that asked and of nothing opened since`() = runTest {
        val host = DialogHost(backgroundScope)
        fun followedAfter(meanwhile: () -> Unit): DialogType? {
            host.setVisibleDialog(null)
            host.showDialog(DialogType.NewSetlist)
            val follow = host.following<DialogType> { host.showDialog(it) }
            meanwhile()
            follow(DialogType.WhatsNew)
            return host.visibleDialog.value
        }
        assertEquals(DialogType.WhatsNew, followedAfter {})
        assertEquals(DialogType.WhatsNew, followedAfter { host.dismissDialog() })
        assertEquals(DialogType.NewSetlist, followedAfter { host.dismissDialog(); host.showDialog(DialogType.NewSetlist) })
        assertEquals(DialogType.ConfirmExit, followedAfter { host.showDialog(DialogType.ConfirmExit) })
    }

    @Test
    fun `the open sheets of a song read through a renamed setlist name its new file`() = runTest {
        val host = DialogHost(backgroundScope)
        host.showDialog(DialogType.Playing(song = song, setlistFileName = "gig.setlist.json"))
        host.followSetlistRename(from = "other.setlist.json", to = "big gig.setlist.json")
        assertEquals(DialogType.Playing(song = song, setlistFileName = "gig.setlist.json"), host.visibleDialog.value)

        host.followSetlistRename(from = "gig.setlist.json", to = "big gig.setlist.json")
        assertEquals(listOf<DialogType>(DialogType.Playing(song = song, setlistFileName = "big gig.setlist.json")), host.openDialogs.value)
        assertEquals(host.openDialogs.value.single(), host.visibleDialog.value)
    }

    @Test
    fun `a setlist gone closes the sheets with nothing typed into them and leaves a form and the sheet of a song`() = runTest {
        fun leftOf(dialog: DialogType): DialogType? {
            val host = DialogHost(backgroundScope)
            host.showDialog(dialog)
            host.closeWithSetlist("other.setlist.json")
            assertEquals(dialog, host.visibleDialog.value)
            host.closeWithSetlist(setlist.fileName)
            return host.visibleDialog.value
        }
        listOf(DialogType.SongPicker(setlist), DialogType.SetlistDate(setlist), DialogType.DeleteSetlist(setlist), DialogType.RemoveSongFromSetlist("a.cho", "A", setlist.fileName), DialogType.SetlistSongs(setlist.fileName))
            .forEach { assertNull(leftOf(it)) }
        listOf(DialogType.EditSetlist(setlist), DialogType.DuplicateSetlist(setlist), DialogType.Playing(song, setlist.fileName))
            .forEach { assertEquals(it, leftOf(it)) }
    }

    @Test
    fun `a sheet sliding away as its setlist is renamed is dismissed under the new name`() = runTest {
        val host = DialogHost(backgroundScope)
        val opened = DialogType.EditSetlist(setlist)
        host.showDialog(opened)
        host.followSetlistRename(from = setlist.fileName, to = "big_gig.setlist.json")
        assertEquals("big_gig.setlist.json", (host.visibleDialog.value as DialogType.EditSetlist).setlistFileName)
        // The sheet has not been composed with the new name yet as its slide ends.
        host.dismissSheet(DialogType.EditSetlist(setlist.copy(title = "Another")))
        host.dismissSheet(DialogType.DuplicateSetlist(setlist))
        assertEquals(1, host.openDialogs.value.size)
        host.dismissSheet(opened)
        assertNull(host.visibleDialog.value)
    }

    @Test
    fun `a sheet dismisses only itself`() = runTest {
        val host = DialogHost(backgroundScope)
        host.showDialog(DialogType.UnsavedChanges)
        host.dismissSheet(DialogType.ConfirmExit)
        assertEquals(DialogType.UnsavedChanges, host.visibleDialog.value)
        host.dismissSheet(DialogType.UnsavedChanges)
        assertNull(host.visibleDialog.value)
    }

    @Test
    fun `the song info sheet stays open under an edit of its own song and comes back after it`() = runTest {
        val host = DialogHost(backgroundScope)
        val info = DialogType.SongInfo(song = song, target = file)
        val tags = DialogType.SongTags(song = song, target = file)
        host.showDialog(info)
        host.showDialog(tags)
        assertEquals(listOf(info, tags), host.openDialogs.value)
        host.dismissDialog()
        assertEquals(info, host.visibleDialog.value)
        assertEquals(listOf<DialogType>(info), host.openDialogs.value)
    }

    @Test
    fun `the song info sheet of the file does not stay under an edit of the editor’s text`() = runTest {
        val host = DialogHost(backgroundScope)
        host.showDialog(DialogType.SongInfo(song = song, target = file))
        host.showDialog(DialogType.SongTags(song = song, target = draft))
        assertEquals(1, host.openDialogs.value.size)
    }

    @Test
    fun `a dialog that stacks over nothing open replaces the whole stack`() = runTest {
        val host = DialogHost(backgroundScope)
        host.showDialog(DialogType.SongInfo(song = song, target = file))
        host.showDialog(DialogType.SongTags(song = song, target = file))
        host.showDialog(DialogType.ConfirmExit)
        assertEquals(listOf<DialogType>(DialogType.ConfirmExit), host.openDialogs.value)
        host.dismissDialog()
        assertEquals(emptyList(), host.openDialogs.value)
    }

    @Test
    fun `the lookup fills the form under it in place and closing it uncovers that form`() = runTest {
        val host = DialogHost(backgroundScope)
        val info = DialogType.SongInfo(song = song, target = file)
        val form = DialogType.SongMetadata(song = song, values = emptyMap(), target = file)
        val lookup = DialogType.SongDetailsLookup(song = song, target = file, values = emptyMap(), draft = emptyMap(), formFillCount = 0)
        val filled = form.copy(draft = mapOf(ChordProMetadataFields.Field.ALBUM to "Nimrod"))
        host.showDialog(info)
        host.showDialog(form)
        host.showDialog(lookup)
        assertEquals(listOf(info, form, lookup), host.openDialogs.value)
        host.updateUnderlyingDialog(filled)
        assertEquals(listOf(info, filled, lookup), host.openDialogs.value)
        host.dismissSheet(lookup)
        assertEquals(filled, host.visibleDialog.value)
        assertEquals(listOf(info, filled), host.openDialogs.value)
    }

    @Test
    fun `closing everything takes the dialogs over the bottom one and asks that one to close itself`() = runTest {
        val host = DialogHost(backgroundScope)
        val info = DialogType.SongInfo(song = song, target = file)
        host.showDialog(info)
        host.showDialog(DialogType.SongTags(song = song, target = file))
        host.closeAll()
        assertEquals(listOf<DialogType>(info), host.openDialogs.value)
        assertEquals(info, host.closeRequest.value)
        host.dismissSheet(info)
        assertNull(host.visibleDialog.value)
    }

    @Test
    fun `closing everything takes the export screen at once`() = runTest {
        val host = DialogHost(backgroundScope)
        host.showDialog(DialogType.Export(song = song))
        host.closeAll()
        assertNull(host.visibleDialog.value)
        assertNull(host.closeRequest.value)
    }

    @Test
    fun `a confirmed removal closes the question and asks the cover sheet under it to close itself`() = runTest {
        val host = DialogHost(backgroundScope)
        val info = DialogType.SongInfo(song = song, target = file)
        val cover = DialogType.CoverArtSearch(song = song, target = file)
        host.showDialog(info)
        host.showDialog(cover)
        host.showDialog(DialogType.RemoveSongCoverArt(song = song, target = file))
        host.dismissDialogAndSheetUnder()
        assertEquals(listOf(info, cover), host.openDialogs.value)
        assertEquals(cover, host.closeRequest.value)
        host.dismissSheet(cover)
        assertEquals(listOf<DialogType>(info), host.openDialogs.value)
        assertNull(host.closeRequest.value)
    }

    @Test
    fun `the stack listeners see what was open before and after`() = runTest {
        val host = DialogHost(backgroundScope)
        val info = DialogType.SongInfo(song = song, target = file)
        val tags = DialogType.SongTags(song = song, target = file)
        val changes = mutableListOf<Pair<List<DialogType>, List<DialogType>>>()
        host.addOpenDialogsChange { before, after -> changes += before to after }
        host.showDialog(info)
        host.showDialog(tags)
        host.dismissDialog()
        assertEquals(
            listOf(
                emptyList<DialogType>() to listOf<DialogType>(info),
                listOf<DialogType>(info) to listOf(info, tags),
                listOf(info, tags) to listOf<DialogType>(info),
            ),
            changes,
        )
    }

    @Test
    fun `a dialog shown only over no dialog is seen by the listeners and never covers one`() = runTest {
        val host = DialogHost(backgroundScope)
        val changes = mutableListOf<List<DialogType>>()
        host.addOpenDialogsChange { _, after -> changes += after }
        assertEquals(true, host.showIfNoneIsShown(DialogType.WhatsNew))
        assertEquals(false, host.showIfNoneIsShown(DialogType.ConfirmExit))
        assertEquals(listOf(listOf<DialogType>(DialogType.WhatsNew)), changes)
        assertEquals(DialogType.WhatsNew, host.visibleDialog.value)
    }

    private val file = SongEditTarget.File(song.fileName)
    private val draft = SongEditTarget.EditorDraft(song.fileName, editorKey = "editor")
}
