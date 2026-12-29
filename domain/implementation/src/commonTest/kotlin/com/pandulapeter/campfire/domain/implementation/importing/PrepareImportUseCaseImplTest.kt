/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.data.formats.zip.WrappedArchiveException
import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException
import com.pandulapeter.campfire.domain.implementation.FakeArchiveRepository
import com.pandulapeter.campfire.domain.implementation.FakeStyleRepository
import com.pandulapeter.campfire.domain.implementation.FakeImageRepository
import com.pandulapeter.campfire.domain.implementation.FakeStaging
import com.pandulapeter.campfire.domain.implementation.archiveLimitException
import com.pandulapeter.campfire.domain.implementation.wrappedArchiveException
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.pageSong.PageSong
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.data.model.importing.StagingRefusedException
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.namesOf
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.repository.api.ArchiveRepository
import com.pandulapeter.campfire.data.repository.api.DocumentRepository
import com.pandulapeter.campfire.domain.api.importing.PageCropper
import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Which files of a batch the preparation leaves out, and under which heading the import report names them: a file
 * that is left out must never take the rest of the batch with it.
 */
class PrepareImportUseCaseImplTest {

    @Test
    fun `a hidden file picked next to a song is skipped`() = runTest {
        val plan = prepare()(listOf(ImportedFile("._song.cho", byteArrayOf(0, 5, 22, 7)), song("song.cho")))

        assertEquals(listOf("._song.cho"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertEquals(listOf("song.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `a file of random bytes under a song’s name is skipped and the rest is still planned`() = runTest {
        val plan = prepare()(listOf(ImportedFile("garbage.cho", Random(7).nextBytes(200_000)), song("song.cho")))

        assertEquals(listOf("garbage.cho"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertEquals(listOf("song.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `the zero bytes an old tool padded a song with are no part of it`() = runTest {
        val padding = ByteArray(2_048)
        val texts = listOf("{title: A}\n[G]La la\n", "{title: B}\n{start_of_chorus}\n[G]La la\n{end_of_chorus}")

        val plan = prepare()(texts.mapIndexed { index, text -> ImportedFile("$index.cho", text.encodeToByteArray() + padding) })

        assertEquals(prepare()(texts.mapIndexed { index, text -> ImportedFile("$index.cho", text.encodeToByteArray()) }).songs.map { it.text }, plan.songs.map { it.text })
    }

    @Test
    fun `a picture named on the last line of a song padded with zero bytes is found beside it`() = runTest {
        val text = "{title: A}\n[G]La la\n{image: src=cover.png}"
        val picture = ImportedFile("cover.png", byteArrayOf(1, 2, 3))

        val plan = prepare()(listOf(ImportedFile("a.cho", text.encodeToByteArray() + ByteArray(64)), picture))
        val unpadded = prepare()(listOf(ImportedFile("a.cho", text.encodeToByteArray()), picture))

        assertEquals(1, unpadded.songs.single().images.size)
        assertEquals(unpadded.songs.single().images.map { it.source }, plan.songs.single().images.map { it.source })
    }

    @Test
    fun `a style beside a song is planned as a style and never as a song`() = runTest {
        val style = "{x_campfire_start_of_style: label=\"Folk strum\" time=\"4/4\"}\n{x_campfire_track: kick: x . . . x . x .}\n"

        val plan = prepare()(listOf(song("song.cho"), ImportedFile("styles/folk_strum.style", style.encodeToByteArray())))

        assertEquals(listOf("song.cho"), plan.songs.map { it.sourceFileName })
        assertEquals(listOf("styles/folk_strum.style"), plan.styles.map { it.sourceFileName })
        assertEquals(emptyList(), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
    }

    @Test
    fun `a file that fits its own limit but not what the batch left is oversized`() = runTest {
        val first = ImportedFile("first.pdf", ByteArray(ImportLimits.MAX_DOCUMENT_FILE_SIZE.toInt()))
        val second = ImportedFile("second.pdf", ByteArray((ImportLimits.MAX_IMPORT_SIZE - ImportLimits.MAX_DOCUMENT_FILE_SIZE + 1).toInt()))

        val plan = prepare()(listOf(first, second))

        assertEquals(listOf("second.pdf"), plan.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
        assertEquals(listOf("first.pdf"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_DOCUMENT))
    }

    @Test
    fun `an archive that cannot be opened is reported as one and the rest is still planned`() = runTest {
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> throw IllegalStateException("Not a zip archive.") }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("broken.zip", byteArrayOf(1))), song("song.cho")))

        assertEquals(listOf("broken.zip"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNOPENED_ARCHIVE))
        assertTrue(plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED).isEmpty())
        assertEquals(listOf("song.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `a file that could not be read is reported as that whatever its kind and the rest is still planned`() = runTest {
        val names = listOf("song.cho", "chart.pdf", "photo.jpg", "songs.zip", "riverlight")
        val unread = names.map { ImportedFile.unread(it, ImportedFile.UnreadReason.COULD_NOT_READ) }

        val plan = prepare()(unread + song("other.cho"))

        assertEquals(names, plan.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_FILE))
        assertEquals(names.size, plan.skippedFiles.size)
        assertEquals(listOf("other.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `an archive nested in another that cannot be opened is reported as one by its own name`() = runTest {
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> listOf(song("song.cho"), ImportedFile.unread("inner.zip", ImportedFile.UnreadReason.UNOPENED_ARCHIVE)) }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("outer.zip", byteArrayOf(1)))))

        assertEquals(listOf("inner.zip"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNOPENED_ARCHIVE))
        assertTrue(plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED).isEmpty())
        assertEquals(listOf("song.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `an archive inside an archive left unread for its size is reported as too large`() = runTest {
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> listOf(song("song.cho"), ImportedFile.unread("inner.zip", ImportedFile.UnreadReason.TOO_LARGE)) }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("outer.zip", byteArrayOf(1)))))

        assertEquals(listOf(SkippedFile("inner.zip", SkippedFile.Reason.OVERSIZED)), plan.skippedFiles)
    }

    @Test
    fun `a file of another app’s left unread for its size is reported as too large wherever it came from`() = runTest {
        val staging = FakeStaging()
        val score = ImportedFile.unread("score.musicxml", ImportedFile.UnreadReason.TOO_LARGE)
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> listOf(song("song.cho"), score) }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("scores.zip", byteArrayOf(1))), score))

        assertEquals(List(2) { SkippedFile("score.musicxml", SkippedFile.Reason.OVERSIZED) }, plan.skippedFiles)
    }

    @Test
    fun `a picked file that held nothing at all is named as skipped`() = runTest {
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging, songsIn = { file -> if (file.name == "songs.json") emptyList() else null }) { _, _ -> emptyList() }

        val plan = prepare(archive = archive)(
            listOf(staging.received(ImportedFile("empty.zip", byteArrayOf(1))), ImportedFile("songs.json", "[]".encodeToByteArray()), song("song.cho")),
        )

        assertEquals(listOf("empty.zip", "songs.json").map { SkippedFile(it, SkippedFile.Reason.UNSUPPORTED) }, plan.skippedFiles)
        assertEquals(listOf("song.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `a document read but for some pages imports the rest and names those pages`() = runTest {
        val song = ChordSheet.ofPlainText(SHEET).pages.single()
        val unread = ChordSheet.Page(emptyList(), isUnread = true)

        val plan = prepare(extract = { ChordSheet(pages = listOf(song, unread, unread, song, unread)) })(listOf(ImportedFile("book.pdf", byteArrayOf(1))))

        assertTrue(plan.songs.isNotEmpty())
        assertEquals(listOf(SkippedFile("book.pdf#page=2-3,5", SkippedFile.Reason.UNREADABLE_FILE)), plan.skippedFiles)
    }

    @Test
    fun `a text too long to convert and a song of too many marks to read are reported as too large`() = runTest {
        val sheet = "G\na\n".repeat(200_000).encodeToByteArray()
        val song = ("{title: Song}\n" + "[G]a".repeat(1_100_000)).encodeToByteArray()

        val plan = prepare()(listOf(ImportedFile("sheet.txt", sheet), ImportedFile("song.cho", song)))

        assertTrue(plan.songs.isEmpty())
        assertEquals(SkippedFile.all(listOf("sheet.txt", "song.cho"), SkippedFile.Reason.OVERSIZED), plan.skippedFiles)
    }

    @Test
    fun `an archive holding more entries than an import reads is reported as too large and not as one that cannot be opened`() = runTest {
        val staging = FakeStaging()
        val limit = archiveLimitException()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> throw limit }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("huge.zip", byteArrayOf(1)))))

        assertEquals(listOf("huge.zip"), plan.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
        assertTrue(plan.skippedFiles.namesOf(SkippedFile.Reason.UNOPENED_ARCHIVE).isEmpty())
    }

    @Test
    fun `an archive refused for space ends the whole preparation rather than being skipped`() = runTest {
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> throw StagingRefusedException.NoSpace(neededBytes = 2_000_000_000) }

        val failure = assertFailsWith<StagingRefusedException.NoSpace> {
            prepare(archive = archive)(listOf(staging.received(ImportedFile("library.zip", byteArrayOf(1))), song("song.cho")))
        }

        assertEquals(2_000_000_000, failure.neededBytes)
    }

    @Test
    fun `an archive past 4 GB that its tool wrapped around ends the whole preparation rather than being skipped`() = runTest {
        val staging = FakeStaging()
        val wrapped = wrappedArchiveException()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> throw wrapped }

        val failure = assertFailsWith<WrappedArchiveException> {
            prepare(archive = archive)(listOf(staging.received(ImportedFile("library.zip", byteArrayOf(1))), song("song.cho")))
        }

        assertSame(wrapped, failure)
    }

    @Test
    fun `a staged archive is unpacked from the staging and never read as the bytes the file carries`() = runTest {
        val staging = FakeStaging()
        val unpacked = mutableListOf<List<Byte>>()
        val archive = FakeArchiveRepository(staging = staging) { bytes, _ -> listOf(song("one.cho")).also { unpacked += bytes.toList() } }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("backup.zip", byteArrayOf(7, 8)))))

        assertEquals(listOf(listOf<Byte>(7, 8)), unpacked)
        assertEquals(listOf("one.cho"), plan.songs.map { it.sourceFileName })
        assertEquals(listOf("backup.zip"), plan.sourceNames)
    }

    @Test
    fun `a setlist that does not parse is skipped and the rest is still planned`() = runTest {
        val files = listOf("gig", "broken").map { ImportedFile("$it.setlist.json", it.encodeToByteArray()) }

        val plan = prepare(
            parseSetlist = { document -> if (document == "broken") null else ParsedSetlist(testSetlist(fileName = "$document.setlist.json"), isDated = true) },
        )(files)

        assertEquals(listOf("broken.setlist.json"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertEquals(listOf("gig.setlist.json"), plan.setlists.map { it.sourceFileName })
    }

    @Test
    fun `a setlist a newer version wrote is skipped for that and the rest is still planned`() = runTest {
        val files = listOf("gig", "newer").map { ImportedFile("$it.setlist.json", it.encodeToByteArray()) } + song("one.cho")

        val plan = prepare(
            parseSetlist = { document ->
                if (document == "newer") throw NewerSetlistException()
                ParsedSetlist(testSetlist(fileName = "$document.setlist.json"), isDated = true)
            },
        )(files)

        assertEquals(listOf(SkippedFile("newer.setlist.json", SkippedFile.Reason.NEWER_VERSION)), plan.skippedFiles)
        assertEquals(listOf("gig.setlist.json"), plan.setlists.map { it.sourceFileName })
        assertEquals(listOf("one.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `a song that formatting grows past the limit of a song is oversized`() = runTest(timeout = 10.minutes) {
        // Formatting puts a blank line between sections, which makes each of these one byte longer: the file is within
        // the limit as it arrives, and over it as it would be written.
        // Formatting eight megabytes takes an unoptimized iOS test binary past runTest's default minute, a harness limit.
        val sections = "{sov}\nx\n{eov}\n".repeat(580_000)
        val text = "{title: Long}\n$sections"
        assertTrue(text.length < ImportLimits.MAX_TEXT_FILE_SIZE)

        val plan = prepare()(listOf(ImportedFile("long.cho", text.encodeToByteArray())))

        assertEquals(listOf("long.cho"), plan.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `every song carries the title and artist of its header and the plan the names of the picked files`() = runTest {
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ ->
            listOf(
                ImportedFile("one.cho", "{title: One}\n{artist: Band}\n".encodeToByteArray()),
                ImportedFile("two.cho", "{title: Two}\n{subtitle: Live}\n".encodeToByteArray()),
            )
        }

        val plan = prepare(archive = archive)(
            listOf(staging.received(ImportedFile("backup.zip", byteArrayOf(1))), ImportedFile("Untitled.cho", "[C]la la\n".encodeToByteArray())),
        )

        assertEquals(listOf("backup.zip", "Untitled.cho"), plan.sourceNames)
        assertEquals(
            listOf(Triple("one.cho", "One", "Band"), Triple("two.cho", "Two (Live)", ""), Triple("Untitled.cho", "Untitled", "")),
            plan.songs.map { Triple(it.sourceFileName, it.title, it.artist) },
        )
    }

    @Test
    fun `a text of unknown name with song structure is planned as a converted song`() = runTest {
        val plan = prepare()(listOf(ImportedFile("riverlight.songsheet", SHEET.encodeToByteArray(), isPlainTextByContent = true)))

        assertEquals(listOf("riverlight.songsheet"), plan.songs.map { it.sourceFileName })
        assertEquals("riverlight", plan.songs.single().title)
        assertTrue(plan.songs.single().text.contains("[G]Down"), plan.songs.single().text)
        assertEquals(emptyList(), plan.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
    }

    @Test
    fun `a README under an unknown name is reported skipped not imported as prose`() = runTest {
        val readme = "# Campfire\nSee [C](https://example.com) for the details.\n- A\n- B\n"

        val plan = prepare()(listOf(ImportedFile("README.md", readme.encodeToByteArray(), isPlainTextByContent = true)))

        assertEquals(listOf("README.md"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `a bytes-only archive of a licence text is reported as one file`() = runTest {
        val staging = FakeStaging()
        val licence = "Permission is hereby granted, free of charge, to any person obtaining a copy.\n"
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> listOf(ImportedFile("LICENSE.txt", licence.encodeToByteArray())) }

        val plan = prepare(archive = archive)(listOf(staging.received(ImportedFile("book.epub", byteArrayOf(0x50, 0x4B, 3, 4, 0)))))

        assertEquals(listOf("book.epub"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `an unknown name with a dot in it keeps its whole name as the title`() = runTest {
        val plan = prepare()(listOf(ImportedFile("Mr. Brightside", SHEET.encodeToByteArray(), isPlainTextByContent = true)))

        assertEquals("Mr. Brightside", plan.songs.single().title)
    }

    @Test
    fun `a loose document of songs is planned as its songs - each with the document’s origin`() = runTest {
        val archive = FakeArchiveRepository(songsIn = { file -> if (file.name == "songs.json") listOf(song("One.cho"), song("Two.cho")) else null })

        val plan = prepare(archive = archive)(listOf(song("first.cho"), ImportedFile("songs.json", "[]".encodeToByteArray())))

        assertEquals(listOf("first.cho", "One.cho", "Two.cho"), plan.songs.map { it.sourceFileName })
        assertEquals(listOf(null, 1, 1), plan.songs.map { it.origin })
    }

    @Test
    fun `a loose OnSong file is planned as the song its document holds not skipped`() = runTest {
        val archive = FakeArchiveRepository(songsIn = { file -> if (file.name == "Riverlight.onsong") listOf(song("Riverlight.cho")) else null })

        val plan = prepare(archive = archive)(listOf(ImportedFile("Riverlight.onsong", "Riverlight\n\nG D\nLa".encodeToByteArray())))

        assertEquals(listOf("Riverlight.cho"), plan.songs.map { it.sourceFileName })
        assertEquals(emptyList(), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
    }

    @Test
    fun `a pasted ABC tune is one converted song with a chord grid and the tune kept`() = runTest {
        val tune = "X:1\nT:Lantern Reel\nC:Campfire Players\nK:G\n\"G\"GABc \"D\"dedB|\"C\"cBAG|"

        val song = prepare()(listOf(ImportedFile("Pasted.txt", tune.encodeToByteArray()))).songs.single()

        assertTrue(song.isConverted)
        assertEquals("Lantern Reel", ChordProParser.parseMetadata(song.text).title)
        val lines = ChordProParser.parse(song.text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
        assertEquals(listOf("G", "D", "C"), lines.filterIsInstance<ChordProLine.Grid>().flatMap { it.tokens }.filterIsInstance<GridToken.Chord>().map { it.name })
        assertTrue(lines.any { it is ChordProLine.Verbatim && it.text == "X:1" })
    }

    @Test
    fun `two pasted ABC tunes are two songs`() = runTest {
        val tunes = "X:1\nT:Lantern Reel\nK:G\nGABc|\n\nX:2\nT:Meadow Jig\nK:D\nDEF|"

        val songs = prepare()(listOf(ImportedFile("Pasted.txt", tunes.encodeToByteArray()))).songs

        assertEquals(listOf("Lantern Reel", "Meadow Jig"), songs.map { ChordProParser.parseMetadata(it.text).title })
    }

    @Test
    fun `an ABC tune on a page is its song and the whole page can be had back`() = runTest {
        val text = "Home\n\nX:1\nT:Mill Reel\nM:6/8\nK:G\nGAB c2d|]\nShare\nHome | About"
        val song = prepare()(listOf(page(text).copy(pageMarks = List(text.lines().size) { null }))).songs.single()

        val metadata = ChordProParser.parseMetadata(song.text)
        assertEquals("Mill Reel", metadata.title)
        assertEquals("G", metadata.key)
        assertTrue("GAB c2d|]\n{end_of_abc}" in song.text && "Home" !in song.text && "Share" !in song.text, song.text)
        assertTrue(song.wholePageText != null)
    }

    @Test
    fun `a pasted text keeps the words typed under its ABC tune`() = runTest {
        val song = prepare()(listOf(page("Mill Reel\n\nX:1\nT:Mill Reel\nK:G\nGAB c2d|]\n\nDown by the river light"))).songs.single()

        assertTrue("Down by the river light" in song.text, song.text)
    }

    @Test
    fun `a page with a song and an ABC tune keeps its song and ChordPro its block`() = runTest {
        val tune = "X:1\nT:Mill Reel\nK:G\nGAB c2d|]"
        suspend fun read(text: String) = prepare()(listOf(page(text).copy(pageMarks = List(text.lines().size) { null }))).songs.single().text

        assertTrue("river light" in read("$SHEET\n$tune"))
        assertTrue("river light" in read("$tune\n$SHEET"))
        val written = read("{title: Mill Reel}\n\n{start_of_abc}\n$tune\n{end_of_abc}\n\nDown by the river")
        assertTrue("{start_of_abc}\n$tune\n{end_of_abc}" in written && "Down by the river" in written, written)
    }

    @Test
    fun `pasted ChordPro holding an ABC block stays the ChordPro it is`() = runTest {
        val text = "{title: Lantern Reel}\n\n{start_of_verse}\n[G]Down by the [D]river\n{end_of_verse}\n\n{start_of_abc}\nX:1\nT:Lantern Reel\nK:G\nGABc|\n{end_of_abc}\n"

        val song = prepare()(listOf(ImportedFile("Pasted.txt", text.encodeToByteArray()))).songs.single()

        val sections = ChordProParser.parse(song.text).blocks.filterIsInstance<ChordProBlock.Section>()
        assertEquals(1, sections.count { section -> section.lines.any { it is ChordProLine.Verbatim } })
        assertTrue(sections.none { section -> section.lines.any { it is ChordProLine.Grid } })
        assertTrue("[G]Down by the [D]river" in song.text)
    }

    @Test
    fun `the songs of a songbook keep the strokes drawn on their lines`() = runTest {
        fun strokes(word: String) = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" to=\"3\" span=\"90\" path=\"0 0 90 5\"}\n$word"
        val text = "{title: One}\n${strokes("Down by the river")}\n{new_song}\n{title: Two}\n\n{start_of_chorus}\n${strokes("[G]Sing")}\n{end_of_chorus}\n"

        val songs = prepare()(listOf(ImportedFile("Songbook.cho", text.encodeToByteArray()))).songs

        assertEquals(2, songs.size)
        assertTrue(strokes("Down by the river") in songs[0].text)
        assertTrue(strokes("[G]Sing") in songs[1].text)
    }

    @Test
    fun `a song an archive’s setlist plays twice from two files arrives as two`() = runTest {
        val staging = FakeStaging()
        val encore = song("Encore.cho")
        val files = listOf(encore, ImportedFile("Encore_2.cho", encore.bytes), ImportedFile("gig.setlist.json", "{}".encodeToByteArray()))
        val plan = prepare(
            archive = FakeArchiveRepository(staging = staging) { _, _ -> files },
            parseSetlist = { ParsedSetlist(testSetlist(fileName = "gig.setlist.json", entries = listOf("Encore.cho", "Encore_2.cho")), isDated = true) },
        )(listOf(staging.received(ImportedFile("gig.zip", byteArrayOf(1)))))

        assertEquals(listOf(null, null), plan.songs.map { it.repeatedEntryIndex })
        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.NEW), plan.songs.map { it.status })
    }

    @Test
    fun `an archive’s setlist finds its songs in another Unicode form and under the names they get`() = runTest {
        // Escaped, so that no editor or formatter folds the two forms into one.
        val composed = "\u043c\u0456\u0439"
        val decomposed = "\u043c\u0456\u0438\u0306"
        listOf(composed to decomposed, decomposed to composed).forEach { (onFile, inSetlist) ->
            val staging = FakeStaging()
            val song = ImportedFile("$onFile.cho", "{title: Song}\n".encodeToByteArray())
            val files = listOf(song, ImportedFile("${onFile}_2.cho", song.bytes), ImportedFile("gig.setlist.json", "{}".encodeToByteArray()))
            val plan = prepare(
                archive = FakeArchiveRepository(staging = staging) { _, _ -> files },
                parseSetlist = { ParsedSetlist(testSetlist(fileName = "gig.setlist.json", entries = listOf("$inSetlist.cho", "${inSetlist}_2.cho")), isDated = true) },
            )(listOf(staging.received(ImportedFile("gig.zip", byteArrayOf(1)))))

            assertEquals(listOf(null, null), plan.songs.map { it.repeatedEntryIndex })
            val names = ImportPlanner.plannedSongFileNames(plan.songs)
            val written = with(ImportPlanner) { plan.setlists.single().let { it.setlist.withSongFileNames(names.forOrigin(it.origin)) } }
            assertEquals(listOf("Song.cho", "Song_2.cho"), written.entries.map { it.songFileName })
        }
    }

    @Test
    fun `an unchanged setlist that spells a song unlike its file is no question`() = runTest {
        // Escaped, so that no editor or formatter folds the two forms into one.
        listOf("m\u00f3j" to "mo\u0301j", "mo\u0301j" to "m\u00f3j", "song" to "Song").forEach { (onFile, inSetlist) ->
            val staging = FakeStaging()
            val setlist = testSetlist(fileName = "gig.setlist.json", entries = listOf("$inSetlist.cho"))
            val plan = prepare(
                archive = FakeArchiveRepository(staging = staging) { _, _ -> listOf(song("$onFile.cho"), ImportedFile("gig.setlist.json", "{}".encodeToByteArray())) },
                parseSetlist = { ParsedSetlist(setlist, isDated = true) },
                librarySetlists = listOf(setlist),
            )(listOf(staging.received(ImportedFile("gig.zip", byteArrayOf(1)))))

            assertEquals(ImportPlan.Status.IDENTICAL, plan.setlists.single().status)
        }
    }

    @Test
    fun `a setlist is still read as one`() = runTest {
        val plan = prepare(parseSetlist = { ParsedSetlist(testSetlist(fileName = "gig.setlist.json"), isDated = true) })(
            listOf(ImportedFile("gig.setlist.json", "{}".encodeToByteArray())),
        )

        assertEquals(listOf("gig.setlist.json"), plan.setlists.map { it.sourceFileName })
    }

    @Test
    fun `a page’s clutter is left out of its song and the whole page is kept for the editor`() = runTest {
        val plan = prepare(pageCropper = FakePageCropper { songLines(3, 4, 6, 7) })(listOf(page(PAGE)))

        val song = plan.songs.single()
        assertTrue("river light" in song.text && "morning" in song.text)
        assertTrue("Sign in" !in song.text && "Great song" !in song.text)
        assertTrue(song.wholePageText.orEmpty().let { "Great song" in it && "river light" in it })
    }

    @Test
    fun `a crop leaving out only the title the converter reads converts the page whole`() = runTest {
        val plan = prepare(pageCropper = FakePageCropper { songLines(2, 3, 4, 5) })(listOf(page("Dropped Song\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric")))

        val song = plan.songs.single()
        assertEquals("Dropped Song", song.title)
        assertNull(song.wholePageText)
        assertNull(song.cutAfterLines)
    }

    @Test
    fun `a title and its artist head a clean paste whichever of the two the crop leaves out or mistakes`() = runTest {
        val crops = listOf(
            songLines(3, 4, 5, 6),
            songLines(3, 4, 5, 6, titleLine = 0, headerLines = listOf(0)),
            songLines(3, 4, 5, 6, titleLine = 1, headerLines = listOf(1), clutterChances = listOf(0.55f, 0.02f)),
            songLines(3, 4, 5, 6, artistLine = 1, headerLines = listOf(1)),
        )
        for (crop in crops) {
            val song = prepare(pageCropper = FakePageCropper { crop })(listOf(page("Lantern Road\nKitchen Table Band\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric"))).songs.single()

            assertEquals("Lantern Road" to "Kitchen Table Band", song.title to song.artist, "$crop")
            assertNull(song.wholePageText, "$crop")
        }
    }

    @Test
    fun `the whole page offered beside a crop has the title and the artist it opens with`() = runTest {
        val text = "Lantern Road\nKitchen Table Band\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric\n\nComments (12)"

        val song = prepare(pageCropper = FakePageCropper { songLines(3, 4, 5, 6) })(listOf(page(text))).songs.single()

        val whole = ChordProParser.parseMetadata(song.wholePageText.orEmpty())
        assertEquals("Lantern Road" to "Kitchen Table Band", whole.title to whole.artist)
    }

    @Test
    fun `two menu lines over a song are not its title and its artist`() = runTest {
        val song = prepare(pageCropper = FakePageCropper { songLines(3, 4, 5, 6, clutterChances = listOf(0.99f, 0.9f)) })(
            listOf(page("Sign in\nMy Account\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric")),
        ).songs.single()

        assertTrue("Sign in" !in song.text && "My Account" !in song.text, song.text)
    }

    @Test
    fun `the artist left out under the title is read whatever else of the page is left out`() = runTest {
        suspend fun songOf(above: String, under: String, clutterChance: Float): ImportPlan.SongEntry {
            val lines = "${above}Quiet Harbour\n$under\n\nAm          F\nBoats are sleeping in the bay\n\nRelated songs\nPrivacy policy  Terms of use".lines()
            val title = lines.indexOf("Quiet Harbour")
            val chances = lines.indices.map { if (it == title + 1) clutterChance else if (it < title || it > title + 4) 0.99f else 0f }
            val crop = songLines(title, title + 3, title + 4, clutterChances = chances)
            return prepare(pageCropper = FakePageCropper { crop })(listOf(page(lines.joinToString("\n")))).songs.single()
        }

        for (above in listOf("", "Home\n", "Home\n\n")) {
            val song = songOf(above, under = "The Wandering Lantern Orchestra", clutterChance = 0.5f)
            assertEquals("Quiet Harbour" to "The Wandering Lantern Orchestra", song.title to song.artist)
            assertTrue("Home" !in song.text && "Related" !in song.text && "Privacy" !in song.text, song.text)
        }
        for (song in listOf(songOf("", under = "Print Song", clutterChance = 0.9f), songOf("", under = "Carry me over the water", clutterChance = 0.5f))) {
            assertEquals("Quiet Harbour" to "", song.title to song.artist)
        }
    }

    @Test
    fun `a menu line over the title does not make the title the artist`() = runTest {
        val crop = songLines(3, 4, 5, 6, titleLine = 1, headerLines = listOf(1), clutterChances = listOf(0.9f, 0.05f))
        val song = prepare(pageCropper = FakePageCropper { crop })(listOf(page("Home\nLantern Road\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric"))).songs.single()

        assertEquals("Lantern Road" to "", song.title to song.artist)
        assertTrue("Home" !in song.text, song.text)
    }

    @Test
    fun `a menu row over a song without a title does not title it`() = runTest {
        suspend fun songUnder(head: String, clutterLines: Set<Int>) = prepare(pageCropper = FakePageCropper { songLines(2, 3, 4, 5, clutterLines = clutterLines) })(
            listOf(page("$head\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric")),
        ).songs.single()

        val certain = songUnder("Home Songs Artists Search", clutterLines = setOf(0))
        val barred = songUnder("Home | Chords | Tabs", clutterLines = emptySet())

        assertTrue("Artists" !in certain.title && "Artists" !in certain.text, certain.text)
        assertTrue("Chords" !in barred.title && "Tabs" !in barred.text, barred.text)
        assertTrue("Artists" in certain.wholePageText.orEmpty())
    }

    @Test
    fun `every song of a page cut at the cap says so`() = runTest {
        val cut = prepare(pageCropper = FakePageCropper { songLines(3, 4, 6, 7, isCut = true) })(listOf(page(PAGE)))
        val whole = prepare(pageCropper = FakePageCropper { songLines(3, 4, 6, 7) })(listOf(page(PAGE)))

        assertTrue(cut.songs.isNotEmpty())
        assertTrue(cut.songs.all { it.cutAfterLines == PageSong.MAX_LINES })
        assertTrue(whole.songs.all { it.cutAfterLines == null })
    }

    @Test
    fun `a song written from a score says how many of its parts were left out`() = runTest {
        val archive = FakeArchiveRepository(songsIn = { listOf(song("Chorale.cho").copy(leftOutPartCount = 8)) })
        val plan = prepare(archive = archive)(listOf(ImportedFile("Chorale.musicxml", byteArrayOf(1))))

        assertEquals(8, plan.songs.single().leftOutPartCount)
    }

    @Test
    fun `clutter over a song that names its own title is still cropped`() = runTest {
        val text = "Ultimate Guitar\n\nWonderwall\nOasis\n[Intro]\nEm7  G\nToday is gonna be"
        val plan = prepare(pageCropper = FakePageCropper { songLines(2, 3, 4, 5, 6) })(listOf(page(text)))

        val song = plan.songs.single()
        assertEquals("Wonderwall", song.title)
        assertTrue(song.wholePageText.orEmpty().let { "Ultimate Guitar" in it })
    }

    @Test
    fun `a crop leaving out more than the header stands`() = runTest {
        val plan = prepare(pageCropper = FakePageCropper { songLines(2, 3, 4, 5) })(
            listOf(page("Dropped Song\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric\n\nComments (12)")),
        )

        assertTrue(plan.songs.single().wholePageText.orEmpty().let { "Comments (12)" in it })
    }

    @Test
    fun `a page read with structure marks is cropped with them`() = runTest {
        val marks = PAGE.split('\n').map { line ->
            PageLineMarks(size = 1f, isBold = false, isItalic = false, isMonospace = false, isHeading = false, isLink = line == "Sign in", isNewBlock = false, isLandmark = false)
        }
        val cropper = FakePageCropper { songLines(3, 4, 6, 7) }

        prepare(pageCropper = cropper)(listOf(page(PAGE).copy(pageMarks = marks)))

        assertEquals(marks.map { it.isLink }, cropper.askedLines.single().map { it.marks?.isLink })
    }

    @Test
    fun `a page’s title line before its song leaves the song and is suggested as its title and artist`() = runTest {
        val page = "Sign in\nRiverlight Chords by The Invented Band\nStrumming: down down up\n\n" + PAGE.substringAfter("Sign in\n\n")
        val plan = prepare(pageCropper = FakePageCropper { songLines(2, 4, 5, 7, 8, titleLine = 1, headerLines = listOf(1)) })(listOf(page(page)))

        val song = plan.songs.single()
        assertEquals("Riverlight", song.pageTitle)
        assertEquals("The Invented Band", song.pageArtist)
        assertTrue("Riverlight" !in song.text && "river light" in song.text)
        assertTrue(song.wholePageText.orEmpty().let { "Riverlight" in it && "Great song" in it })
    }

    @Test
    fun `a page’s song with no title line is suggested nothing`() = runTest {
        assertEquals(null, prepare(pageCropper = FakePageCropper { songLines(3, 4, 6, 7) })(listOf(page(PAGE))).songs.single().pageTitle)
    }

    @Test
    fun `a page the cropper finds no song in is converted whole`() = runTest {
        val plan = prepare(pageCropper = FakePageCropper { null })(listOf(page(PAGE)))

        assertTrue("Great song" in plan.songs.single().text)
        assertEquals(null, plan.songs.single().wholePageText)
    }

    @Test
    fun `a page is converted whole when the cropper fails`() = runTest {
        val plan = prepare(pageCropper = FakePageCropper { error("No weights") })(listOf(page(PAGE)))

        assertTrue("Great song" in plan.songs.single().text)
        assertEquals(null, plan.songs.single().wholePageText)
    }

    @Test
    fun `a text file with its chords in brackets is named by the plain lines on top of it`() = runTest {
        val song = prepare()(listOf(ImportedFile("scan 12.txt", "Riverlight\nThe Invented Band\nKey: G\n\n[G]Down by the [D]river".encodeToByteArray()))).songs.single()

        assertEquals("Riverlight" to "The Invented Band", song.title to song.artist)
        assertTrue(song.text.startsWith("{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n"), song.text)
    }

    @Test
    fun `a text file is never cropped`() = runTest {
        val cropper = FakePageCropper { songLines(3, 4, 6, 7) }

        val plan = prepare(pageCropper = cropper)(listOf(ImportedFile("page.txt", PAGE.encodeToByteArray())))

        assertTrue(cropper.asked.isEmpty())
        assertTrue("Great song" in plan.songs.single().text)
    }

    @Test
    fun `a converted file that names no title keeps its file’s name as one - a page and a ChordPro file do not`() = runTest {
        val untitled = "[Verse]\n$SHEET"

        val converted = prepare()(listOf(ImportedFile("Lantern Road.txt", untitled.encodeToByteArray()))).songs.single()
        assertEquals("Lantern Road", converted.title)
        assertTrue(converted.text.startsWith("{title: Lantern Road}\n"), converted.text)

        assertTrue("{title" !in prepare()(listOf(page(untitled))).songs.single().text)
        assertTrue("{title" !in prepare()(listOf(ImportedFile("Lantern Road.cho", "[G]Down by the [D]river\n".encodeToByteArray()))).songs.single().text)
    }

    @Test
    fun `pasted ChordPro is never cropped`() = runTest {
        val cropper = FakePageCropper { songLines(0) }

        val plan = prepare(pageCropper = cropper)(listOf(page("{title: River}\n[G]Down by the [D]river light\n[C]We sang until morning\n")))

        assertTrue(cropper.asked.isEmpty())
        assertTrue("morning" in plan.songs.single().text)
    }

    @Test
    fun `a page the app read by its address is cropped around a song written in ChordPro`() = runTest {
        suspend fun songOf(text: String, crop: PageSongLines) =
            prepare(pageCropper = FakePageCropper { crop })(listOf(page(text).copy(pageMarks = List(text.split('\n').size) { null }))).songs.single()

        // The chorus’s start is right over the song, and the model took the line between its verses for the page’s.
        val song = songOf(
            text = "Home | Chords\nRiverlight Chords by The Invented Band\nSign in\n{start_of_chorus}\n[G]Down by the [D]river light\n(softly)\n[C]We sang until morning\n{end_of_chorus}\nGreat song!",
            crop = songLines(1, 4, 6, titleLine = 1, headerLines = listOf(1)),
        )
        assertEquals("{start_of_chorus}\n[G]Down by the [D]river light\n(softly)\n[C]We sang until morning\n{end_of_chorus}", song.text.trim())
        assertEquals("Riverlight" to "The Invented Band", song.pageTitle to song.pageArtist)
        assertTrue("Great song!" in song.wholePageText.orEmpty())
        // Chords set apart from the words are no ChordPro once the one glued to a word is cut off, and are kept all the same.
        val spaced = songOf("[G]Menu\nVerse 1\n[G] Down by the river\nlight\n[C] We sang\nuntil morning\nall of us\nGreat song!", songLines(1, 2, 3, 4, 5, 6))
        assertTrue("[G] Down by the river\nlight\n[C] We sang" in spaced.text, spaced.text)
        // The song’s own directives stay, a blank line between them and its lines too.
        val declared = songOf("Home | Chords\n{title: Riverlight}\n{capo: 2}\n\n[G]Down by the [D]river light\n[C]We sang until morning\nGreat song!", songLines(4, 5))
        assertEquals("{title: Riverlight}\n{capo: 2}\n\n[G]Down by the [D]river light\n[C]We sang until morning", declared.text.trim())
        // A header in plain lines is still read as the song’s.
        val headed = songOf("Home | Chords\nRiverlight\nKey: G\n\n[G]Down by the [D]river light\nGreat song!", songLines(1, 2, 4))
        assertEquals("{title: Riverlight}\n{key: G}\n\n[G]Down by the [D]river light", headed.text.trim())
    }

    @Test
    fun `a page’s labels tabs and chord rows are read beside its chords in brackets and a pasted file’s are left`() = runTest {
        val text = "Riverlight\nCapo: 2\n\nVerse 1:\n[G]Down by the [D]river light\n[C]We sang ['] until morning [Am,]\n\nChorus:\nG        D\nRiver of light\n" +
            "\nSolo:\ne|--3--5--|\nB|--3--7--|\nG|--0--7--|"
        val read = prepare()(listOf(page(text).copy(pageMarks = List(text.split('\n').size) { null }))).songs.single().text

        assertTrue("{start_of_verse: Verse 1}\n[G]Down by the [D]river light\n[C]We sang ['] until morning [Am,]\n{end_of_verse}" in read, read)
        assertTrue("[G]River of [D]light" in read && "{start_of_tab" in read, read)
        val pasted = prepare()(listOf(page(text))).songs.single().text
        assertTrue("Chorus:\nG        D\nRiver of light" in pasted, pasted)
    }

    @Test
    fun `a page’s chorus headed alone among verses with chords in brackets ends before the next verse`() = runTest {
        val text = "Riverlight\n\n[G]Down by the [D]mill\nI [C]sang\n\nChorus\n[G]River of [D]light\n\n[G]Up on the [D]hill\nI [C]rang"
        val read = prepare()(listOf(page(text).copy(pageMarks = List(text.split('\n').size) { null }))).songs.single().text

        assertTrue("{start_of_chorus: Chorus}\n[G]River of [D]light\n{end_of_chorus}" in read, read)
    }

    @Test
    fun `a soft line break in a text file’s plain header takes no other file of the batch with it`() = runTest {
        val plan = prepare()(listOf(ImportedFile("scan.txt", "Riverlight\nKey: G\u2028Capo: 2\n\n[G]Down by the [D]river".encodeToByteArray()), song("other.cho")))

        assertEquals(listOf("scan.txt", "other.cho"), plan.songs.map { it.sourceFileName })
        assertTrue("{title: Riverlight}\n{key: G}\n{capo: 2}" in plan.songs.first().text, plan.songs.first().text)
        assertTrue(plan.skippedFiles.isEmpty())
    }

    @Test
    fun `a file whose reading fails is reported as unreadable and the rest is still planned`() = runTest {
        val plan = prepare(extract = { error("Broken") })(listOf(song("one.cho"), ImportedFile("broken.pdf", byteArrayOf(1))))

        assertEquals(listOf(SkippedFile("broken.pdf", SkippedFile.Reason.UNREADABLE_FILE)), plan.skippedFiles)
        assertEquals(listOf("one.cho"), plan.songs.map { it.sourceFileName })
    }

    @Test
    fun `a songbook is converted without waiting for the page model which its songs are not cropped by`() = runTest {
        fun line(text: String, size: Double) = ChordSheet.Line(listOf(ChordSheet.Span(text = text, start = 0.0, end = text.length * size / 2, size = size, isMonospace = true)))
        val titles = listOf("Alder", "Birch", "Cedar", "Dogwood", "Elm", "Fir")
        val book = ChordSheet(
            titles.map { title ->
                val lines = listOf("G         D", "Down by the $title light", "C         G", "We sang until morning")
                ChordSheet.Page(listOf(line(title, size = 20.0)) + lines.map { line(it, size = 10.0) })
            },
        )
        val cropper = FakePageCropper()

        assertEquals(titles, prepare(pageCropper = cropper, extract = { book })(listOf(ImportedFile("book.pdf", byteArrayOf(1)))).songs.map { it.title })
        assertTrue(cropper.askedDocuments.isEmpty())
        prepare(pageCropper = cropper, extract = { ChordSheet(book.pages.take(1)) })(listOf(ImportedFile("song.pdf", byteArrayOf(1))))
        assertEquals(1, cropper.askedDocuments.size)
    }

    @Test
    fun `a file that a full device or a cancellation stops from being read ends the preparation`() = runTest {
        assertFailsWith<OutOfSpaceException> { prepare(extract = { throw OutOfSpaceException() })(listOf(ImportedFile("chart.pdf", byteArrayOf(1)))) }
        assertFailsWith<CancellationException> { prepare(extract = { throw CancellationException("Left") })(listOf(ImportedFile("chart.pdf", byteArrayOf(1)))) }
    }

    private fun page(text: String) = ImportedFile("page.txt", text.encodeToByteArray(), isPageText = true)

    private fun song(name: String) = ImportedFile(name, "{title: ${name.substringBeforeLast('.')}}\n".encodeToByteArray())

    private companion object {
        const val PAGE = "Home | Chords | Tabs\nSign in\n\nG         D\nDown by the river light\n\nC         G\nWe sang until morning\n\n" +
            "Comments (12)\nGreat song!\n"
        const val SHEET = "G         D\nDown by the river light\nC         G\nWe sang until morning\n"
    }

    /** An import into an empty library, which leaves what the preparation left out the only thing two plans differ by. */
    private fun prepare(
        archive: ArchiveRepository = FakeArchiveRepository(),
        parseSetlist: (String) -> ParsedSetlist? = { null },
        librarySetlists: List<Setlist> = emptyList(),
        pageCropper: PageCropper = FakePageCropper(),
        extract: () -> ChordSheet? = { null },
    ) = PrepareImportUseCaseImpl(
        archiveRepository = archive,
        songRepository = object : SongRepositoryStub() {
            override suspend fun loadSongsIfNeeded() = emptyList<Song>()
            override fun importFileName(fallbackTitle: String, text: String) = "${ChordProParser.parseMetadata(text).title ?: fallbackTitle}.cho"
        },
        songContentRepository = object : SongContentRepositoryStub() {
            override suspend fun loadSongContent(fileName: String, useCache: Boolean): SongContent? = null
        },
        setlistRepository = object : SetlistRepositoryStub() {
            override suspend fun loadSetlistsIfNeeded() = librarySetlists
            override suspend fun parseSetlist(document: String) = parseSetlist.invoke(document)
        },
        styleRepository = FakeStyleRepository(),
        documentRepository = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile): ChordSheet? = extract()
        },
        imageRepository = FakeImageRepository(),
        pictureLinks = incomingPictureLinks(),
        pageCropper = pageCropper,
        logger = Logger.Standard,
    )
}
