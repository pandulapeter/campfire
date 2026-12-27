/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.font.FontWeight
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.settings_chord_change_lines
import com.pandulapeter.campfire.presentation.resources.settings_show_chords
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class InlineChordDisplayTest {

    @Test
    fun `Show chords inline renders bracketed chords as visible lyric text when switched on`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG_TEXT.encodeToByteArray()),
    ) {
        openInlineSong(title = TITLE)

        waitForText(INLINE_LINE)
    }

    @Test
    fun `inline chords are styled as chords and preserve lyric formatting`() = runAppTest(
        libraryFiles = mapOf(FORMATTED_SONG_PATH to FORMATTED_SONG_TEXT.encodeToByteArray()),
    ) {
        openInlineSong(title = FORMATTED_TITLE)

        val text = onNode(hasText(FORMATTED_INLINE_LINE), useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
        val spansByText = text.spanStyles.groupBy { text.text.substring(it.start, it.end) }
        val firstChord = spansByText.getValue("[G]").first().item
        assertEquals(FontWeight.Bold, firstChord.fontWeight)
        assertTrue(firstChord.color != Color.Unspecified, "The inline chord has no chord color.")
        assertTrue(spansByText.getValue("Amazing").any { it.item.fontWeight == FontWeight.Bold }, "The bold lyric formatting was not kept.")
    }

    @Test
    fun `inline chord lines keep sung-word highlighting while backing plays`() = runAppTest(
        libraryFiles = mapOf(BACKING_SONG_PATH to BACKING_SONG_TEXT.encodeToByteArray()),
    ) {
        openInlineSong(title = BACKING_TITLE)
        val unlit = inlineLinePixels()
        tap(hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        mainClock.advanceTimeBy(1_000)

        assertNotEquals(unlit, inlineLinePixels(), "The inline chord line was not highlighted as the backing played it.")
    }

    @Test
    fun `inline chord lines measure like lyric lines instead of above-lyrics chorded lines`() = runAppTest(
        libraryFiles = mapOf(MEASUREMENT_SONG_PATH to MEASUREMENT_SONG_TEXT.encodeToByteArray()),
    ) {
        openInlineSong(title = MEASUREMENT_TITLE)

        val inlineHeight = onNode(hasText(INLINE_LINE), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height
        val lyricHeight = onNode(hasText(PLAIN_LINE), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height
        assertTrue(inlineHeight <= lyricHeight * 1.2f, "The inline chord line is still measured taller than a plain lyric line.")
    }

    @Test
    fun `the Song settings page offers Show chords inline below Show chords and off by default`() = runAppTest {
        openSettingsCategory(string(Res.string.preferences_page_song))

        waitForText(string(Res.string.settings_show_chords_inline))
        onNode(inlineSwitch()).assertIsOff()

        val showChords = onNode(hasText(string(Res.string.settings_show_chords)) and isToggleable()).fetchSemanticsNode().boundsInRoot
        val showInline = onNode(inlineSwitch()).fetchSemanticsNode().boundsInRoot
        assertTrue(showInline.top >= showChords.bottom, "${string(Res.string.settings_show_chords_inline)} at $showInline is not below Show chords at $showChords.")
    }

    @Test
    fun `the Song settings Show chords inline switch turns inline chords on and off`() = runAppTest {
        openSettingsCategory(string(Res.string.preferences_page_song))
        waitForText(string(Res.string.settings_show_chords_inline))

        onNode(inlineSwitch()).assertIsOff()
        tap(inlineSwitch())
        onNode(inlineSwitch()).assertIsOn()

        tap(inlineSwitch())
        onNode(inlineSwitch()).assertIsOff()
    }

    @Test
    fun `the Show chords inline switch hides with the Show chords switch`() = runAppTest {
        openSettingsCategory(string(Res.string.preferences_page_song))
        waitForText(string(Res.string.settings_show_chords_inline))

        tap(hasText(string(Res.string.settings_show_chords)) and hasClickAction())

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodesWithText(string(Res.string.settings_show_chords_inline)).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `the chord change lines switch is there only while the chords are over the words`() = runAppTest {
        openSettingsCategory(string(Res.string.preferences_page_song))
        waitForText(string(Res.string.settings_chord_change_lines))

        tap(inlineSwitch())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodesWithText(string(Res.string.settings_chord_change_lines)).fetchSemanticsNodes().isEmpty()
        }

        tap(inlineSwitch())
        waitForText(string(Res.string.settings_chord_change_lines))
    }

    @Test
    fun `chords moved among the words of an open song lay it out as if opened that way`() = runAppTest(
        libraryFiles = mapOf(LONG_SONG_PATH to LONG_SONG_TEXT.encodeToByteArray()),
    ) {
        tap(hasText(LONG_TITLE) and hasClickAction())
        waitForText(LONG_LAST_LINE)
        val over = chordedLinePlaces()
        viewModel.preferencesController.setChordsShownInline(true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(INLINE_LINE), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
        val switched = chordedLinePlaces()
        val lastLine = lastLineTop()
        assertTrue(switched.last() - switched.first() < over.last() - over.first(), "The chorded lines stand at $switched, no closer together than at $over.")

        pressBack()
        tap(hasText(LONG_TITLE) and hasClickAction())
        waitForText(LONG_LAST_LINE)
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
        assertEquals(chordedLinePlaces(), switched)
        assertEquals(lastLineTop(), lastLine)
    }

    @Test
    fun `chords moved among the words fade in there once the song has moved`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG_TEXT.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(INLINE_LINE), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        mainClock.autoAdvance = false
        viewModel.preferencesController.setChordsShownInline(true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            mainClock.advanceTimeByFrame()
            onAllNodes(hasText(INLINE_LINE), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, firstChordColors().size, "The chord is drawn before the song has moved.")
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        assertTrue(firstChordColors().size > 1, "The chord never faded in.")
    }

    /** The colors in the first line's left edge, which its first chord's bracket takes: the page's alone while the chord is not drawn. */
    private fun AppTestScope.firstChordColors(): Set<Int> {
        val pixels = onNode(hasText(INLINE_LINE), useUnmergedTree = true).captureToImage().toPixelMap()
        return (0 until CHORD_EDGE).flatMap { x -> (0 until pixels.height).map { y -> pixels[x, y].toArgb() } }.toSet()
    }

    /** The tops of the chorded lines, found by what a screen reader hears, which is the same wherever their chords are. */
    private fun AppTestScope.chordedLinePlaces() = onAllNodes(hasContentDescription(INLINE_LINE), useUnmergedTree = true)
        .fetchSemanticsNodes().map { it.boundsInRoot.top }.sorted()

    private fun AppTestScope.lastLineTop() = onNode(hasText(LONG_LAST_LINE), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top

    private fun AppTestScope.inlineSwitch(): SemanticsMatcher = hasText(string(Res.string.settings_show_chords_inline)) and isToggleable()

    private fun AppTestScope.openInlineSong(title: String) {
        openSettingsCategory(string(Res.string.preferences_page_song))
        tap(inlineSwitch())
        tapSongsTab()
        tap(hasText(title) and hasClickAction())
    }

    private fun AppTestScope.inlineLinePixels(): List<Int> {
        val line = onNode(hasText(INLINE_LINE), useUnmergedTree = true)
        line.performScrollTo()
        val pixels = line.captureToImage().toPixelMap()
        return List(pixels.width * pixels.height) { pixels.buffer[it] }
    }

    private fun AppTestScope.tapSongsTab() {
        onNode(hasText(string(Res.string.songs)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performTouchInput { click() }
        waitForIdle()
    }

    private fun AppTestScope.waitForText(text: String) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
}

private const val TITLE = "Inline chord test"
private const val FILE_NAME = "campfire_tests-inline_chord_test.cho"
private const val SONG_PATH = "songs/$FILE_NAME"
private const val INLINE_LINE = "[G]Amazing [D]grace"
private const val SONG_TEXT = "{title: $TITLE}\n$INLINE_LINE\n"
private const val FORMATTED_TITLE = "Formatted inline chord test"
private const val FORMATTED_SONG_PATH = "songs/campfire_tests-formatted_inline_chord_test.cho"
private const val FORMATTED_INLINE_LINE = "[G]Amazing [D]grace"
private const val FORMATTED_SONG_TEXT = "{title: $FORMATTED_TITLE}\n[G]<b>Amazing</b> [D]grace\n"
private const val BACKING_TITLE = "Inline backing test"
private const val BACKING_SONG_PATH = "songs/campfire_tests-inline_backing_test.cho"
private const val BACKING_SONG_TEXT = "{title: $BACKING_TITLE}\n" +
    "{x_campfire_style: Test}\n" +
    "{x_campfire_start_of_style: label=\"Test\" time=\"4/4\"}\n" +
    "{x_campfire_track: kick: x . . .}\n" +
    "{x_campfire_end_of_style}\n\n" +
    "{start_of_grid: Verse}\n" +
    "{x_campfire_style: Test}\n" +
    "{x_campfire_hidden}\n" +
    "| G . . . | D . . . |\n" +
    "{end_of_grid}\n\n" +
    "{start_of_verse}\n" +
    "{x_campfire_over: Verse}\n" +
    "$INLINE_LINE\n" +
    "{end_of_verse}\n"
private const val MEASUREMENT_TITLE = "Inline measurement test"
private const val MEASUREMENT_SONG_PATH = "songs/campfire_tests-inline_measurement_test.cho"
private const val PLAIN_LINE = "Amazing grace"
private const val MEASUREMENT_SONG_TEXT = "{title: $MEASUREMENT_TITLE}\n$INLINE_LINE\n$PLAIN_LINE\n"
private const val LONG_TITLE = "Inline layout test"
private const val LONG_SONG_PATH = "songs/campfire_tests-inline_layout_test.cho"
private const val LONG_LAST_LINE = "The last line"
private const val LONG_SONG_TEXT = "{title: $LONG_TITLE}\n{start_of_verse}\n$INLINE_LINE\n$INLINE_LINE\n$INLINE_LINE\n{end_of_verse}\n\n{start_of_chorus}\n$LONG_LAST_LINE\n{end_of_chorus}\n"
private const val CHORD_EDGE = 6
private const val SETTLING_MILLIS = 3_000L
private const val TIMEOUT_MILLIS = 10_000L
