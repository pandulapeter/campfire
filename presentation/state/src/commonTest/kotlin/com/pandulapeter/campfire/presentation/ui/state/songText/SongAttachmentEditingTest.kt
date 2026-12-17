/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songText

import androidx.lifecycle.SavedStateHandle
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.export.ExportAttachmentUseCase
import com.pandulapeter.campfire.domain.api.images.HoldPickedAttachmentsUseCase
import com.pandulapeter.campfire.domain.api.images.SaveSongAttachmentsResult
import com.pandulapeter.campfire.domain.api.images.SaveSongAttachmentsUseCase
import com.pandulapeter.campfire.presentation.ui.ChordProTagWriter
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.songAttachmentsToSave
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.pictures.AttachmentIntake
import com.pandulapeter.campfire.presentation.ui.pictures.PictureWork
import com.pandulapeter.campfire.presentation.ui.platform.FileOpener
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorTextEdit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.pandulapeter.campfire.presentation.ui.songInfo.hasMissingAttachments
import kotlin.test.assertNull

class SongAttachmentEditingTest {

    private val edits = mutableListOf<EditorTextEdit>()
    private val files = FakeSongFiles(mapOf(FILE to "{title: A}"))
    private val exported = mutableMapOf<String, ExportedFile>()
    private val openDialogs = MutableStateFlow<List<DialogType>>(emptyList())
    private val holds = mutableListOf<Set<String>>()
    private val heldAtSave = mutableListOf<Set<String>>()

    @Test
    fun `a file the sheet picked is held from the draft shelf’s tidying until the sheet closes`() = runTest {
        val editing = editing()
        openSheet()
        runCurrent()
        editing.pick(SongEditTarget.File(FILE)) { ImportedFile(name = "Sheet.pdf", bytes = ByteArray(1)) }
        runCurrent()
        assertEquals(setOf(PICKED), holds.last())

        openDialogs.value = emptyList()
        runCurrent()
        assertEquals(emptySet(), holds.last())
    }

    @Test
    fun `a process restored with the sheet open holds its picks from the start until the sheet closes`() = runTest {
        val savedState = SavedStateHandle()
        val editing = editing(savedState = savedState)
        openSheet()
        runCurrent()
        editing.pick(SongEditTarget.File(FILE)) { ImportedFile(name = "Sheet.pdf", bytes = ByteArray(1)) }
        runCurrent()

        val restoredState = SavedStateHandle(savedState.keys().associateWith { savedState.get<String>(it) })
        openDialogs.value = emptyList()
        runCurrent()
        holds.clear()
        editing(savedState = restoredState)
        runCurrent()
        assertEquals(listOf(setOf(PICKED)), holds)
        openSheet()
        runCurrent()
        assertEquals(setOf(PICKED), holds.last())
        openDialogs.value = emptyList()
        runCurrent()
        assertEquals(emptySet(), holds.last())
    }

    @Test
    fun `a sheet saving its picks holds them until the song is written - though it closes first`() = runTest {
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.loadSongContent(FILE)
        val editing = editing(store)
        openSheet()
        runCurrent()
        editing.pick(SongEditTarget.File(FILE)) { ImportedFile(name = "Sheet.pdf", bytes = ByteArray(1)) }
        runCurrent()

        editing.save(SongEditTarget.File(FILE), attachments = listOf(ChordProAttachment(source = PICKED)), offered = emptyList())
        openDialogs.value = emptyList()
        runCurrent()
        assertEquals(listOf(setOf(PICKED)), heldAtSave)
        assertEquals(emptySet(), holds.last())
    }

    @Test
    fun `the sheet’s attachments replace the ones it offered over the editor and one synced in meanwhile stays`() = runTest {
        val offered = ChordProAttachment(source = "0000000000000001.pdf", name = "Old")
        val synced = ChordProAttachment(source = "0000000000000002.mp3")
        val saved = ChordProAttachment(source = "0000000000000003.mp4", name = "New")
        editing().save(SongEditTarget.EditorDraft(FILE, editorKey = "editor"), attachments = listOf(saved), offered = listOf(offered))
        val text = ChordProAttachments.setAttachments("{title: A}", listOf(offered, synced))
        assertEquals(listOf(saved, synced), ChordProParser.parse(edits.single().edit(text)).metadata.attachments)
    }

    @Test
    fun `the sheet’s attachments are written into the file - whose held text follows`() = runTest {
        val attachment = ChordProAttachment(source = "0000000000000001.pdf", name = "Sheet")
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.loadSongContent(FILE)
        runCurrent()
        editing(store).save(SongEditTarget.File(FILE), attachments = listOf(attachment), offered = emptyList())
        runCurrent()
        assertEquals(listOf(attachment), ChordProParser.parse(files.files.getValue(FILE)).metadata.attachments)
        assertEquals(files.files[FILE], store.songTexts.value[FILE])
    }

    @Test
    fun `a file added for a missing attachment takes its place and its name - held until the song names it`() = runTest {
        val missing = ChordProAttachment(source = "0000000000000001.pdf", name = "Sheet")
        val other = ChordProAttachment(source = "0000000000000002.mp3")
        files.files[FILE] = ChordProAttachments.setAttachments("{title: A}", listOf(missing, other))
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.loadSongContent(FILE)
        runCurrent()
        editing(store).addMissing(SongEditTarget.File(FILE), missing) { ImportedFile(name = "scan.pdf", bytes = ByteArray(1)) }
        runCurrent()
        assertEquals(listOf(missing.copy(source = PICKED), other), ChordProParser.parse(files.files.getValue(FILE)).metadata.attachments)
        assertEquals(listOf(setOf(PICKED)), heldAtSave)
        assertEquals(emptySet(), holds.last())
    }

