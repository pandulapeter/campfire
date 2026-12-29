/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.image.ImageSize
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFileMissingException
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.repository.api.EditorDraftRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.repository.implementation.base.TEST_NOW
import com.pandulapeter.campfire.data.repository.implementation.base.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.ImageShelf
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.model.hashing.Sha256
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ImageRepositoryImplTest {

    private val local = FakeImageLocalSource()
    private val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Idle(emptyList()))
    private var songFiles = emptySet<String>()
    private var isSongFolderMissing = false
    private val deletions = FakeRecentlyDeletedLocalSource()

    /** Of the process the last [repository] was made for. */
    private lateinit var recentlyDeleted: RecentlyDeletedRepositoryImpl

    @Test
    fun `a picture is named by its content and its format whatever it arrived as`() = runTest {
        val repository = repository()

        val intake = repository.withImagesKept { it.addImage(PHOTO) }

        val name = assertAccepted(intake)
        assertEquals(Sha256.hashToHex(PHOTO).take(16) + ".png", name)
        assertTrue(LibraryFiles.isLibraryFileNamedFor(name, Sha256.hashToHex(PHOTO)))
        assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[name])
        assertEquals(ImageSize(width = 40, height = 30), repository.loadImageSize(name))
    }

    @Test
    fun `a picture kept nowhere is sized from its bytes writing nothing and what is no picture has no size`() = runTest {
        val repository = repository()

        assertEquals(ImageSize(width = 40, height = 30), repository.readImageSize(PHOTO))
        assertEquals(null, repository.readImageSize("{title: Not a picture}".encodeToByteArray()))
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `the same picture added twice is one file`() = runTest {
        val repository = repository()

        val first = repository.withImagesKept { it.addImage(PHOTO) }
        val second = repository.withImagesKept { it.addImage(PHOTO.copyOf()) }

        assertEquals(first, second)
        assertEquals(1, local.shelves.getValue(ImageShelf.LIBRARY).size)
    }

    @Test
    fun `a different picture that would take an existing name takes more digits`() = runTest {
        val repository = repository()
        val shortName = Sha256.hashToHex(PHOTO).take(16) + ".png"
        local.shelves.getValue(ImageShelf.LIBRARY)[shortName] = OTHER

        val name = assertAccepted(repository.withImagesKept { it.addImage(PHOTO) })

        assertEquals(Sha256.hashToHex(PHOTO).take(17) + ".png", name)
        assertContentEquals(OTHER, local.shelves.getValue(ImageShelf.LIBRARY)[shortName])
    }

    @Test
    fun `the name a picture would take is the one it is then stored under even a taken one and asking writes nothing`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[Sha256.hashToHex(PHOTO).take(16) + ".png"] = OTHER

        val planned = repository.libraryNameOf(PHOTO)
        val untouched = local.shelves.getValue(ImageShelf.LIBRARY).keys.toSet()
        val stored = repository.withImagesKept { it.addImage(PHOTO) }

        assertEquals(ImageIntake.Accepted(Sha256.hashToHex(PHOTO).take(17) + ".png"), planned)
        assertEquals(1, untouched.size)
        assertEquals(planned, stored)
        assertEquals(ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE), repository.libraryNameOf("{title: x}".encodeToByteArray()))
    }

    @Test
    fun `the library’s picture names are listed sorted and never the draft’s`() = runTest {
        val repository = repository()
        val stored = assertAccepted(repository.withImagesKept { it.addImage(PHOTO) })
        repository.addDraftImage(PHOTO.copyOf())
        val otherName = "0000000000000000.png"
        local.shelves.getValue(ImageShelf.LIBRARY)[otherName] = OTHER

        assertEquals(listOf(otherName, stored).sorted(), repository.loadLibraryImageNames())
    }

    @Test
    fun `what cannot be shown everywhere or is too large is refused and nothing is written`() = runTest {
        val repository = repository()
        val heic = byteArrayOf(0, 0, 0, 24) + "ftypheic".encodeToByteArray() + ByteArray(12)

        assertEquals(ImageIntake.Refused(ImageRefusal.UNSUPPORTED_FORMAT), repository.addDraftImage(heic))
        assertEquals(ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE), repository.addDraftImage("{title: x}".encodeToByteArray()))
        assertEquals(
            ImageIntake.Refused(ImageRefusal.TOO_LARGE),
            repository.addDraftImage(PHOTO + ByteArray(ImportLimits.MAX_IMAGE_FILE_SIZE.toInt())),
        )
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `a draft picture waits outside the library until Save moves it`() = runTest {
        val repository = repository()

        val name = assertAccepted(repository.addDraftImage(PHOTO))
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())
        assertContentEquals(PHOTO, repository.loadImage(name))
        val renamed = repository.withImagesKept { writer -> writer.moveDraftImages(setOf(name)).also { publish(song("a.cho", name)) } }
        repository.clearDraftImages()

        assertEquals(emptyMap(), renamed)
        assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[name])
        assertTrue(local.shelves.getValue(ImageShelf.DRAFT).isEmpty())
    }

    @Test
    fun `a picture no song names is deleted once the library has been read and a named one is kept`() = runTest {
        val repository = repository()
        val kept = assertAccepted(repository.withImagesKept { it.addImage(PHOTO) })
        val dropped = assertAccepted(repository.withImagesKept { it.addImage(OTHER) })
        publish(song("a.cho", kept))
        runCurrent()

        assertEquals(setOf(kept), local.shelves.getValue(ImageShelf.LIBRARY).keys)
        assertTrue(dropped !in local.shelves.getValue(ImageShelf.LIBRARY))
    }

    @Test
    fun `the library’s sizes count its pictures and follow every write and leave the draft’s out of the totals only`() = runTest {
        val repository = repository()
        runCurrent()
        assertEquals(LibraryFileSizes(picturesSize = 0, attachmentsSize = 0), repository.librarySizes.value)

        val name = assertAccepted(repository.withImagesKept { it.addImage(PHOTO) })
        repository.addDraftImage(OTHER)
        publish(song("a.cho", name))
        runCurrent()

        val draftName = assertAccepted(repository.addDraftImage(OTHER))
        runCurrent()
        val sizes = repository.librarySizes.value
        assertEquals(PHOTO.size.toLong(), sizes?.picturesSize)
        assertEquals(0L, sizes?.attachmentsSize)
        assertEquals(mapOf(name to PHOTO.size.toLong(), draftName to OTHER.size.toLong()), sizes?.fileSizes)
    }

    @Test
    fun `the library’s sizes are listed once a kept block lets go rather than for every file stored in it`() = runTest {
        val repository = repository()
        runCurrent()
        val listings = local.librarySizeListings

        repository.withImagesKept { writer ->
            val names = List(FILES_IN_ONE_BLOCK) { index ->
                assertAccepted(writer.addImage(png(width = 20 + index, height = 20))).also { runCurrent() }
            }
            publish(song("a.cho", *names.toTypedArray()))
            assertEquals(listings, local.librarySizeListings, "Listings while the block holds")
        }
        runCurrent()

        assertEquals(listings + 1, local.librarySizeListings)
        assertEquals(FILES_IN_ONE_BLOCK, repository.librarySizes.value?.fileSizes?.size)
    }

    @Test
    fun `a file only an attachment names is kept by the pruning and counted as an attachment`() = runTest {
        val repository = repository()
        val attached = assertAccepted(repository.withImagesKept { it.addAttachment(DOCUMENT, "PDF") })
        val dropped = assertAccepted(repository.withImagesKept { it.addAttachment(OTHER_DOCUMENT, ".mp3") })
        publish(song("a.cho").copy(attachmentNames = setOf(attached)))
        runCurrent()

        assertEquals(Sha256.hashToHex(DOCUMENT).take(16) + ".pdf", attached)
        assertEquals(setOf(attached), local.shelves.getValue(ImageShelf.LIBRARY).keys)
        assertTrue(dropped !in local.shelves.getValue(ImageShelf.LIBRARY))
        assertEquals(
            LibraryFileSizes(picturesSize = 0, attachmentsSize = DOCUMENT.size.toLong(), fileSizes = mapOf(attached to DOCUMENT.size.toLong())),
            repository.librarySizes.value,
        )
    }

    @Test
    fun `an attachment of a type not taken or past its limit is refused and nothing is written`() = runTest {
        val repository = repository()

        assertEquals(ImageIntake.Refused(ImageRefusal.UNSUPPORTED_FORMAT), repository.addDraftAttachment(DOCUMENT, "exe"))
        assertEquals(ImageIntake.Refused(ImageRefusal.UNSUPPORTED_FORMAT), repository.addDraftAttachment(DOCUMENT, ""))
        assertEquals(
            ImageIntake.Refused(ImageRefusal.TOO_LARGE),
            repository.addDraftAttachment(ByteArray(ImportLimits.MAX_ATTACHMENT_FILE_SIZE.toInt() + 1), "pdf"),
        )
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `a draft attachment moves into the library under its name and so does a picture attached past a picture’s limit`() = runTest {
        val repository = repository()
        val document = assertAccepted(repository.addDraftAttachment(DOCUMENT, "pdf"))
        val largePhoto = PHOTO + ByteArray(ImportLimits.MAX_IMAGE_FILE_SIZE.toInt())
        val photo = assertAccepted(repository.addDraftAttachment(largePhoto, "png"))

        val renamed = repository.withImagesKept { it.moveDraftImages(setOf(document, photo)) }

        assertEquals(emptyMap(), renamed)
        assertContentEquals(DOCUMENT, local.shelves.getValue(ImageShelf.LIBRARY)[document])
        assertContentEquals(largePhoto, local.shelves.getValue(ImageShelf.LIBRARY)[photo])
    }

    @Test
    fun `a draft attachment an open sheet holds outlives the draft being cleared until the sheet lets it go`() = runTest {
        val repository = repository()
        val document = assertAccepted(repository.addDraftAttachment(DOCUMENT, "pdf"))
        repository.holdPickedAttachments(setOf(document))

        repository.clearDraftImages()
        assertContentEquals(DOCUMENT, local.shelves.getValue(ImageShelf.DRAFT)[document])

        repository.holdPickedAttachments(emptySet())
        repository.clearDraftImages()
        assertTrue(local.shelves.getValue(ImageShelf.DRAFT).isEmpty())
    }

    @Test
    fun `nothing is pruned while a song file of the folder is missing from the list`() = runTest {
        repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        publish(song("a.cho"))
        songFiles = setOf("a.cho", "unreadable.cho")
        runCurrent()

        assertTrue(NAME in local.shelves.getValue(ImageShelf.LIBRARY))
    }

    @Test
    fun `nothing is pruned while the songs’ folder is gone - and pruning resumes once it is back`() = runTest {
        repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        isSongFolderMissing = true
        publish()
        runCurrent()
        assertTrue(NAME in local.shelves.getValue(ImageShelf.LIBRARY))

        isSongFolderMissing = false
        publish(song("a.cho"))
        runCurrent()
        assertTrue(NAME !in local.shelves.getValue(ImageShelf.LIBRARY))
    }

    @Test
    fun `nothing is pruned while the list is still being read`() = runTest {
        repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        songs.value = DataState.Loading(listOf(song("a.cho")))
        runCurrent()

        assertTrue(NAME in local.shelves.getValue(ImageShelf.LIBRARY))
    }

    @Test
    fun `a picture the editor’s open text names is kept until the editor lets it go`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        repository.holdEditorImages(setOf(NAME))
        publish(song("a.cho"))
        runCurrent()
        assertTrue(NAME in local.shelves.getValue(ImageShelf.LIBRARY))

        repository.holdEditorImages(emptySet())
        runCurrent()
        assertTrue(NAME !in local.shelves.getValue(ImageShelf.LIBRARY))
    }

    @Test
    fun `on launch the draft keeps only the pictures its saved text and the one set aside name - which the library keeps too`() = runTest {
        val other = Sha256.hashToHex(OTHER).take(16) + ".png"
        local.shelves.getValue(ImageShelf.DRAFT)[NAME] = PHOTO
        local.shelves.getValue(ImageShelf.DRAFT)[other] = OTHER
        local.shelves.getValue(ImageShelf.LIBRARY)[other] = OTHER
        val setAside = EditorDraft(fileName = "aside.cho", text = "{image: src=$other}", isSetAside = true)
        repository(draft = EditorDraft(fileName = "draft.cho", text = "{title: Draft}\n{image: src=$NAME}", setAside = setAside)).holdPickedAttachments(emptySet())
        runCurrent()

        assertEquals(setOf(NAME, other), local.shelves.getValue(ImageShelf.DRAFT).keys)
        assertTrue(other in local.shelves.getValue(ImageShelf.LIBRARY))
    }

    @Test
    fun `on launch the draft’s pictures are all kept while the draft cannot be read`() = runTest {
        local.shelves.getValue(ImageShelf.DRAFT)[NAME] = PHOTO
        repository(draftReadFails = true).holdPickedAttachments(emptySet())
        runCurrent()

        assertTrue(NAME in local.shelves.getValue(ImageShelf.DRAFT))
    }

    @Test
    fun `a picture of more pixels than every platform decodes safely is refused`() = runTest {
        assertEquals(ImageIntake.Refused(ImageRefusal.TOO_MANY_PIXELS), repository().addDraftImage(png(width = 16_384, height = 16_384)))
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `on launch the draft’s pictures no draft names are deleted`() = runTest {
        local.shelves.getValue(ImageShelf.DRAFT)[NAME] = PHOTO
        repository(draft = null).holdPickedAttachments(emptySet())
        runCurrent()

        assertTrue(local.shelves.getValue(ImageShelf.DRAFT).isEmpty())
    }

    @Test
    fun `on launch the draft keeps what a restored Attachments sheet picked however late it says so`() = runTest {
        val other = Sha256.hashToHex(OTHER).take(16) + ".png"
        local.shelves.getValue(ImageShelf.DRAFT)[NAME] = PHOTO
        local.shelves.getValue(ImageShelf.DRAFT)[other] = OTHER
        val repository = repository(draft = null)
        runCurrent()
        repository.holdPickedAttachments(setOf(NAME))
        runCurrent()

        assertEquals(setOf(NAME), local.shelves.getValue(ImageShelf.DRAFT).keys)
    }

    @Test
    fun `a song written inside a kept block keeps its new picture`() = runTest {
        val repository = repository()
        runCurrent()
        repository.withImagesKept { writer ->
            val name = assertAccepted(writer.addImage(PHOTO))
            // A prune asked for meanwhile waits for the block, and then sees the song.
            publish()
            runCurrent()
            publish(song("a.cho", name))
        }
        runCurrent()

        assertEquals(1, local.shelves.getValue(ImageShelf.LIBRARY).size)
    }

    @Test
    fun `pictures a sync run writes before the songs naming them are not pruned until it ends and a stray one is then`() = runTest {
        val repository = repository()
        publish(song("a.cho"))
        runCurrent()
        val third = png(width = 20, height = 20)
        val other = Sha256.hashToHex(third).take(16) + ".png"
        val stray = Sha256.hashToHex(OTHER).take(16) + ".png"
        repository.withPruningHeld {
            // As a run's downloads land: the pictures first, and a refresh of the songs read so far, one naming another
            // picture, asks for a prune.
            local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
            local.shelves.getValue(ImageShelf.LIBRARY)[other] = third
            local.shelves.getValue(ImageShelf.LIBRARY)[stray] = OTHER
            publish(song("a.cho"), song("b.cho", other))
            runCurrent()
            assertEquals(setOf(NAME, other, stray), local.shelves.getValue(ImageShelf.LIBRARY).keys)
            publish(song("a.cho"), song("b.cho", other), song("c.cho", NAME))
        }
        runCurrent()

        assertEquals(setOf(NAME, other), local.shelves.getValue(ImageShelf.LIBRARY).keys)
    }

    private fun publish(vararg list: Song) {
        songFiles = list.mapTo(mutableSetOf()) { it.fileName }
        songs.value = DataState.Idle(list.toList())
    }

    @Test
    fun `a picture whose line comes back by Undo after a Save let the library prune it is saved again`() = runTest {
        val repository = repository()
        runCurrent()
        val name = assertAccepted(repository.addDraftImage(PHOTO))
        repository.holdEditorImages(setOf(name))
        repository.withImagesKept { writer -> writer.moveDraftImages(setOf(name)).also { publish(song("a.cho", name)) } }
        runCurrent()

        // The line removed and saved: the library prunes the picture no song and no editor names.
        repository.holdEditorImages(emptySet())
        repository.withImagesKept { publish(song("a.cho")) }
        runCurrent()
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())

        // Undo brings the line back, and the next Save has it to put into the library again.
        repository.holdEditorImages(setOf(name))
        val renamed = repository.withImagesKept { writer -> writer.moveDraftImages(setOf(name)).also { publish(song("a.cho", name)) } }
        runCurrent()

        assertEquals(emptyMap(), renamed)
        assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[name])
        assertContentEquals(PHOTO, repository.loadImage(name))
    }

    @Test
    fun `a picture the song had before the editor opened is saved again by an Undo after a Save and gone at the next launch otherwise`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        repository.holdEditorImages(setOf(NAME))
        publish(song("a.cho", NAME))
        runCurrent()

        // The line removed and saved: the library lets go of the picture, the editor does not.
        repository.holdEditorImages(emptySet())
        repository.withImagesKept { publish(song("a.cho")) }
        runCurrent()
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())
        assertContentEquals(PHOTO, repository.loadImage(NAME))

        // Undo brings the line back, and the next Save the picture.
        repository.holdEditorImages(setOf(NAME))
        repository.withImagesKept { writer -> writer.moveDraftImages(setOf(NAME)).also { publish(song("a.cho", NAME)) } }
        runCurrent()
        assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[NAME])

        repository.holdEditorImages(emptySet())
        repository.withImagesKept { publish(song("a.cho")) }
        runCurrent()
        repository.clearDraftImages()
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())

        repository(draft = null).holdPickedAttachments(emptySet())
        runCurrent()
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `a picture cut from one song and saved is kept for another song it is pasted into`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        repository.holdEditorImages(setOf(NAME))
        publish(song("a.cho", NAME), song("b.cho"))
        runCurrent()

        // The line cut and saved, then the editor closed: the library prunes the picture nothing names any more.
        repository.holdEditorImages(emptySet())
        repository.withImagesKept { publish(song("a.cho"), song("b.cho")) }
        runCurrent()
        repository.clearDraftImages()
        runCurrent()
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())

        // Another song's editor has the line pasted, and its Save puts the picture back into the library.
        repository.holdEditorImages(setOf(NAME))
        val renamed = repository.withImagesKept { writer -> writer.moveDraftImages(setOf(NAME)).also { publish(song("a.cho"), song("b.cho", NAME)) } }
        runCurrent()

        assertEquals(emptyMap(), renamed)
        assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[NAME])
    }

    @Test
    fun `a picture of a deleted song no editor named is not kept on the draft shelf`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        publish(song("a.cho", NAME))
        runCurrent()

        repository.withImagesKept { publish() }
        runCurrent()

        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `a picture of a deleted song is saved again by its Undo and leaves no copy behind at the next launch`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        publish(song("a.cho", NAME))
        runCurrent()

        val deleted = recentlyDeleted.addSong(deletedSong(NAME))
        repository.withImagesKept { publish() }
        runCurrent()
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())
        assertContentEquals(PHOTO, repository.loadImage(NAME))
        // An editor closing meanwhile empties the shelf of its own pictures alone.
        repository.clearDraftImages()

        val renamed = recentlyDeleted.restoring(deleted) {
            repository.withImagesKept { writer -> writer.moveDraftImages(setOf(NAME)).also { publish(song("a.cho", NAME)) } }
        }
        runCurrent()
        assertEquals(emptyMap(), renamed)
        assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[NAME])

        repository().holdPickedAttachments(emptySet())
        runCurrent()
        assertTrue(NAME !in local.shelves.getValue(ImageShelf.DRAFT))
    }

    @Test
    fun `a deleted song’s file that cannot be moved aside stays in the library until a later read and holds up no other`() = runTest {
        val repository = repository()
        val other = Sha256.hashToHex(OTHER).take(16) + ".png"
        val unheld = Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"
        local.shelves.getValue(ImageShelf.LIBRARY) += mapOf(NAME to PHOTO, other to OTHER, unheld to DOCUMENT)
        local.immovable += NAME
        publish(song("a.cho", NAME, other, unheld))
        runCurrent()

        recentlyDeleted.addSong(deletedSong(NAME))
        recentlyDeleted.addSong(deletedSong(other))
        repository.withImagesKept { publish() }
        runCurrent()
        assertEquals(setOf(NAME), local.shelves.getValue(ImageShelf.LIBRARY).keys)
        assertEquals(setOf(other), local.shelves.getValue(ImageShelf.DRAFT).keys)
        assertEquals(setOf(NAME, other), repository.librarySizes.value?.fileSizes?.keys)

        local.immovable.clear()
        songs.value = DataState.Loading(emptyList())
        runCurrent()
        publish()
        runCurrent()
        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())
        assertEquals(setOf(NAME, other), local.shelves.getValue(ImageShelf.DRAFT).keys)
    }

    @Test
    fun `a deleted song’s file whose move fails once it has arrived is not tidied off the draft shelf`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        local.failingOnceMoved += NAME
        publish(song("a.cho", NAME))
        runCurrent()

        recentlyDeleted.addSong(deletedSong(NAME))
        repository.withImagesKept { publish() }
        runCurrent()
        repository.clearDraftImages()

        assertContentEquals(PHOTO, repository.loadImage(NAME))
    }

    @Test
    fun `a draft file the library holds under its name with other bytes of the same size takes the next name`() = runTest {
        val repository = repository()
        val name = assertAccepted(repository.addDraftAttachment(DOCUMENT, "pdf"))
        val sameSizeOther = DOCUMENT.copyOf().also { it[0] = 'x'.code.toByte() }
        local.shelves.getValue(ImageShelf.LIBRARY)[name] = sameSizeOther

        val renamed = repository.withImagesKept { writer -> writer.moveDraftImages(setOf(name)).also { publish(song("a.cho", name, it.getValue(name))) } }

        assertEquals(mapOf(name to Sha256.hashToHex(DOCUMENT).take(17) + ".pdf"), renamed)
        assertContentEquals(DOCUMENT, local.shelves.getValue(ImageShelf.LIBRARY)[renamed.getValue(name)])
        assertContentEquals(sameSizeOther, local.shelves.getValue(ImageShelf.LIBRARY)[name])
    }

    @Test
    fun `a draft file that is not what its name says is taken in by its bytes`() = runTest {
        val repository = repository()
        val wrongName = "0000000000000000.pdf"
        local.shelves.getValue(ImageShelf.DRAFT)[wrongName] = DOCUMENT

        val renamed = repository.withImagesKept { writer -> writer.moveDraftImages(setOf(wrongName)).also { publish(song("a.cho", it.getValue(wrongName))) } }

        assertEquals(mapOf(wrongName to Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"), renamed)
        assertContentEquals(DOCUMENT, local.shelves.getValue(ImageShelf.LIBRARY)[renamed.getValue(wrongName)])
    }

    @Test
    fun `a file is hashed and compared on the computation dispatcher and never on the caller’s`() = runTest {
        val environment = testEnvironment()
        val repository = repository(environment = environment)
        val sameSizeOther = DOCUMENT.copyOf().also { it[0] = 'x'.code.toByte() }
        val shortName = Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"
        local.shelves.getValue(ImageShelf.LIBRARY)[shortName] = sameSizeOther
        publish(song("a.cho", shortName))

        assertAccepted(repository.libraryNameOfAttachment(DOCUMENT, "pdf"))
        assertAccepted(repository.addDraftAttachment(DOCUMENT, "pdf"))
        assertAccepted(repository.withImagesKept { it.addAttachment(DOCUMENT, "pdf") })

        // Each of the three read the file of the same size under the name to compare it.
        assertEquals(3, local.comparingReads.size)
        assertTrue(local.comparingReads.all { it === environment.computation }, "Read on ${local.comparingReads}")
    }

    @Test
    fun `a file of another size under a name makes it taken without being read`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"] = OTHER_DOCUMENT

        val name = assertAccepted(repository.withImagesKept { it.addAttachment(DOCUMENT, "pdf") })

        assertEquals(Sha256.hashToHex(DOCUMENT).take(17) + ".pdf", name)
        assertTrue(local.comparingReads.isEmpty())
    }

    @Test
    fun `a picture cut off inside its data has no size wherever it is kept or read from`() = runTest {
        val repository = repository()
        val cut = PHOTO.copyOf(CUT_PHOTO_SIZE)

        val stored = assertAccepted(repository.withImagesKept { writer ->
            writer.addImage(cut).also { assertEquals(null, repository.loadImageSize(assertAccepted(it))) }
        })
        val draft = assertAccepted(repository.addDraftImage(cut))

        assertEquals(stored, draft)
        assertEquals(null, repository.loadImageSize(draft))
        assertEquals(null, repository.readImageSize(cut))
    }

    @Test
    fun `a staged picture is named from its head as one in memory is and moved into the library`() = runTest {
        val repository = repository()
        val staged = local.stage(PHOTO, ".png")

        val planned = repository.libraryNameOf(IncomingContent.Staged(staged))
        val stored = repository.withImagesKept { writer ->
            // Looked at inside the block, since a song naming the picture is what keeps it from the next prune.
            writer.addImage(IncomingContent.Staged(staged)).also {
                assertContentEquals(PHOTO, local.shelves.getValue(ImageShelf.LIBRARY)[NAME])
                assertEquals(ImageSize(width = 40, height = 30), repository.loadImageSize(NAME))
            }
        }

        assertEquals(ImageIntake.Accepted(NAME), planned)
        assertEquals(planned, stored)
        assertTrue(local.staged.isEmpty())
    }

    @Test
    fun `a staged file is refused as one in memory is and nothing is moved`() = runTest {
        val repository = repository()
        val text = local.stage("{title: x}".encodeToByteArray())
        val large = local.stage(PHOTO + ByteArray(ImportLimits.MAX_IMAGE_FILE_SIZE.toInt()), ".png")
        val program = local.stage(DOCUMENT, ".exe")

        assertEquals(ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE), repository.withImagesKept { it.addImage(IncomingContent.Staged(text)) })
        assertEquals(ImageIntake.Refused(ImageRefusal.TOO_LARGE), repository.libraryNameOf(IncomingContent.Staged(large)))
        assertEquals(ImageIntake.Refused(ImageRefusal.UNSUPPORTED_FORMAT), repository.withImagesKept { it.addAttachment(IncomingContent.Staged(program), "exe") })
        assertTrue(local.shelves.values.all { it.isEmpty() })
        assertEquals(3, local.staged.size)
    }

    @Test
    fun `a staged file the library holds under its name is not written over and other bytes there take the next name`() = runTest {
        val repository = repository()
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO.copyOf()
        val same = local.stage(PHOTO, ".png")
        val sameSizeOther = DOCUMENT.copyOf().also { it[it.lastIndex] = 'x'.code.toByte() }
        local.shelves.getValue(ImageShelf.LIBRARY)[Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"] = sameSizeOther
        val document = local.stage(DOCUMENT, ".pdf")
        publish(song("a.cho", NAME, Sha256.hashToHex(DOCUMENT).take(16) + ".pdf", Sha256.hashToHex(DOCUMENT).take(17) + ".pdf"))

        assertEquals(NAME, assertAccepted(repository.withImagesKept { it.addImage(IncomingContent.Staged(same)) }))
        val attached = assertAccepted(repository.withImagesKept { it.addAttachment(IncomingContent.Staged(document), "pdf") })

        assertEquals(Sha256.hashToHex(DOCUMENT).take(17) + ".pdf", attached)
        assertContentEquals(sameSizeOther, local.shelves.getValue(ImageShelf.LIBRARY)[Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"])
        assertContentEquals(DOCUMENT, local.shelves.getValue(ImageShelf.LIBRARY)[attached])
    }

    @Test
    fun `a staged picture that is gone fails its planning`() = runTest {
        val repository = repository()
        val staged = local.stage(PHOTO, ".png")
        local.staged.clear()

        assertFailsWith<StagedFileMissingException> { repository.libraryNameOf(IncomingContent.Staged(staged)) }
    }

    @Test
    fun `a staged picture is read whole for a preview and stays staged`() = runTest {
        val repository = repository()
        val staged = local.stage(PHOTO, ".png")

        assertContentEquals(PHOTO, repository.loadStagedImage(staged))
        assertContentEquals(PHOTO, local.staged[staged.name])
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `a staged picture that is gone or larger than a picture may be reads as none`() = runTest {
        val repository = repository()
        val gone = local.stage(PHOTO, ".png").also { local.staged.remove(it.name) }
        val large = local.stage(PHOTO + ByteArray(ImportLimits.MAX_IMAGE_FILE_SIZE.toInt()), ".png")

        assertEquals(null, repository.loadStagedImage(gone))
        assertEquals(null, repository.loadStagedImage(large))
    }

    @Test
    fun `a deleted song’s picture outlives an editor closing and a restart and goes with its deletion`() = runTest {
        val repository = repository()
        val id = deleteSongNaming(repository, NAME)
        repository.clearDraftImages()
        assertEquals(setOf(NAME), local.shelves.getValue(ImageShelf.DRAFT).keys)

        val restarted = repository()
        restarted.holdPickedAttachments(emptySet())
        runCurrent()
        assertContentEquals(PHOTO, restarted.loadImage(NAME))

        recentlyDeleted.delete(id)
        restarted.releaseDeletedFiles()
        assertTrue(local.shelves.values.all { it.isEmpty() })
    }

    @Test
    fun `a picture two deleted songs name goes with the last of them`() = runTest {
        val repository = repository()
        val first = deleteSongNaming(repository, NAME)
        val second = recentlyDeleted.addSong(deletedSong(NAME)).id
        repository.holdPickedAttachments(emptySet())
        runCurrent()

        recentlyDeleted.delete(first)
        repository.releaseDeletedFiles()
        assertEquals(setOf(NAME), local.shelves.getValue(ImageShelf.DRAFT).keys)

        recentlyDeleted.delete(second)
        repository.releaseDeletedFiles()
        assertTrue(local.shelves.getValue(ImageShelf.DRAFT).isEmpty())
    }

    @Test
    fun `letting go of a deletion leaves what the draft or an open sheet or an editor names`() = runTest {
        val other = Sha256.hashToHex(OTHER).take(16) + ".png"
        val sheet = Sha256.hashToHex(DOCUMENT).take(16) + ".pdf"
        local.shelves.getValue(ImageShelf.DRAFT) += mapOf(other to OTHER, sheet to DOCUMENT)
        val repository = repository(draft = EditorDraft(fileName = "draft.cho", text = "{image: src=$other}"))
        repository.holdPickedAttachments(setOf(sheet))
        val id = deleteSongNaming(repository, NAME)
        repository.holdEditorImages(setOf(NAME))
        runCurrent()

        recentlyDeleted.delete(id)
        repository.releaseDeletedFiles()

        assertEquals(setOf(NAME, other, sheet), local.shelves.getValue(ImageShelf.DRAFT).keys)
    }

    @Test
    fun `what a text brought back names outlives its deletion and the next one let go of before the editor says so`() = runTest {
        val repository = repository()
        val id = deleteSongNaming(repository, NAME)
        repository.holdPickedAttachments(emptySet())
        runCurrent()

        repository.holdTakenBackFiles(setOf(NAME))
        recentlyDeleted.delete(id)
        repeat(2) { repository.releaseDeletedFiles() }
        assertEquals(setOf(NAME), local.shelves.getValue(ImageShelf.DRAFT).keys)

        repository.clearDraftImages()
        assertTrue(local.shelves.getValue(ImageShelf.DRAFT).isEmpty())
    }

    @Test
    fun `nothing is deleted from either shelf while a deletion cannot be read`() = runTest {
        deletions.unreadable["damaged"] = TEST_NOW.toEpochMilliseconds()
        val other = Sha256.hashToHex(OTHER).take(16) + ".png"
        local.shelves.getValue(ImageShelf.DRAFT)[other] = OTHER
        local.shelves.getValue(ImageShelf.LIBRARY)[NAME] = PHOTO
        val repository = repository()
        repository.holdPickedAttachments(emptySet())
        publish(song("a.cho"))
        runCurrent()
        repository.clearDraftImages()

        assertTrue(local.shelves.getValue(ImageShelf.LIBRARY).isEmpty())
        assertEquals(setOf(NAME, other), local.shelves.getValue(ImageShelf.DRAFT).keys)
    }

    /** Answers the deletion's id, the picture [name] having been the library's until the song naming it went. */
    private suspend fun TestScope.deleteSongNaming(repository: ImageRepositoryImpl, name: String): String {
        local.shelves.getValue(ImageShelf.LIBRARY)[name] = PHOTO
        publish(song("a.cho", name))
        runCurrent()
        val deleted = recentlyDeleted.addSong(deletedSong(name))
        repository.withImagesKept { publish() }
        runCurrent()
        return deleted.id
    }

    private fun deletedSong(name: String) =
        DeletedSong(fileName = "a.cho", text = "{image: src=$name}", setlists = emptyList(), overrides = SongOverrides())

    private fun TestScope.repository(
        draft: EditorDraft? = null,
        draftReadFails: Boolean = false,
        environment: RepositoryEnvironment = testEnvironment(),
    ) = ImageRepositoryImpl(
        recentlyDeletedRepository = RecentlyDeletedRepositoryImpl(localSource = deletions, environment = environment).also { recentlyDeleted = it },
        imageLocalSource = local,
        songRepository = RecordingSongRepository(songs = songs, songFileNames = { songFiles }),
        libraryFileLocalSource = FakeSongFolder(isMissing = { isSongFolderMissing }),
        editorDraftRepository = object : EditorDraftRepository {
            override suspend fun loadEditorDraft() = if (draftReadFails) throw LibraryStorageException("Not readable now.") else draft

            override suspend fun saveEditorDraft(draft: EditorDraft?) = throw UnsupportedOperationException()
        },
        environment = environment,
    )

    private fun assertAccepted(intake: ImageIntake) = (intake as? ImageIntake.Accepted)?.name ?: throw AssertionError("Refused: $intake")

    private companion object {

        val PHOTO = png(width = 40, height = 30)

        /** Past [PHOTO]'s header, before its last chunk. */
        const val CUT_PHOTO_SIZE = 33
        const val FILES_IN_ONE_BLOCK = 5
        val OTHER = png(width = 10, height = 10)
        val NAME = Sha256.hashToHex(PHOTO).take(16) + ".png"
        val DOCUMENT = "%PDF-1.7 a sheet of music".encodeToByteArray()
        val OTHER_DOCUMENT = "a recording".encodeToByteArray()

        fun song(fileName: String, vararg imageNames: String) = Song(
            fileName = fileName,
            title = fileName,
            artist = "",
            key = null,
            transpose = 0,
            tags = emptyList(),
            languages = emptyList(),
            coverArtUrl = null,
            hasChords = false,
            canUpdateFileName = false,
            lastModified = 0,
            size = 0,
            imageNames = imageNames.toSet(),
        )

        fun png(width: Int, height: Int): ByteArray {
            fun u32(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())
            return byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + u32(13) + "IHDR".encodeToByteArray() +
                u32(width) + u32(height) + byteArrayOf(8, 2, 0, 0, 0) + u32(0) + u32(0) + "IEND".encodeToByteArray() + u32(0)
        }
    }
}
