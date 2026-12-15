/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PrintChordChangeLinesTest {
    private val labels = PrintLabels("Key", "Transposition", "Capo", "Tempo", "120 BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"))
    private fun measure(text: String, style: PrintStyle) = text.count { it != '​' } * style.size * 0.6f
    private val settings = PrintSettings(showMetadata = false, showKey = false, showTempo = false, showChordDiagrams = false, showScales = false)

    private suspend fun pageOf(text: String, settings: PrintSettings) = layoutPrintDocument(
        PrintSource("A song", songs = listOf(PrintSong("song.cho", "A song", null, song = ChordProParser.parse(text)))),
        settings,
        labels,
        ::measure,
    ).pages.single()

    @Test
    fun `each chord over words prints a gray line from the top of its capitals down through them`() = runTest {
        val page = pageOf("{sov}\n[Am]There is a [C]house\n{eov}", settings.copy(showChordChangeLines = true))
        val chords = page.texts.filter { it.text == "Am" || it.text == "C" }
        val words = page.texts.single { it.text.startsWith("There") }
        assertEquals(2, page.rules.size)
        page.rules.sortedBy { it.x }.zip(chords.sortedBy { it.x }).forEach { (rule, chord) ->
            assertEquals(chord.x, rule.x + rule.width, 0.01f)
            assertTrue(rule.y > chord.y && rule.y < chord.y + chord.style.size * 0.4f)
            assertTrue(rule.gray > 0)
            assertTrue(rule.y + rule.height > words.y + words.style.size)
        }
    }

    @Test
    fun `no line prints unticked nor for an annotation or a row of chords alone`() = runTest {
        assertTrue(pageOf("{sov}\n[Am]There is a [C]house\n{eov}", settings).rules.isEmpty())
        assertTrue(pageOf("{sov}\n[*Slowly]There is a house\n[G] [C] x4\n{eov}", settings.copy(showChordChangeLines = true)).rules.isEmpty())
    }
}
