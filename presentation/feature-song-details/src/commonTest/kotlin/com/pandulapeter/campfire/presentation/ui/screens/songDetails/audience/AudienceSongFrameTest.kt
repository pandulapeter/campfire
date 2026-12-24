/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.audience.parts
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.buildSongLyrics
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whole song sent with the place it is at, where the audience reads it by the section or by the line. */
internal class AudienceSongFrameTest {

    private val songRenderer = testSongRenderer()
    private val frames = AudienceFrameSource(songRenderer)

    @Test
    fun `a line sung is the same words to the audience whichever of the two has the chords`() = everyWay { performerHasChords, mode ->
        listOf("First line", "Second line", "After a gap", "Sing along", "Third line").forEach { words ->
            assertEquals(words, frameAt(performerHasChords, mode, AudienceView.LINES) { it.placeOf(words) }.lineShown())
        }
    }

    @Test
    fun `only the place changes as the song goes on`() = everyWay { performerHasChords, mode ->
        val first = frameAt(performerHasChords, mode, AudienceView.LINES) { it.placeOf("First line") }
        val third = frameAt(performerHasChords, mode, AudienceView.LINES) { it.placeOf("Third line") }
        assertEquals(first.copy(place = null), third.copy(place = null))
    }

    @Test
    fun `with no line known the song is read by the section`() = everyWay { performerHasChords, mode ->
        val frame = frameAt(performerHasChords, mode, AudienceView.LINES) { it.placeOf("Sing along").copy(item = null) }
        assertEquals(AudienceView.SECTION, frame.view)
        assertNull(frame.place?.line)
        assertTrue(frame.partShown().flatMap { it.lines }.any { it.text == "Sing along" })
    }

    @Test
    fun `by the section no line is told of`() {
        val frame = frameAt(true, AudienceMode.LYRICS, AudienceView.SECTION) { it.placeOf("Second line") }
        assertEquals(AudienceView.SECTION, frame.view)
        assertNull(frame.place?.line)
    }

    @Test
    fun `with no place known it is the page the performer reads`() {
        val frame = frameAt(true, AudienceMode.LYRICS, AudienceView.SECTION) { null }
        assertEquals(AudienceView.PAGE, frame.view)
        assertNull(frame.place)
        assertEquals(listOf("First line", "Second line"), frame.sections.flatMap { section -> section.lines.map { it.text } })
    }

    @Test
    fun `the stanzas of one section are shown together and a solo with the words after it`() {
        val parts = frameAt(true, AudienceMode.LYRICS, AudienceView.SECTION) { it.placeOf("First line") }.let { frame ->
            frame.parts.map { part -> frame.sections.slice(part).flatMap { section -> listOfNotNull(section.heading) + section.lines.map { it.text } } }
        }
        assertEquals(
            listOf(listOf("Intro", "Verse", "First line", "Second line", "After a gap"), listOf("Chorus", "Sing along"), listOf("Solo", "Verse", "Third line", "Outro")),
            parts,
        )
    }

    @Test
    fun `through an intro and a solo the audience has the next words and at the end the last`() {
        listOf("Intro" to "First line", "Solo" to "Third line", "Outro" to "Third line").forEach { (header, words) ->
            val frame = frameAt(true, AudienceMode.LYRICS, AudienceView.LINES) { sections -> SongPlace(sections.indexOfFirst { (it as? RenderSection.Lines)?.header == header }, 0) }
            assertEquals(words, frame.lineShown())
        }
    }

    @Test
    fun `each section is picked by the one it is on the performer’s page`() = everyWay { performerHasChords, mode ->
        val sections = sectionsOf(performerHasChords)
        val made = make(performerHasChords, mode, AudienceView.SECTION) { it.placeOf("First line") }
        made.frame.sections.forEachIndexed { index, section ->
            val sung = section.lines.firstOrNull { it.kind == AudienceFrame.LineKind.LYRICS } ?: return@forEachIndexed
            assertEquals(sections.placeOf(sung.text).section, made.sources[index])
        }
    }

    private fun everyWay(check: (performerHasChords: Boolean, mode: AudienceMode) -> Unit) =
        listOf(true, false).forEach { performerHasChords -> AudienceMode.entries.forEach { mode -> check(performerHasChords, mode) } }

    private fun AudienceFrame.lineShown() = place?.let { sections[it.section].lines[it.line!!].text }

    private fun AudienceFrame.partShown() = sections.slice(parts.first { place!!.section in it })

    private fun List<RenderSection>.placeOf(words: String): SongPlace {
        val section = indexOfFirst { it is RenderSection.Lines && words in it.toString() }
        return SongPlace(section, (this[section] as RenderSection.Lines).sectionItems.indexOfFirst { words in it.toString() })
    }

    private fun frameAt(performerHasChords: Boolean, mode: AudienceMode, view: AudienceView, placeOf: (List<RenderSection>) -> SongPlace?) =
        make(performerHasChords, mode, view, placeOf).frame

    private fun make(performerHasChords: Boolean, mode: AudienceMode, view: AudienceView, placeOf: (List<RenderSection>) -> SongPlace?): SourcedAudienceFrame {
        val inputs = inputsOf(performerHasChords)
        val sections = sectionsOf(performerHasChords)
        val page = sections.placeOf("First line")
        return frames.frameOf(
            source = AudienceSource(
                title = "Song",
                artist = "",
                inputs = inputs,
                sections = sections,
                shown = listOf(ShownItems(page.section, page.item!!..sections.placeOf("Second line").item!!)),
                isRightToLeft = false,
                isFirstPage = false,
                view = view,
                song = sections.mapIndexed { index, section -> ShownItems(index, 0 until ((section as? RenderSection.Lines)?.itemCount ?: 1)) },
                place = placeOf(sections),
            ),
            mode = mode,
            look = AudienceLook(),
        )
    }

    private fun sectionsOf(performerHasChords: Boolean) = buildSongLyrics(songRenderer, inputsOf(performerHasChords), searchesShapes = false).sections

    private fun inputsOf(performerHasChords: Boolean) = SongLyricsInputs(
        text = SONG,
        transposition = 0,
        spelling = UserPreferences.ChordSpelling.Default,
        shouldShowChords = performerHasChords,
        labels = LABELS,
    )

    private companion object {
        val SONG = """
            {start_of_grid: Intro}
            | Am . | F |
            {end_of_grid}

            {start_of_verse}
            [Am]First line
            [Am]   [G]
            [F]Second line

            [F]After a gap
            [Am]   [G]
            {end_of_verse}

            {start_of_chorus}
            {comment: Loud}
            [C]Sing along
            {end_of_chorus}

            {start_of_verse: Solo}
            [C] [D]
            {end_of_verse}

            {start_of_verse}
            Third [G]line
            {end_of_verse}

            {start_of_verse: Outro}
            [E]  [E7]
            {end_of_verse}
        """.trimIndent()

        val LABELS = DefaultSectionLabels(
            chorus = "Chorus",
            verse = "Verse",
            bridge = "Bridge",
            tab = "Tab",
            grid = "Grid",
            intro = "Intro",
            preChorus = "Pre-chorus",
            solo = "Solo",
            outro = "Outro",
            abc = "ABC notation",
            lilyPond = "LilyPond",
            svg = "SVG",
        )
    }
}
