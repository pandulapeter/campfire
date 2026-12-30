/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_automatic
import com.pandulapeter.campfire.presentation.resources.backing_tab_not_played
import com.pandulapeter.campfire.presentation.resources.backing_tab_played
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A tab on the song editor's Visual pane: its row's play chip plays the song from the tab, its style chip opens the song's
 * styles for it, and a style picked there and Not played in the song are written into the file's lines under its start,
 * the chip then looping the tab alone.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualTabTest {

    @Test
    fun `a tab plays from its chip on the Visual pane and its style and Not played in the song are written under its start`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        tabPlayChip().performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val song = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(VERSE_BARS to VERSE_BARS + TAB_BARS, song.startBar to song.bars, "The chip did not play the song from the tab.")
        stop(metronome)

        // The verse's grid plays the song's automatic style too: the tab's chip is the one on its row.
        onTabRow(hasContentDescription(text(Res.string.song_details_backing_style, string(Res.string.backing_style_automatic))) and hasClickAction())
            .performScrollTo().performClick()
        waitForIdle()
        tap(hasText(PAD) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(text(Res.string.song_details_backing_style, PAD))).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(text(Res.string.song_details_backing_style, PAD)) and hasClickAction())
        tap(hasText(string(Res.string.backing_tab_played)) and hasClickAction() and hasAnyAncestor(isDialog()))
        tap(hasText(string(Res.string.backing_tab_not_played)) and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        tabPlayChip().performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        assertEquals(TAB_BARS, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.bars, "The chip did not loop the tab alone.")
        stop(metronome)
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction())
        waitForLibrary {
            File(library, SONG_PATH).readText().contains("{start_of_tab: $TAB_LABEL}\n{x_campfire_tab: play=\"false\"}\n{x_campfire_style: $PAD}\n") ||
                File(library, SONG_PATH).readText().contains("{start_of_tab: $TAB_LABEL}\n{x_campfire_style: $PAD}\n{x_campfire_tab: play=\"false\"}\n")
        }
    }

    @Test
    fun `the bar heard is lit in a tab drawn on the Visual pane`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        tabPlayChip().performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // Both bars are the tab's, so the page rests where the first brought it, and nothing but the bar lit tells the
        // tab under its head of one from the other's.
        metronome.beat(beatIndex = 0, accompanimentBar = VERSE_BARS)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        val first = tabPixels()
        metronome.beat(beatIndex = 0, accompanimentBar = VERSE_BARS + 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { tabPixels() != first }
        stop(metronome)
    }

    /** The pixels of the tab drawn under its head, which the stop chip stands on while it plays. */
    private fun AppTestScope.tabPixels(): List<Int> {
        val head = onAllNodes(hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()).onLast().fetchSemanticsNode().boundsInRoot
        val window = captureWindow().toPixelMap()
        val top = head.bottom.toInt() + HEAD_GAP
        return (top until minOf(top + TAB_HEIGHT, window.height)).flatMap { y -> (0 until window.width).map { x -> window[x, y].hashCode() } }
    }

    private fun AppTestScope.stop(metronome: SilentMetronome) {
        onAllNodes(hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    private fun AppTestScope.openVisualPane() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        scrollPastSongHeading()
    }

    /** The play chip on the tab's row. */
    private fun AppTestScope.tabPlayChip() = onTabRow(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction())

    /** The node [matcher] finds on the tab's row: the one level with its label. */
    private fun AppTestScope.onTabRow(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        val label = onAllNodes(hasText(TAB_LABEL, substring = true), useUnmergedTree = true).fetchSemanticsNodes().first { it.boundsInRoot.width > 0f }.boundsInRoot
        val chips = onAllNodes(matcher)
        val index = chips.fetchSemanticsNodes().indices.minBy { abs(chips[it].fetchSemanticsNode().boundsInRoot.center.y - label.center.y) }
        return chips[index]
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual tab test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_tab.cho"
        const val PAD = "Arpeggio Pad"
        const val TAB_LABEL = "Picking pattern"
        const val TAB_BARS = 3
        const val VERSE_BARS = 2
        const val HEAD_GAP = 8
        const val TAB_HEIGHT = 100
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 3/4}
            {x_campfire_start_of_style: label="$PAD" time="3/4"}
            {x_campfire_track: pad: ~ . .}
            {x_campfire_end_of_style}

            {start_of_grid: label="Verse"}
            | G . . | C . . |
            {end_of_grid}

            {start_of_tab: $TAB_LABEL}
              G             G7            C
            e|-------3-----|-------1-----|-------0-----|
            B|-----0---0---|-----0---0---|-----1---1---|
            G|---0-------0-|---0-------0-|---0-------0-|
            D|-------------|-------------|-------------|
            A|-------------|-------------|-3-----------|
            E|-3-----------|-3-----------|-------------|
            {end_of_tab}
        """.trimIndent() + "\n"
    }
}