    @Test
    fun `a file added for an attachment its song no longer names is let go of`() = runTest {
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.loadSongContent(FILE)
        runCurrent()
        editing(store).addMissing(SongEditTarget.File(FILE), ChordProAttachment(source = "0000000000000001.pdf")) { ImportedFile(name = "scan.pdf", bytes = ByteArray(1)) }
        runCurrent()
        assertEquals("{title: A}", files.files[FILE])
    }

    @Test
    fun `an attachment is missing only once the files are listed without it`() {
        val text = "{title: A}\n{meta: attachment 0000000000000001.pdf Sheet}\n"
        assertFalse(hasMissingAttachments(text, fileSizes = null))
        assertTrue(hasMissingAttachments(text, fileSizes = emptyMap()))
        assertFalse(hasMissingAttachments(text, fileSizes = mapOf("0000000000000001.pdf" to 1L)))
        assertFalse(hasMissingAttachments("{title: My attachment}", fileSizes = emptyMap()))
    }

    @Test
    fun `an attachment nothing opens is said so`() = runTest {
        val sink = MessageSink(backgroundScope)
        val editing = editing(messageSink = sink)
        editing.open(ChordProAttachment(source = "0000000000000001.gp5"), name = "Solo", opener = FileOpener { false })
        runCurrent()
        assertEquals("Solo.gp5", exported.keys.single())
        assertEquals(listOf<Message>(Message.AttachmentNotOpened), sink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a draft that names the files the song has - under the same names - writes nothing`() {
        val offered = listOf(ChordProAttachment(source = "0000000000000001.pdf", name = "Sheet"), ChordProAttachment(source = "0000000000000002.mp3"))
        assertNull(songAttachmentsToSave(listOf(offered[0].copy(name = " Sheet "), offered[1].copy(name = " ")), offered))
        assertEquals(offered.reversed(), songAttachmentsToSave(offered.reversed(), offered))
    }

    @Test
    fun `a draft whose names differ only by what the writer cleans away writes nothing`() {
        val offered = listOf(ChordProAttachment(source = "0000000000000001.pdf", name = "Live at the Hall"))
        listOf("Live\tat the Hall", "Live at {the} Hall", "Live   at the  Hall", "Live\u00A0at the Hall").forEach { name ->
            assertNull(songAttachmentsToSave(listOf(offered[0].copy(name = name)), offered), name)
        }
    }

    private fun TestScope.editing(
        store: SongTextStore? = null,
        messageSink: MessageSink = MessageSink(backgroundScope),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): SongAttachmentEditing {
        val songTextStore = store ?: files.songTextStore(backgroundScope, messageSink)
        val metadataEditing = SongMetadataEditing(
            dialogHost = DialogHost(backgroundScope),
            messageSink = messageSink,
            songTextStore = songTextStore,
            songRenderer = testSongRenderer(),
            editorNotation = { UserPreferences.Notation.STANDARD },
            retainedEditorField = { null },
            editorDraft = { null },
            emitEditorTextEdit = { edits += it },
            setChordProTag = ChordProTagWriter,
        )
        return SongAttachmentEditing(
            scope = backgroundScope,
            messageSink = messageSink,
            songTextStore = songTextStore,
            songMetadataEditing = metadataEditing,
            intake = AttachmentIntake(addDraftAttachment = { _, _ -> ImageIntake.Accepted(PICKED) }, messageSink = messageSink, work = PictureWork()),
            work = PictureWork(),
            saveSongAttachments = object : SaveSongAttachmentsUseCase {
                override suspend fun invoke(fileName: String, expectedText: String, attachments: List<ChordProAttachment>): SaveSongAttachmentsResult {
                    heldAtSave += holds.lastOrNull().orEmpty()
                    val text = ChordProAttachments.setAttachments(expectedText, attachments)
                    files.files[fileName] = text
                    return SaveSongAttachmentsResult.Saved(text)
                }
            },
            exportAttachment = object : ExportAttachmentUseCase {
                override suspend fun invoke(source: String, name: String) =
                    ExportedFile(name = "$name.${source.substringAfterLast('.')}", mimeType = "", bytes = ByteArray(1)).also { exported[it.name] = it }
            },
            holdPickedAttachments = object : HoldPickedAttachmentsUseCase {
                override suspend fun invoke(names: Set<String>) {
                    holds += names
                }
            },
            savedStateStore = SavedStateStore(savedState, backgroundScope),
            librarySizes = MutableStateFlow<LibraryFileSizes?>(null),
            openDialogs = openDialogs,
        )
    }

    private fun openSheet() {
        val song = Song(
            fileName = FILE, title = "A", artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
            coverArtUrl = null, hasChords = false, canUpdateFileName = false, lastModified = 0L, size = 0L,
        )
        openDialogs.value = listOf(DialogType.SongAttachments(song = song, attachments = emptyList(), target = SongEditTarget.File(FILE)))
    }

    private companion object {
        const val FILE = "song.cho"
        const val PICKED = "0000000000000009.pdf"
    }
}
