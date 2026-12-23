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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_lyrics
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.audience_view_lines
import com.pandulapeter.campfire.presentation.resources.audience_view_page
import com.pandulapeter.campfire.presentation.resources.audience_view_section
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_section_collapse
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.StringResource
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The song shown to the audience by the section and by the line: moved on by what plays, by steps, and on the preview. */
@OptIn(ExperimentalTestApi::class)
internal class AudienceViewTest {

    @Test
    fun `a part picked on the preview moves the audience alone until the performer turns the page`() = listOf(TestWindow.PHONE, TestWindow.DESKTOP).forEach { window ->
        runAppTest(window = window, libraryFiles = SONG_FILES) {
            openSong()
            present()
            onNode(preview()).assertDoesNotExist()
            choose(Res.string.audience_view_section)
            waitUntil { audienceController.frame.value?.view == AudienceView.SECTION && shownPart() == lineOf(1, 1) }
            waitForIdle()
            onNode(part(lineOf(1, 1)) and isSelected()).assertExists()
            val line = topOfFirstVerse()
            tap(part(lineOf(2, 1)))
            waitUntil { shownPart() == lineOf(2, 1) }
            waitForIdle()
            onNode(part(lineOf(2, 1)) and isSelected()).assertExists()
            assertEquals(line, topOfFirstVerse(), "The performer's page moved with the audience.")
            onRoot().performKeyInput { pressKey(Key.PageDown) }
            waitUntil { shownPart().let { it != null && it != lineOf(2, 1) } }
            choose(Res.string.audience_view_page)
            waitUntil { audienceController.frame.value?.view == AudienceView.PAGE }
            waitForIdle()
            onNode(preview()).assertDoesNotExist()
        }
    }

