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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_organ
import com.pandulapeter.campfire.presentation.resources.backing_played_under
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.backing_vibraphone
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.instrument_ukulele
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * An ABC tune on the song editor's Visual pane: its row is named by the tune, and its style chip opens the song's styles
 * for it, the style picked written as the first line of its block, and the instrument playing its melody picked there too.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualTuneTest {

    @Test
    fun `a tune’s row on the Visual pane picks its style into the first line of its block`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        val row = text(Res.string.visual_content_tune_for, TUNE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(row)).fetchSemanticsNodes().isNotEmpty() }
        // The chip comes once the tune is heard, as its drawing is, a moment after the pane opens.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(songStyleChip()).fetchSemanticsNodes().size == 2 }
        chipBeside(row).performScrollTo().performClick()
        tap(hasText(KICK) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(text(Res.string.song_details_backing_style, KICK))).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction())
        waitForLibrary { File(library, SONG_PATH).readText().contains("{start_of_abc}\n{x_campfire_style: $KICK}\nX:1\n") }
    }

    @Test
    fun `the instrument picked for a tune’s melody is written into its block and shown when the sheet opens again`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(songStyleChip()).fetchSemanticsNodes().size == 2 }
        val row = text(Res.string.visual_content_tune_for, TUNE)
        fun instrumentPill(name: String) = hasText(name) and hasClickAction() and hasAnyAncestor(isDialog())
        chipBeside(row).performScrollTo().performClick()
        tap(instrumentPill(string(Res.string.backing_vibraphone)))
        tap(hasText(string(Res.string.backing_organ)) and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        chipBeside(row).performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(instrumentPill(string(Res.string.backing_organ))).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction())
        waitForLibrary { File(library, SONG_PATH).readText().contains("{start_of_abc}\n{x_campfire_tune: instrument=\"organ\"}\nX:1\n") }
    }

    @Test
    fun `a part played over a tune and the tune’s head name each other on the Visual pane`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to (SONG + SUNG_VERSE).encodeToByteArray()),
    ) {
        openVisualPane()
        // The note names each part isolated, in a sentence that isolates the list again.
        val heardUnder = text(Res.string.backing_played_under, "\u2068$SUNG_VERSE_NAME\u2069")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(heardUnder), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasText(text(Res.string.backing_sung_over, TUNE)), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `a tune written for one instrument is named for it on its head beside its name`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.replace("{start_of_abc}", "{start_of_abc-ukulele}").encodeToByteArray()),
    ) {
        openVisualPane()
        val ukulele = string(Res.string.instrument_ukulele)
        val head = SemanticsMatcher("a head naming $TUNE and $ukulele") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { TUNE in it.text && ukulele in it.text }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(head, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the note heard is lit in a tune drawn on the Visual pane`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(songStyleChip()).fetchSemanticsNodes().size == 2 }
        // The engraved tune, as wide as its part, not its head's play button, which names it too.
        val tune = hasContentDescription(TUNE, substring = true) and SemanticsMatcher("wider than a button") { it.boundsInRoot.width > 100f }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tune).fetchSemanticsNodes().isNotEmpty() }
        onNode(tune).performScrollTo()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // Both bars are the tune's, so the page rests where the first brought it, and nothing but the bar and the note
        // lit tells the staff of one from the other's.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        val first = pixelsOf(tune)
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS + 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsOf(tune) != first }
    }

    @Test
    fun `a tune edited while the song plays is heard as it is written now`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(songStyleChip()).fetchSemanticsNodes().size == 2 }
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        fun melody() = metronome.playback.value.let { (it as? MetronomePlayback.Playing)?.pattern?.accompaniment }?.tracks.orEmpty()
            .flatMap { it.hits }.filter { it.hit.voice == InstrumentVoice.VIBRAPHONE }.map { it.hit.notes.single() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { melody() == listOf(67, 69, 71, 72, 74, 71) }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        onNode(hasSetTextAction()).performTextReplacement(SONG.replace("GABc", "cBAG"))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { melody() == listOf(72, 71, 69, 67, 74, 71) }
    }

    /** The pixels of the tune's first slot and of the staff under it. */
    private fun AppTestScope.pixelsOf(tune: SemanticsMatcher): List<Int> {
        val bounds = onNode(tune).fetchSemanticsNode().boundsInRoot
        val window = captureWindow().toPixelMap()
        return (bounds.top.toInt() until minOf(bounds.bottom.toInt() + STAFF_HEIGHT, window.height)).flatMap { y -> (bounds.left.toInt() until bounds.right.toInt()).map { x -> window[x, y].hashCode() } }
    }

    private fun AppTestScope.songStyleChip() = hasContentDescription(text(Res.string.song_details_backing_style, PAD)) and hasClickAction()

    /** The style chip level with the row named [name]: the grid's head has one of the same style. */
    private fun AppTestScope.chipBeside(name: String): SemanticsNodeInteraction {
        val label = onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes().first { it.boundsInRoot.width > 0f }.boundsInRoot
        val chips = onAllNodes(songStyleChip())
        val index = chips.fetchSemanticsNodes().indices.minBy { abs(chips[it].fetchSemanticsNode().boundsInRoot.center.y - label.center.y) }
        return chips[index]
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

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual tune test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_tune.cho"
        const val PAD = "Arpeggio Pad"
        const val KICK = "Kick"
        const val TUNE = "Little tune"
        const val GRID_BARS = 2
        const val STAFF_HEIGHT = 80
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 4/4}
            {x_campfire_style: $PAD}
            {x_campfire_start_of_style: label="$PAD"}
            {x_campfire_track: pad: ~ . . .}
            {x_campfire_end_of_style}
            {x_campfire_start_of_style: label="$KICK"}
            {x_campfire_track: kick: x . x .}
            {x_campfire_end_of_style}

            {start_of_grid: label="Verse"}
            | G . . . | D . . . |
            {end_of_grid}

            {start_of_abc}
            X:1
            T:$TUNE
            M:4/4
            L:1/4
            K:G
            "G"GABc|"D"d2B2|
            {end_of_abc}
        """.trimIndent() + "\n"
        const val SUNG_VERSE_NAME = "Harbour"
        val SUNG_VERSE = "\n{start_of_verse: $SUNG_VERSE_NAME}\n{x_campfire_over: $TUNE}\n[G]Paper boat on the [D]river\n{end_of_verse}\n"
    }
}
