/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.search

import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.text.foldedForSorting
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeCapped
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongLyricsTest {

    /** What the titles are folded with, near enough: the case, the accents of the tests, and anything but letters and digits dropped. */
    private val normalize = { text: String -> text.lowercase().replace('é', 'e').replace('ü', 'u').filter { it.isLetterOrDigit() } }

    private fun lyrics(vararg lines: String) = SongLyrics.of(lines.toList(), normalize)

    private fun query(text: String) = LyricsQuery.of(text, normalize)

    @Test
    fun `a phrase is found from a word’s start and the last word may still be being typed`() {
        val lyrics = lyrics("There is a house in New Orleans")
        assertTrue(assertNotNull(lyrics.find(query("house in new orl"))).isPhrase)
        assertNull(lyrics.find(query("ouse in")))
    }

    @Test
    fun `the words of the query in one line in another order are found after a phrase`() {
        val lyrics = lyrics("They call the rising sun", "And it's been the ruin")
        val match = assertNotNull(lyrics.find(query("sun rising")))
        assertFalse(match.isPhrase)
        assertEquals("They call the rising sun", match.excerpt)
        assertNull(lyrics.find(query("sun ruin")))
    }

    @Test
    fun `a word before the last has to be whole`() {
        val lyrics = lyrics("the rising sun")
        assertNull(lyrics.find(query("ris sun")))
        assertNotNull(lyrics.find(query("sun ris")))
    }

    @Test
    fun `a phrase running on into the next line is found and shows both lines`() {
        val match = assertNotNull(lyrics("Hold me closer", "tiny dancer").find(query("closer tiny")))
        assertEquals("Hold me closer / tiny dancer", match.excerpt)
    }

    @Test
    fun `case - accents - and apostrophes are folded as in a title`() {
        assertNotNull(lyrics("Don’t stop me NOW").find(query("dont stop")))
        assertNotNull(lyrics("Café über alles").find(query("cafe uber")))
        assertNotNull(lyrics("cafe uber").find(query("Café Über")))
    }

    @Test
    fun `an apostrophe that is a letter to Unicode is no word of its own`() {
        val folding = { text: String -> foldedForSorting(text).filter { it.isLetterOrDigit() } }
        val line = "\u02BC \u02BC \u02BC Довга пісня про п\u02BCять старих кораблів у тихому морі"
        val match = assertNotNull(SongLyrics.of(listOf(line), folding).find(LyricsQuery.of("п'ять старих", folding)))
        assertEquals("…пісня про п\u02BCять старих кораблів у тихому морі", match.excerpt)
    }

    @Test
    fun `punctuation between words is a space`() {
        assertNotNull(lyrics("Yesterday, all my troubles").find(query("yesterday all")))
        assertNotNull(lyrics("Yesterday all my troubles").find(query("yesterday, all")))
    }

    @Test
    fun `right to left lyrics are found`() {
        val match = assertNotNull(lyrics("הבה נגילה ונשמחה").find(query("נגילה ונשמחה")))
        assertEquals("הבה נגילה ונשמחה", match.excerpt)
    }

    @Test
    fun `a word written right after chinese - japanese - or thai letters is found from its start`() {
        assertNotNull(lyrics("我想你baby").find(query("baby")))
        assertNotNull(lyrics("君とbaby I love you").find(query("baby")))
        assertNotNull(lyrics("愛してるbaby I need you").find(query("baby i")))
        assertNotNull(lyrics("ฉันรักเธอbaby").find(query("baby")))
        assertNull(lyrics("我想你baby").find(query("aby")))
    }

    @Test
    fun `a query of fewer than three letters searches no lyrics`() {
        assertFalse(query("ab").isLongEnough)
        assertFalse(query("a b").isLongEnough)
        assertTrue(query("abc").isLongEnough)
        assertTrue(query("--").phrase.isEmpty())
    }

    @Test
    fun `a match far into a long line is shown from a few words before it`() {
        val match = assertNotNull(lyrics("Once upon a time there was a very long line that ends in the words we look for").find(query("words we look")))
        assertTrue(match.excerpt.startsWith("…"))
        assertTrue(match.excerpt.endsWith("the words we look for"))
    }

    @Test
    fun `songs found by their lyrics alone come after every song found by its name - phrases first - ties in the list’s order`() {
        val songs = listOf(searchable("byLine"), searchable("byPhrase"), searchable("byTitle", title = "rising sun"), searchable("byPhrase2"))
        val lyrics = mapOf(
            "byLine.cho" to assertNotNull(lyrics("sun rising").find(query("rising sun"))),
            "byPhrase.cho" to assertNotNull(lyrics("rising sun").find(query("rising sun"))),
            "byPhrase2.cho" to assertNotNull(lyrics("the rising sun").find(query("rising sun"))),
            "byTitle.cho" to assertNotNull(lyrics("rising sun").find(query("rising sun"))),
        )

        assertEquals(listOf("byTitle", "byPhrase", "byPhrase2", "byLine"), rankSongs(songs, "risingsun", lyrics).map { it.title })
        assertEquals(setOf("byLine.cho", "byPhrase.cho", "byPhrase2.cho"), LyricsMatches(query("rising sun"), lyrics).withoutSongsFoundByName("risingsun", songs.associateBy { it.song.fileName }).keys)
    }

    @Test
    fun `the line shown for a match near a long song’s start takes no longer to read than in a short song`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        assertTakesTimeCapped(
            wholeSize = 16 * 4_096,
            inputOf = { size -> assertNotNull(lyrics("Hold me closer", "tiny dancer", *Array(size) { "count the headlights on the highway" }).find(query("closer tiny"))) },
            read = { match -> match.excerpt },
        )
    }

    @Test
    fun `a search through a long song takes time in proportion to it however common its words are`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        assertTakesTimeInProportion(
            wholeSize = 64 * 256,
            inputOf = { size -> lyrics(*Array(size) { if (it % 2 == 0) "love me tender" else "love me true" }) },
            read = { lyrics -> lyrics.find(query("tender true love")) },
        )
    }

    private fun searchable(name: String, title: String = name) = SearchableSong(
        song = Song(
            fileName = "$name.cho", title = name, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
            coverArtUrl = null, hasChords = false, canUpdateFileName = false, lastModified = 0L, size = 0L,
        ),
        title = title.replace(" ", ""),
        artist = "",
        tags = emptyList(),
    )
}
