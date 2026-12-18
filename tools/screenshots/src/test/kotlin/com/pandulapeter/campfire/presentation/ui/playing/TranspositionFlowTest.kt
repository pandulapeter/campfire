/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_capo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_capo_reset
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_down
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.opensPlayingSheet
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class TranspositionFlowTest {

    @Test
    fun `a song transposed and capoed keeps both over a restart, and stepped back leaves no trace in the song or the preferences`() = runAppTest(
        window = TALL_PHONE,
        songs = listOf(SONG),
    ) {
        openTheSong()
        val chordLine = description(VERSE_WORDS)
        val tab = description(TAB_STRING)
        openPlayingSheet()
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_transpose_up))) }
        waitForLibrary { override("transpositions") == 2 }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS).startsWith(TRANSPOSED_START) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(TAB_STRING) != tab }
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_capo_increase))) }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(capoTwo()).fetchSemanticsNodes().isNotEmpty() }

        // The capo waits for its debounce, which the restart's settle writes at once.
        restart()
        openTheSong()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS).startsWith(TRANSPOSED_START) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(capoTwo()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, override("transpositions"))
        assertEquals(2, override("capos"))
        assertEquals(resourceText("songs/$SONG"), File(songsFolder, SONG).readText())

        openPlayingSheet()
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_transpose_down))) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS) == chordLine && description(TAB_STRING) == tab }
        waitForLibrary { override("transpositions") == null }
        tap(clickLabelled(string(Res.string.song_details_capo_reset)))
        waitForLibrary { override("capos") == null }
        pressBack()

        restart()
        openTheSong()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS) == chordLine && description(TAB_STRING) == tab }
        assertEquals(0, onAllNodes(capoTwo()).fetchSemanticsNodes().size)
        assertEquals(null, override("transpositions"))
        assertEquals(null, override("capos"))
        assertEquals(resourceText("songs/$SONG"), File(songsFolder, SONG).readText())
    }

    @Test
    fun `Ctrl Shift and the arrows transpose the song read on a desktop, and back again`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        songs = listOf(SONG),
    ) {
        openTheSong()
        val chordLine = description(VERSE_WORDS)
        repeat(2) { transposeByKeys(Key.DirectionUp) }
        waitForLibrary { override("transpositions") == 2 }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS).startsWith(TRANSPOSED_START) }
        repeat(2) { transposeByKeys(Key.DirectionDown) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS) == chordLine }
        waitForLibrary { override("transpositions") == null }
        assertEquals(resourceText("songs/$SONG"), File(songsFolder, SONG).readText())
    }

    private fun AppTestScope.transposeByKeys(arrow: Key) {
        onRoot().performKeyInput { withKeysDown(listOf(Key.CtrlLeft, Key.ShiftLeft)) { pressKey(arrow) } }
        waitForIdle()
    }

    private fun AppTestScope.openTheSong() {
        tap(hasText(TITLE, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { description(VERSE_WORDS).isNotEmpty() }
    }

    /** The content description of the block holding [part]: a chord line with its chords inline, or a tab's lines. */
    private fun AppTestScope.description(part: String) =
        onAllNodes(hasContentDescription(part, substring = true), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
            ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

    /** The key chip, whose description names a capo of two. */
    private fun AppTestScope.capoTwo() = hasContentDescription(string(Res.string.song_details_capo, 2), substring = true) and opensPlayingSheet()

    /** The song's stored override in the preferences' map [key], null where the map does not name it. */
    private fun AppTestScope.override(key: String) = storedPreferences()[key]?.jsonObject?.get(SONG)?.jsonPrimitive?.int

    /** A stepper's reset is a click on its value, labelled for a screen reader, and only there while it has one to do. */
    private fun clickLabelled(label: String) = SemanticsMatcher("clicks to $label") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == label && it.config.getOrNull(SemanticsProperties.Disabled) == null
    }
}

private const val SONG = "campfire_tests-the_long_road_north.cho"
private const val TITLE = "The Long Road North"
private const val VERSE_WORDS = "left the harbour"
private const val TRANSPOSED_START = "We [A]left the harbour [D]early"
private const val TAB_STRING = "e|"
private const val TIMEOUT_MILLIS = 10_000L

/** A phone tall enough for the tab and the first verse to be on the first page. */
private val TALL_PHONE = TestWindow(width = 360.dp, height = 1100.dp)