    @Test
    fun `the audience reads the line the backing plays and the section it stopped in`() = runAppTest(window = TestWindow.DESKTOP, libraryFiles = SONG_FILES) {
        openSong()
        present()
        choose(Res.string.audience_view_lines)
        // Nothing says which line it is yet.
        waitUntil { audienceController.frame.value?.view == AudienceView.SECTION }
        val metronome = playLastVerse()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lineSung() == lineOf(1, 1) }
        val first = assertNotNull(audienceController.frame.value)
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lineSung() == lineOf(1, 2) }
        assertEquals(first.copy(place = null), audienceController.frame.value?.copy(place = null), "The song was sent again for the next line.")
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * (VERSES - 1))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lineSung() == lineOf(VERSES, 1) }
        // The performer's page turns after it.
        waitForIdle()
        metronome.endAccompaniment()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { audienceController.frame.value?.view == AudienceView.SECTION }
        assertEquals(lineOf(VERSES, 1), shownPart())
    }

    @Test
    fun `a song scrolling by itself moves the audience on line by line from its first`() =
        runAppTest(window = TestWindow.PHONE, libraryFiles = SONG_FILES, songLayout = SongLayout.CONTINUOUS) {
            openSong()
            present()
            choose(Res.string.audience_view_lines)
            waitUntil { audienceController.frame.value?.view == AudienceView.SECTION }
            mainClock.autoAdvance = false
            try {
                onRoot().performKeyInput { pressKey(Key.Spacebar) }
                val sung = mutableListOf<String?>()
                repeat(STEPS) {
                    mainClock.advanceTimeBy(STEP_MILLIS)
                    // The frame is made on another thread, on the time of the real clock.
                    Thread.sleep(5)
                    lineSung()?.let { if (it != sung.lastOrNull()) sung += it }
                }
                assertEquals(listOf(lineOf(1, 1), lineOf(1, 2), lineOf(2, 1), lineOf(2, 2)), sung.take(4))
            } finally {
                onRoot().performKeyInput { pressKey(Key.Spacebar) }
                mainClock.advanceTimeByFrame()
                mainClock.autoAdvance = true
            }
        }

    @Test
    fun `a song played on into the next of a setlist begins there at its first line`() =
        runAppTest(window = TestWindow.PHONE, libraryFiles = SETLIST_FILES, songLayout = SongLayout.CONTINUOUS) {
            tap(hasText(string(Res.string.setlists)) and hasClickAction())
            // A setlist's row is numbered, which its text starts with.
            onAllNodes(hasText(TITLE, substring = true) and hasClickAction()).onFirst().performClick()
            waitForIdle()
            present()
            choose(Res.string.audience_view_lines)
            whilePlaying {
                // Left well into its lines and still scrolling, at a place the next song has too.
                assertTrue((0 until STEPS).any { framesFor(1, millis = STEP_MILLIS).any { frame -> (frame.place?.section ?: 0) >= 2 } })
                // Let go of only later: the clock moves on for as long as a key is pressed, with nothing looking.
                onRoot().performKeyInput {
                    keyDown(Key.ShiftLeft)
                    keyDown(Key.DirectionDown)
                }
                val shown = framesFor(NEXT_SONG_FRAMES, realMillis = 20).filter { it.title == NEXT_TITLE }
                onRoot().performKeyInput {
                    keyUp(Key.DirectionDown)
                    keyUp(Key.ShiftLeft)
                }
                assertEquals(listOf<AudienceFrame.Place?>(AudienceFrame.Place(section = 0, line = 0)), shown.map { it.place }.distinct())
            }
        }

    @Test
    fun `a folded section is read by the line as the song scrolls past it`() =
        runAppTest(window = TestWindow.PHONE, libraryFiles = SONG_FILES, songLayout = SongLayout.CONTINUOUS) {
            openSong()
            present()
            choose(Res.string.audience_view_lines)
            onAllNodes(hasContentDescription(string(Res.string.song_details_section_collapse), substring = true), useUnmergedTree = true)[1].performClick()
            waitForIdle()
            whilePlaying {
                val shown = framesFor(STEPS, millis = STEP_MILLIS).dropWhile { it.view != AudienceView.LINES }
                assertEquals(setOf(AudienceView.LINES), shown.map { it.view }.toSet())
                assertTrue(shown.any { frame -> frame.place!!.section == 1 } && shown.any { frame -> frame.place!!.section == 2 })
            }
        }

    @Test
    fun `a part picked is still shown once the window has another size`() = runAppTest(window = TestWindow.DESKTOP, libraryFiles = SONG_FILES) {
        openSong()
        present()
        choose(Res.string.audience_view_section)
        waitForIdle()
        tap(part(lineOf(2, 1)))
        waitUntil { shownPart() == lineOf(2, 1) }
        mainClock.autoAdvance = false
        listOf(500.dp to 400.dp, 1200.dp to 700.dp, 700.dp to 300.dp).forEach { (width, height) ->
            resizeWindow(width, height)
            framesFor(NEXT_SONG_FRAMES)
            assertEquals(lineOf(2, 1), shownPart())
        }
        mainClock.autoAdvance = true
    }

    /**
     * The frames shown over [count] steps of the clock, each of [millis], driven by hand.
     *
     * @param realMillis What each is given on the real clock, on which frames are made on another thread: too little, and one
     *   that is wrong for a moment alone is never seen.
     */
    private fun AppTestScope.framesFor(count: Int, millis: Long = 16, realMillis: Long = 3): List<AudienceFrame> {
        val shown = mutableListOf<AudienceFrame>()
        repeat(count) {
            mainClock.advanceTimeBy(millis)
            Thread.sleep(realMillis)
            audienceController.frame.value?.let { if (it != shown.lastOrNull()) shown += it }
        }
        return shown
    }

    private fun AppTestScope.whilePlaying(check: () -> Unit) {
        waitUntil { audienceController.frame.value?.view == AudienceView.SECTION }
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            check()
        } finally {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    private val AppTestScope.audienceController get() = viewModel.audienceController

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
    }

    private fun AppTestScope.present() {
        val projector = AudienceTarget.Screen(id = "1", name = "Projector", size = 1920 to 1080)
        runOnIdle {
            audienceController.onTargetsChanged(listOf(projector, AudienceTarget.NewWindow))
            audienceController.present(projector)
        }
        waitUntil { audienceController.frame.value != null }
        waitForIdle()
    }

    private fun AppTestScope.choose(entry: StringResource) {
        tap(hasContentDescription("${string(Res.string.audience_screen)}: ${string(Res.string.audience_lyrics)}"))
        tap(hasText(string(entry)) and hasAnyAncestor(isPopup()))
        waitForIdle()
    }

    private fun AppTestScope.playLastVerse(): SilentMetronome {
        val verse = onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()).onLast()
        verse.performScrollTo()
        waitForIdle()
        verse.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        return metronome
    }

    private fun AppTestScope.preview() = hasContentDescription(string(Res.string.audience_screen)) and !hasClickAction()

    private fun AppTestScope.part(line: String) = hasText(line, substring = true) and hasClickAction() and hasAnyAncestor(preview())

    /** The end of the first line of the part the audience sees by the section. */
    private fun AppTestScope.shownPart() = audienceController.frame.value?.let { frame -> frame.place?.let { frame.sections[it.section].lines.first().text.substringAfter(LINE_START) } }

    private fun AppTestScope.lineSung() = audienceController.frame.value?.let { frame ->
        frame.place?.let { place -> place.line?.let { frame.sections[place.section].lines[it].text.substringAfter(LINE_START) } }
    }

    /** Where the first verse stands on the performer's page, told by its nodes but the preview's. */
    private fun AppTestScope.topOfFirstVerse() = onAllNodes(hasContentDescription(lineOf(1, 1), substring = true))
        .fetchSemanticsNodes().firstOrNull { SemanticsProperties.Selected !in it.config }?.boundsInRoot?.top

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire audience view test"
        const val INTRO = "Ember chart"
        const val VERSES = 10
        const val GRID_BARS = 4
        const val STEPS = 300
        const val STEP_MILLIS = 100L
        const val NEXT_TITLE = "Campfire audience view test, the next"
        const val NEXT_SONG_FRAMES = 90
        const val LINE_START = "Boats "

        fun lineOf(verse: Int, line: Int) = if (line == 1) "on river number $verse" else "by mill number $verse"

        private val VERSE_TEXT = (1..VERSES).joinToString("\n\n") { verse ->
            """
            {start_of_verse}
            {x_campfire_over: $INTRO}
            [G]$LINE_START[C]${lineOf(verse, 1)}
            [D]$LINE_START[G]${lineOf(verse, 2)}
            {end_of_verse}
            """.trimIndent()
        }
        private fun songOf(title: String) = (
            "{title: $title}\n{artist: Campfire Tests}\n{key: G}\n{tempo: 120}\n\n" +
                "{start_of_grid: label=\"$INTRO\"}\n{x_campfire_hidden}\n| G . . . | C . . . | D . . . | G . . . |\n{end_of_grid}\n\n" + VERSE_TEXT + "\n"
            ).encodeToByteArray()
        val SONG_FILES = mapOf(
            "songs/campfire_tests-audience_view.cho" to songOf(TITLE),
        )
        val SETLIST_FILES = SONG_FILES + mapOf(
            "songs/campfire_tests-audience_view_next.cho" to songOf(NEXT_TITLE),
            "setlists/set.setlist.json" to
                """{"title": "Set", "songs": [{"file": "campfire_tests-audience_view.cho"}, {"file": "campfire_tests-audience_view_next.cho"}]}""".encodeToByteArray(),
        )
    }
}
