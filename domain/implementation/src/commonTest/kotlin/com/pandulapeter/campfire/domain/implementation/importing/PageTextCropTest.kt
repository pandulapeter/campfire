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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.data.model.importing.StatedSong
import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import com.pandulapeter.campfire.pageSong.PageSong
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageTextCropTest {

    @Test
    fun `the lines the cropper leaves out are dropped and the blank lines between kept ones stay`() = runTest {
        val cropped = PageTextCrop.cropped(PAGE, null, FakePageCropper { songLines(2, 3, 5, 6) }, Logger { })

        assertEquals("G   D\nDown by the river\n\nC   G\nWe sang", cropped?.text)
        assertNull(cropped?.body)
    }

    @Test
    fun `a crop that cut the page names the lines it read`() = runTest {
        val cut = PageTextCrop.cropped(PAGE, null, FakePageCropper { songLines(2, 3, 5, 6, isCut = true) }, Logger { })
        val whole = PageTextCrop.cropped(PAGE, null, FakePageCropper { songLines(2, 3, 5, 6) }, Logger { })

        assertEquals(PageSong.MAX_LINES, cut!!.cutAfterLines)
        assertNull(whole!!.cutAfterLines)
    }

    @Test
    fun `a crop keeping every line is no crop`() = runTest {
        assertNull(PageTextCrop.cropped(PAGE, null, FakePageCropper { songLines(*PAGE.lines().indices.toList().toIntArray()) }, Logger { }))
    }

    @Test
    fun `no song and a failure both keep the whole text and the failure is logged`() = runTest {
        val logged = mutableListOf<String>()

        assertNull(PageTextCrop.cropped(PAGE, null, FakePageCropper { null }, Logger { logged += it }))
        assertNull(PageTextCrop.cropped(PAGE, null, FakePageCropper { PageSongLines(emptyList(), null, null, emptyList()) }, Logger { logged += it }))
        assertTrue(logged.none { "No weights" in it })
        assertNull(PageTextCrop.cropped(PAGE, null, FakePageCropper { error("No weights") }, Logger { logged += it }))
        assertEquals(1, logged.count { "No weights" in it })
    }

    @Test
    fun `a page’s marks reach the cropper line by line and the log counts the aligned ones`() = runTest {
        val logged = mutableListOf<String>()
        val marks = PAGE.split('\n').mapIndexed { index, line -> if (index == 1 || line.isBlank()) null else marks(isLink = index == 0) }
        val cropper = FakePageCropper { songLines(2, 3) }

        PageTextCrop.cropped(PAGE, marks, cropper, Logger { logged += it })

        assertEquals(marks.map { it?.isLink }, cropper.askedLines.single().map { it.marks?.isLink })
        assertEquals(PAGE.lines(), cropper.askedLines.single().map { it.text })
        assertTrue(logged.any { "structure marks for 9, 6 aligned" in it })
    }

    @Test
    fun `marks of other lines than the text’s are left out`() = runTest {
        val cropper = FakePageCropper { songLines(2, 3) }

        PageTextCrop.cropped(PAGE, List(PAGE.split('\n').size - 1) { marks(isLink = true) }, cropper, Logger { })

        assertTrue(cropper.askedLines.single().all { it.marks == null })
        assertEquals(9, cropper.askedLines.single().size)
    }

    @Test
    fun `a line parted at a soft break gives its marks to each printed part and starts one block`() = runTest {
        val cropper = FakePageCropper { songLines(2, 3) }
        val marks = listOf(marks(isLink = true), marks(isLink = false, isNewBlock = true), null, marks(isLink = true))

        PageTextCrop.cropped("Menu\r\nG   D\u2028\u0085Down by\rthe river\n\nComments", marks, cropper, Logger { })

        val lines = cropper.askedLines.single()
        assertEquals(listOf("Menu", "G   D", "", "Down by", "the river", "", "Comments"), lines.map { it.text })
        assertEquals(listOf(true, false, null, false, false, null, true), lines.map { it.marks?.isLink })
        assertEquals(listOf(false, true, null, false, false, null, false), lines.map { it.marks?.isNewBlock })
    }

    @Test
    fun `lines the cropper names that the text does not have are ignored`() = runTest {
        assertEquals("Down by the river", PageTextCrop.cropped(PAGE, null, FakePageCropper { songLines(3, 99, -1, titleLine = 42, headerLines = listOf(42)) }, Logger { })?.text)
    }

    @Test
    fun `a title line before the song leaves the body and titles the song`() = runTest {
        val cropped = PageTextCrop.cropped(HEADED_PAGE, null, FakePageCropper { songLines(2, 4, 5, 7, 8, titleLine = 1, headerLines = listOf(1)) }, Logger { })
        val converted = cropped?.let(PageTextCrop::converted)

        assertEquals(true, cropped?.text?.startsWith("Wonderwall Chords by Oasis\n"))
        assertEquals(false, cropped?.body?.contains("Wonderwall"))
        assertEquals("Wonderwall", converted?.title)
        assertEquals("Oasis", converted?.artist)
        val song = converted?.songs?.single().orEmpty()
        assertTrue("Wonderwall" !in song && "gonna be the day" in song && "Strumming" in song)
        assertNull(ChordProParser.parseMetadata(song).title)
    }

    @Test
    fun `an artist line before the song names the artist without its label`() = runTest {
        val page = HEADED_PAGE.replace("Wonderwall Chords by Oasis", "Wonderwall\nArtist: Oasis")
        val cropped = PageTextCrop.cropped(page, null, FakePageCropper { songLines(3, 5, 6, 8, 9, titleLine = 1, artistLine = 2, headerLines = listOf(1, 2)) }, Logger { })
        val converted = cropped?.let(PageTextCrop::converted)

        assertEquals("Wonderwall", converted?.title)
        assertEquals("Oasis", converted?.artist)
        assertTrue("Oasis" !in converted?.songs?.single().orEmpty())
    }

    @Test
    fun `a line before the song restating the header’s title and artist is left out of the song`() = runTest {
        val page = "Sign in\nWonderwall Chords by Oasis\nOasis - wonderwall\n\nEm7      G\nToday is gonna be the day"
        val converted = PageTextCrop.cropped(page, null, FakePageCropper { songLines(2, 4, 5, titleLine = 1, headerLines = listOf(1)) }, Logger { })
            ?.let(PageTextCrop::converted)

        assertEquals("Wonderwall", converted?.title)
        assertEquals("[Em7]Today is [G]gonna be the day\n", converted?.songs?.single())
    }

    @Test
    fun `a title line that does not head the song stays in it and titles nothing`() = runTest {
        val cropped = PageTextCrop.cropped(HEADED_PAGE, null, FakePageCropper { songLines(2, 4, 5, 7, 8, titleLine = 8) }, Logger { })

        assertNull(cropped?.body)
        assertNull(cropped?.title)
        assertTrue("throw it back to you" in cropped?.let(PageTextCrop::converted)?.songs?.single().orEmpty())
    }

    @Test
    fun `a title the converter reads from the page’s own lines wins over the title line’s`() = runTest {
        val page = "Sign in\nOasis - Wonderwall\n\nEm7      G\nToday is gonna be the day\n\nDsus4    A7sus4\nThat they're gonna throw it back to you\n\nComments"
        val converted = PageTextCrop.cropped(page, null, FakePageCropper { songLines(3, 4, 6, 7, titleLine = 1, headerLines = listOf(1)) }, Logger { })
            ?.let(PageTextCrop::converted)

        assertNull(converted?.title)
        assertEquals("Wonderwall", ChordProParser.parseMetadata(converted?.songs?.single().orEmpty()).title)
    }

    @Test
    fun `the cropper tells the title from the artist where the page names the artist first and labels neither`() = runTest {
        suspend fun convertedUnder(head: String) = PageTextCrop.cropped(
            text = "Sign in\n$head\n\nEm7      G\nLanterns swing along the hill\n\nComments",
            marks = null,
            cropper = FakePageCropper { songLines(4, 5, titleLine = 2, artistLine = 1, headerLines = listOf(1, 2)) },
            logger = Logger { },
        )?.let(PageTextCrop::converted)

        val bare = convertedUnder("The Kettles\nLantern Road at Night")
        val labelled = convertedUnder("Title: The Kettles\nArtist: Lantern Road at Night")

        assertEquals("Lantern Road at Night" to "The Kettles", bare?.title to bare?.artist)
        assertEquals("[Em7]Lanterns [G]swing along the hill\n", bare?.songs?.single())
        assertNull(labelled?.title)
        assertEquals("The Kettles", ChordProParser.parseMetadata(labelled?.songs?.single().orEmpty()).title)
    }

    @Test
    fun `a title and an artist the converter reads in the cropper’s order stay as it read them`() = runTest {
        suspend fun headerOf(head: String, titleLine: Int, artistLine: Int): Pair<String?, String?> {
            val lines = "Sign in\n$head\n\nEm7      G\nLanterns swing along the hill\n\nComments".lines()
            val crop = songLines(lines.size - 4, lines.size - 3, titleLine = titleLine, artistLine = artistLine, headerLines = listOf(titleLine, artistLine))
            val converted = PageTextCrop.cropped(lines.joinToString("\n"), null, FakePageCropper { crop }, Logger { })?.let(PageTextCrop::converted)
            assertNull(converted?.title)
            return ChordProParser.parseMetadata(converted?.songs?.single().orEmpty()).let { it.title to it.artist }
        }

        assertEquals("Lantern Road" to "John Kettle", headerOf("Lantern Road\nJohn Kettle (1779)", titleLine = 1, artistLine = 2))
        assertEquals("Lantern Road" to "Kettles", headerOf("Kettles - Lantern Road\n\nKettles", titleLine = 1, artistLine = 3))
    }

    @Test
    fun `an artist only the cropper finds is suggested beside the title both read and overrules nothing the converter read`() = runTest {
        suspend fun convertedUnder(head: String, headerLines: List<Int> = listOf(1, 3)): PageTextCrop.ConvertedPage? {
            val lines = "Sign in\n$head\n\n[Verse 1]\nEm7      G\nLanterns swing along the hill\n\nComments".lines()
            val crop = songLines(*(4..lines.size - 3).toList().toIntArray(), titleLine = 1, artistLine = 3, headerLines = headerLines)
            return PageTextCrop.cropped(lines.joinToString("\n"), null, FakePageCropper { crop }, Logger { })?.let(PageTextCrop::converted)
        }

        val apart = convertedUnder("Lantern Road\n\nThe Kettles")
        val named = convertedUnder("The Millers - Lantern Road\n\nThe Kettles")
        val repeated = convertedUnder("Lantern Road\n\nLantern Road")
        val sung = convertedUnder("Lantern Road\n\nCarry me over", headerLines = listOf(1))

        assertEquals("The Kettles", apart?.artist)
        val song = apart?.songs?.single().orEmpty()
        assertEquals("Lantern Road" to null, ChordProParser.parseMetadata(song).let { it.title to it.artist })
        assertTrue("Kettles" !in song && "swing along" in song, song)
        assertNull(named?.artist)
        assertTrue("artist: The Millers" in named?.songs?.single().orEmpty())
        assertNull(repeated?.artist)
        assertNull(sung?.artist)
        assertTrue("Carry me over" in sung?.songs?.single().orEmpty())
    }

    @Test
    fun `a strumming pattern beside the song gives it its tempo and leaves it`() = runTest {
        suspend fun songOf(page: String) = PageTextCrop.cropped(page, null, FakePageCropper { lines ->
            songLines(*lines.indices.filter { lines[it].isNotBlank() && lines[it] != "Menu" && lines[it].length > 1 }.toIntArray())
        }, Logger { })?.let(PageTextCrop::converted)?.songs?.single().orEmpty()
        val song = "Menu\nEm7      G\nLanterns swing along the hill\n"
        val beats = "1\n&\n2\n&\n3\n&\n4\n&"

        val drawn = songOf("$song\nWhole song 84 bpm\n$beats\n\nChorus 168 bpm\n1\n2\n3\n4")
        val named = songOf("${song.replace("Menu\n", "Menu\nTempo: 90\n")}\nVerse 84 bpm\n$beats")
        val listed = songOf("$song\nLantern Road 84 bpm\nThe Millers 90 bpm")

        assertEquals("84", ChordProParser.parseMetadata(drawn).tempo)
        assertTrue("bpm" !in drawn && "swing along" in drawn, drawn)
        assertEquals("90", ChordProParser.parseMetadata(named).tempo)
        assertNull(ChordProParser.parseMetadata(listed).tempo)
        assertTrue("Lantern Road 84 bpm" in listed, listed)
    }

    @Test
    fun `the page’s own title and its other lines settle the title and artist its heading runs together`() = runTest {
        suspend fun songOf(heading: String, pageTitle: String?) = PageTextCrop.cropped(
            "Dana Levi\n$heading\n\nEm7      G\nLanterns swing along the hill\n\nComments",
            null,
            FakePageCropper { songLines(3, 4, titleLine = 1, headerLines = listOf(1)) },
            Logger { },
            pageTitle = pageTitle,
        )?.let(PageTextCrop::converted)

        // The converter names no title here, so the header's is suggested, and it is settled either way.
        fun named(converted: PageTextCrop.ConvertedPage?) = ChordProParser.parseMetadata(converted?.songs?.single().orEmpty()).let {
            (it.title?.ifBlank { null } ?: converted?.title) to (it.artist?.ifBlank { null } ?: converted?.artist)
        }
        assertEquals("Lantern Hill" to "The Millers", named(songOf("LANTERN HILL THE MILLERS", "Lantern Hill - The Millers")))
        assertEquals("Lantern Hill" to "Dana Levi", named(songOf("Lantern Hill (Dana Levi)", null)))
        assertEquals("Lantern Hill" to null, named(songOf("Lantern Hill", "Lantern Hill - Songs")))

        val chordPro = PageTextCrop.cropped("Lantern HillEdit\n\n[Em7]Lanterns swing [G]along the hill\n\nMenu", null, FakePageCropper { songLines(2, titleLine = 0, headerLines = listOf(0)) }, Logger { }, isChordPro = true, pageTitle = "Songbook/ Lantern Hill – Example")
        assertEquals("Lantern Hill" to null, named(chordPro?.let(PageTextCrop::converted)))
    }

    @Test
    fun `a heading of an artist and a title joined by a colon is told apart by the page’s own title`() = runTest {
        suspend fun converted(pageTitle: String?) = PageTextCrop.cropped("Menu\nDana Levi: Lantern Hill\n\nEm7      G\nLanterns swing along the hill\n\nMenu", null, FakePageCropper { songLines(3, 4, titleLine = 1, headerLines = listOf(1)) }, Logger { }, pageTitle = pageTitle)
            ?.let(PageTextCrop::converted)

        val split = converted("Dana Levi: Lantern Hill chords - Example")
        assertEquals("{title: Lantern Hill}\n\n[Em7]Lanterns [G]swing along the hill" to "Dana Levi", split?.let { it.songs.single().trimEnd() to it.artist })
        assertEquals("Dana Levi: Lantern Hill", ChordProParser.parseMetadata(converted(null)?.songs?.single().orEmpty()).title)
    }

    @Test
    fun `a page no line of which heads the song is named by its own title where the lines over the song say the same`() = runTest {
        suspend fun converted(pageTitle: String?) = PageTextCrop.cropped("Menu\nDana Levi\nLantern Hill\nby night\n\nEm7      G\nLanterns swing on Lantern Hill\n\nMenu", null, FakePageCropper { songLines(1, 2, 3, 5, 6) }, Logger { }, pageTitle = pageTitle)
            ?.let(PageTextCrop::converted)

        assertEquals("Lantern Hill" to "Dana Levi", converted("Dana Levi - Lantern Hill - Songbook")?.let { it.title to it.artist })
        assertEquals(null to null, converted("Songbook: Lantern Hill")?.let { it.title to it.artist })
    }

    @Test
    fun `the lines set apart over the song that the page’s own title names title it where none was read as well`() = runTest {
        val page = "Menu\nRiverlight\nDana Levi\nHarbour lights\n\nEm7      G\nLanterns swing along the hill\n\nMenu"
        val sizes = mapOf(1 to 1.8f, 2 to 1.2f, 3 to 0.8f)
        val marks = page.lines().mapIndexed { index, line ->
            if (line.isBlank()) null else PageLineMarks(size = sizes[index] ?: 1f, isBold = false, isItalic = false, isMonospace = false, isHeading = false, isLink = false, isNewBlock = true, isLandmark = false)
        }

        suspend fun converted(pageTitle: String, titleLine: Int?) = PageTextCrop.cropped(page, marks, FakePageCropper { songLines(5, 6, titleLine = titleLine, headerLines = listOfNotNull(titleLine)) }, Logger { }, pageTitle = pageTitle)
            ?.let(PageTextCrop::converted)

        fun named(converted: PageTextCrop.ConvertedPage?) = ChordProParser.parseMetadata(converted?.songs?.single().orEmpty()).let {
            (it.title?.ifBlank { null } ?: converted?.title) to (it.artist?.ifBlank { null } ?: converted?.artist)
        }

        listOf(null, 3).forEach { titleLine ->
            val headed = converted("Riverlight - Dana Levi | Songbook", titleLine)
            assertEquals("Riverlight" to "Dana Levi", named(headed))
            assertEquals("[Em7]Lanterns [G]swing along the hill", headed?.songs?.single()?.lines()?.filterNot { it.startsWith('{') }?.joinToString("\n")?.trim())
        }
        // The page's own title names the line read as the song's title, or none of its lines.
        assertEquals("Harbour lights" to null, named(converted("Harbour lights - Songbook", titleLine = 3)))
        assertEquals("Harbour lights" to null, named(converted("Songbook", titleLine = 3)))
    }

    @Test
    fun `a line the page’s own title names keeps its colon as that title says nothing more of it`() = runTest {
        val page = "Menu\nLantern song: Riverlight\n\nEm7      G\nLanterns swing along the hill\n\nMenu"
        val marks = page.lines().map { line ->
            if (line.isBlank()) null else PageLineMarks(size = 1f, isBold = false, isItalic = false, isMonospace = false, isHeading = "song:" in line, isLink = false, isNewBlock = true, isLandmark = false)
        }
        val converted = PageTextCrop.cropped(page, marks, FakePageCropper { songLines(3, 4) }, Logger { }, pageTitle = "Lantern song: Riverlight (Dana Levi)")?.let(PageTextCrop::converted)

        assertEquals("Lantern song: Riverlight" to null, converted?.let { it.title to it.artist })
    }

    @Test
    fun `the lines the model takes for details are read as the song’s header or kept as a comment`() = runTest {
        val page = "Menu\nLantern Hill\nOriginal key\n\nG major\nFrom the album Shorelines\n\nEm7      G\nLanterns swing along the hill\n\nMenu"
        val converted = PageTextCrop.cropped(page, null, FakePageCropper { songLines(1, 2, 4, 5, 7, 8, titleLine = 1, detailLines = setOf(2, 4, 5)) }, Logger { })?.let(PageTextCrop::converted)
        val song = converted?.songs?.single().orEmpty()

        assertEquals("G", ChordProParser.parseMetadata(song).key)
        assertTrue("{comment: From the album Shorelines}" in song && "Original" !in song && "swing along" in song, song)
    }

    @Test
    fun `a page naming its artist reads who wrote the song as its composer and lyricist`() = runTest {
        val page = "Menu\nLantern Hill\nThe Millers\n\nWriter(s): Dana Levi Lyrics powered by example.com\n\nEm7      G\nLanterns swing along the hill\n\nMenu"
        val converted = PageTextCrop.cropped(page, null, FakePageCropper { songLines(4, 6, 7, titleLine = 1, artistLine = 2, headerLines = listOf(1, 2), detailLines = setOf(4)) }, Logger { })
            ?.let(PageTextCrop::converted)
        val metadata = ChordProParser.parseMetadata(converted?.songs?.single().orEmpty())

        assertEquals("The Millers", metadata.artist?.ifBlank { null } ?: converted?.artist)
        assertTrue("{composer: Dana Levi}" in converted?.songs?.single().orEmpty(), converted.toString())

        val labelled = PageTextCrop.cropped("Lantern Hill\nAutor: Levi Dana\n\nEm7      G\nLanterns swing along the hill\n\nMenu", null, FakePageCropper { songLines(3, 4, titleLine = 0, artistLine = 1, headerLines = listOf(0, 1), detailLines = setOf(1)) }, Logger { })
            ?.let(PageTextCrop::converted)
        assertEquals("Levi Dana", ChordProParser.parseMetadata(labelled?.songs?.single().orEmpty()).artist?.ifBlank { null } ?: labelled?.artist)
        assertFalse("{composer" in labelled?.songs?.single().orEmpty(), labelled.toString())

        val both = PageTextCrop.cropped("Lantern Hill\nLevi Dana\nWords and music: Levi Dana\n\nEm7      G\nLanterns swing along the hill\n\nMenu", null, FakePageCropper { songLines(2, 4, 5, titleLine = 0, artistLine = 1, headerLines = listOf(0, 1), detailLines = setOf(2)) }, Logger { })
            ?.let(PageTextCrop::converted)
        assertTrue("{composer: Levi Dana}" in both?.songs?.single().orEmpty(), both.toString())
    }

    @Test
    fun `a labelled performer is the artist whatever else the heading or a credit names`() = runTest {
        // The label is one the converter does not know, so only the crop tells whose name it holds.
        suspend fun songOf(heading: String) = PageTextCrop.cropped("$heading\nCantado con: The Millers\nAutor: Dana Levi\n\nEm7      G\nLanterns swing along the hill\n\nMenu", null, FakePageCropper { songLines(2, 4, 5, titleLine = 0, artistLine = 1, headerLines = listOf(0, 1), detailLines = setOf(2)) }, Logger { })
        for (heading in listOf("Lantern Hill", "Lantern Hill Chords - Shorelines (2012)")) {
            val converted = songOf(heading)?.let(PageTextCrop::converted)
            val song = converted?.songs?.single().orEmpty()
            assertEquals("The Millers", ChordProParser.parseMetadata(song).artist?.ifBlank { null } ?: converted?.artist, song)
            assertTrue("{composer: Dana Levi}" in song, song)
        }

        val glued = PageTextCrop.cropped("Lantern Hill Chords by The Millers\nThe Millers\t\tParole,Musique:D Levi\n\nEm7      G\nLanterns swing along the hill\n\nMenu", null, FakePageCropper { songLines(3, 4, titleLine = 0, artistLine = 1, headerLines = listOf(0, 1)) }, Logger { })
        assertEquals("The Millers", glued?.artist)
    }

    @Test
    fun `a shelf of songs the model takes for the artist is left out of the song`() = runTest {
        val converted = PageTextCrop.cropped("Lantern Hill Chords\nChristmas Carols\n\nEm7      G\nLanterns swing along the hill\n\nMenu", null, FakePageCropper { songLines(3, 4, titleLine = 0, artistLine = 1, headerLines = listOf(0, 1)) }, Logger { })
            ?.let(PageTextCrop::converted)

        assertEquals(false, converted?.songs?.single()?.contains("Carols"))
    }

    @Test
    fun `a page read in another encoding is named and sung in its own letters while the model reads it as it came`() = runTest {
        val page = "Menu\nLâ€™Ã©tÃ© Chords by RenÃ©e Levi\n\nEm7      G\nDes lanternes Ã©teintes sur la colline\n\nMenu"
        val cropper = FakePageCropper { songLines(3, 4, titleLine = 1, headerLines = listOf(1)) }
        val converted = PageTextCrop.cropped(page, null, cropper, Logger { })?.let(PageTextCrop::converted)

        val metadata = ChordProParser.parseMetadata(converted?.songs?.single().orEmpty())
        assertEquals("L’été" to "Renée Levi", (metadata.title?.ifBlank { null } ?: converted?.title) to (metadata.artist?.ifBlank { null } ?: converted?.artist))
        assertTrue("éteintes" in converted?.songs?.single().orEmpty(), converted.toString())
        assertEquals(page.lines(), cropper.askedLines.single().map { it.text })
    }

    @Test
    fun `the details around a song whose chords are spoken out in its lyric are read`() = runTest {
        val page = "Menu\nCapo: 2\n\nG\nC\n(G major)\nLanterns on the \n(C major)\nhill\n\nG\n(G major)\nSwing along\n\nTuning: E A D G B E\nKey: E minor\n\nMenu"
        val song = PageTextCrop.cropped(page, null, FakePageCropper { songLines(1, 3, 4, 5, 6, 7, 8, 10, 11, 12, 14, 15, detailLines = setOf(1, 14, 15)) }, Logger { })
            ?.let(PageTextCrop::converted)?.songs?.single().orEmpty()
        val metadata = ChordProParser.parseMetadata(song)

        assertEquals("Em" to 2, metadata.key to metadata.capo)
        assertTrue("Tuning" !in song && "minor" !in song && "[C]hill" in song, song)
    }

    @Test
    fun `a key set over its mode under the title is read and leaves the title and the artist as they are`() = runTest {
        val page = "Menu\nLantern Hill\n\nDana Levi\n\nA\nminor\n90\nBPM\n\nAm      G\nSwing the lanterns low\nF       C\nGo out with the tide\n\nMenu"
        val cropper = FakePageCropper { songLines(5, 6, 7, 8, 10, 11, 12, 13, titleLine = 1, artistLine = 3, headerLines = listOf(1, 3), detailLines = setOf(5, 6, 7, 8)) }
        val converted = PageTextCrop.cropped(page, null, cropper, Logger { })?.let(PageTextCrop::converted)
        val song = converted?.songs?.single().orEmpty()
        val metadata = ChordProParser.parseMetadata(song)

        assertEquals("Lantern Hill" to "Dana Levi", (metadata.title?.ifBlank { null } ?: converted?.title) to (metadata.artist?.ifBlank { null } ?: converted?.artist))
        assertEquals("Am", metadata.key)
        assertTrue("minor" !in song && "[Am]Swing" in song, song)
    }

    @Test
    fun `a B is flat where the page the song was cut from lists an H beside it`() = runTest {
        suspend fun songOf(scale: String) = PageTextCrop.cropped("Menu\nTranspose\n$scale\n\nC        G\nLanterns swing along\nB        C\nNobody is at home\n\nMenu", null, FakePageCropper { songLines(4, 5, 6, 7) }, Logger { })
            ?.let(PageTextCrop::converted)?.songs?.single().orEmpty()

        val german = songOf("C C# D D# E F F# G G# A B H C")
        assertTrue("[Bb]Nobody" in german && "[B]" !in german, german)
        assertTrue("[B]Nobody" in songOf("C C# D D# E F F# G G# A A# B C"))
    }

    @Test
    fun `a song is read from the side its page marks its rows with and from its letters’ own without marks`() = runTest {
        suspend fun songOf(pair: String, isRightToLeft: Boolean?): String {
            val text = "Menu\nSign in\n\n$pair\n\nComments"
            val marks = text.split('\n').mapIndexed { index, line -> if (line.isBlank()) null else marks(isLink = false, isRightToLeft = if (index in 3..4) isRightToLeft else isRightToLeft?.not()) }
            return PageTextCrop.cropped(text, marks, FakePageCropper { songLines(3, 4) }, Logger { })?.let(PageTextCrop::converted)?.songs?.single().orEmpty()
        }
        val hebrew = "  Dm             Am\nהנה מה טוב ומה נעים"
        val english = "  C          G\nLanterns swing along"

        assertTrue("[Am]הנה מה טוב ומה [Dm]נעים" in songOf(hebrew, isRightToLeft = false))
        assertTrue("הנ[Am]ה מה טוב ומה נע[Dm]ים" in songOf(hebrew, isRightToLeft = true))
        assertEquals(songOf(hebrew, isRightToLeft = true), songOf(hebrew, isRightToLeft = null))
        assertTrue("Lanter[C]ns swing al[G]ong" in songOf(english, isRightToLeft = true))
        assertEquals(songOf(english, isRightToLeft = false), songOf(english, isRightToLeft = null))
    }

    @Test
    fun `the cropped lines keep the blank lines between kept ones and leave the heading out of the body`() {
        val cropped = PageTextCrop.croppedLines(HEADED_PAGE.lines(), songLines(2, 4, 5, 7, 8, titleLine = 1, headerLines = listOf(1)))

        assertEquals(PageTextCrop.CroppedLines(withHeader = (1..8).toList(), body = (2..8).toList(), heading = setOf(1)), cropped)
    }

    @Test
    fun `the song a page states names it where the heading holds more or no artist was read`() = runTest {
        suspend fun converted(heading: String, vararg stated: StatedSong) = PageTextCrop.cropped(
            text = "Menu\n$heading\n\nEm7      G\nLanterns swing along the hill\n\nMenu",
            marks = null,
            cropper = FakePageCropper { songLines(3, 4, titleLine = 1, headerLines = listOf(1)) },
            logger = Logger { },
            pageTitle = "$heading | Songbook",
            statedSongs = stated.toList(),
        )?.let(PageTextCrop::converted)!!
        // As the import names the song: by its own header, else by what the page suggests.
        fun PageTextCrop.ConvertedPage.names() = ChordProParser.parseMetadata(songs.single()).let { (it.title ?: title) to (it.artist ?: artist) }
        val other = StatedSong("Lantern Road", "The Invented Band")
        val named = converted("Pieśń Lantern Hill", other, StatedSong("Lantern Hill", "Dana Levi"))

        assertEquals("Lantern Hill" to "Dana Levi", named.names())
        assertEquals("[Em7]Lanterns [G]swing along the hill", named.songs.single().trim())
        assertEquals("Lantern Hill" to "Dana Levi", converted("Lantern Hill", StatedSong("LANTERN HILL", "Dana Levi")).names())
        // Another song's name is not the page's.
        assertEquals("Lantern Hill" to null, converted("Lantern Hill", other).names())
        // The artist printed beside the right title stays.
        assertEquals("Lantern Hill" to "Dána Levi", converted("Lantern Hill Chords by Dána Levi", StatedSong("Lantern Hill", "A Writer")).names())
    }

    @Test
    fun `a page that states only a song it links to keeps the names read from its heading`() = runTest {
        val converted = PageTextCrop.cropped(
            text = "Menu\nLantern Hill Chords by Dana Levi\n\nEm7      G\nLanterns swing along the hill\n\nMenu",
            marks = null,
            cropper = FakePageCropper { songLines(3, 4, titleLine = 1, headerLines = listOf(1)) },
            logger = Logger { },
            pageTitle = "Lantern Hill Chords by Dana Levi | Songbook",
            statedSongs = listOf(StatedSong("Hill", "The Invented Band")),
        )?.let(PageTextCrop::converted)!!
        val metadata = ChordProParser.parseMetadata(converted.songs.single())
        assertEquals("Lantern Hill" to "Dana Levi", (metadata.title ?: converted.title) to (metadata.artist ?: converted.artist))
    }

    @Test
    fun `a heading only the converter read is no lyric of a song the page states`() = runTest {
        val converted = PageTextCrop.cropped(
            text = "Menu\nPieśń Lantern Hill\n\nEm7      G\nLanterns swing along the hill\n\nMenu",
            marks = null,
            cropper = FakePageCropper { songLines(1, 3, 4) },
            logger = Logger { },
            pageTitle = "Pieśń Lantern Hill | Songbook",
            statedSongs = listOf(StatedSong("Lantern Hill", "Dana Levi")),
        )?.let(PageTextCrop::converted)!!
        val song = converted.songs.single()
        val metadata = ChordProParser.parseMetadata(song)
        assertEquals("Lantern Hill" to "Dana Levi", (metadata.title ?: converted.title) to (metadata.artist ?: converted.artist))
        assertEquals("[Em7]Lanterns [G]swing along the hill", song.lines().filterNot { it.startsWith("{") || it.isBlank() }.joinToString("\n"))
    }

    @Test
    fun `two names read the wrong way round are turned by the title a page states without an artist`() = runTest {
        val converted = PageTextCrop.cropped(
            text = "Menu\nLantern Hill - Dana Levi\n\nEm7      G\nLanterns swing along the hill\n\nMenu",
            marks = null,
            cropper = FakePageCropper { songLines(1, 3, 4) },
            logger = Logger { },
            pageTitle = "Lantern Hill - Dana Levi | Songbook",
            statedSongs = listOf(StatedSong("Lantern Hill", null)),
        )?.let(PageTextCrop::converted)!!
        val metadata = ChordProParser.parseMetadata(converted.songs.single())
        assertEquals("Lantern Hill" to "Dana Levi", (metadata.title ?: converted.title) to (metadata.artist ?: converted.artist))
    }

    private fun marks(isLink: Boolean, isNewBlock: Boolean = false, isRightToLeft: Boolean? = null) = PageLineMarks(
        size = 1f,
        isBold = false,
        isItalic = false,
        isMonospace = false,
        isHeading = false,
        isLink = isLink,
        isNewBlock = isNewBlock,
        isLandmark = false,
        isRightToLeft = isRightToLeft,
    )

    private companion object {
        const val PAGE = "Menu\nSign in\nG   D\nDown by the river\n\nC   G\nWe sang\n\nComments"
        const val HEADED_PAGE = "Sign in\nWonderwall Chords by Oasis\nStrumming: down down up\n\nEm7      G\nToday is gonna be the day\n\n" +
            "Dsus4    A7sus4\nThat they're gonna throw it back to you\n\nComments"
    }
}
