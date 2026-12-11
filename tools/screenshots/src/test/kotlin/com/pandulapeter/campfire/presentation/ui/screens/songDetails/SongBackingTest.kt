/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_choose_label
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.presentation.resources.song_details_backing_heard_part
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_groove_not_written
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song's backing on its screen: a grid's play button starts the engine on the song's bars and lights the bar heard;
 * the dock's click offers play under it, its clicks being silent, and is its Stop while it sounds, naming the part heard
 * to a screen reader, or with the metronome off its own play and stop; the Backing tracks switch takes it away; a new groove
 * started from a section's chip, in a song playing none, is written into the file as the song's once its groove sheet
 * closes, once, however it closes; and read only mode keeps the play button but not the picking.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingTest {

    @Test
    fun `a grid’s play button plays the song’s bars and lights the bar heard`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        assertEquals(2, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.bars, "The engine was not handed the grid’s bars.")
        // The section's chip and the dock's click button, which stops the backing while it sounds.
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        assertEquals(2, onAllNodes(stop).fetchSemanticsNodes().size, "Playing did not turn the chip and the dock's button to Stop.")
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).assertDoesNotExist()
        onNode(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()).assertDoesNotExist()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitForIdle()
        val firstBarLit = screen()
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { screen() != firstBarLit }
        // The dock's, drawn after the page.
        onAllNodes(stop).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).assertExists("The dock's button did not go back to the click.")
    }

    @Test
    fun `the dock’s Stop tells a screen reader the part heard, announced once as it starts`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        val heard = text(Res.string.song_details_backing_heard_part, "Chorus")
        // The dock's, drawn after the page.
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).onLast().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription) == heard }
        assertEquals(
            LiveRegionMode.Polite,
            onAllNodes(stop).onLast().fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion),
            "The part heard is not announced as the backing starts.",
        )
        onAllNodes(stop).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `with the metronome off the dock holds the backing’s play and stop from the start`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("isMetronomeEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        // The section's chip and the dock's, there before anything plays rather than popping in as it starts.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        onAllNodes(playButton()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().size == 2 }
        onAllNodes(stop).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
    }

    @Test
    fun `with backing tracks switched off a grid offers no backing`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        assertTrue(onAllNodes(playButton()).fetchSemanticsNodes().isEmpty(), "A grid offered its backing with backing tracks off.")
        assertTrue(onAllNodes(grooveChip()).fetchSemanticsNodes().isEmpty(), "A grid offered its groove with backing tracks off.")
    }

    @Test
    fun `a new groove started from a section’s chip becomes the song’s where the song has none`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        tap(grooveChip())
        startGrooveFrom(FOLK)
        // A groove made from a starting point is the song's own, written in full rather than by the built-in's id.
        waitForLibrary {
            songFile().readText().let {
                "{x_campfire_groove: $FOLK}" in it && ChordProBacking.styleIn(it, FOLK) != null && ChordProGridSections.groovesOf(it) == listOf(null)
            }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasContentDescription(text(Res.string.song_details_backing_groove, FOLK))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `a song on the automatic style takes a built-in its sections play as its own groove from the grooves sheet`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to FOLK_SECTIONS_SONG.encodeToByteArray()),
    ) {
        openSong()
        tap(hasContentDescription(text(Res.string.song_details_backing_groove, FOLK)) and hasClickAction())
        // The song's row says it plays the automatic style and offers Choose, which lists the built-in by its name.
        tap(hasClickLabel(string(Res.string.backing_songs_groove_choose_label)) and hasAnyAncestor(isDialog()))
        tap(hasText(FOLK) and hasAnyAncestor(isPopup()))
        // The song names it by the built-in's id, as its sections do, nothing copied.
        waitForLibrary { songFile().readText().lines().count { it == "{x_campfire_groove: folk}" } == 2 }
        assertEquals(null, ChordProBacking.styleIn(songFile().readText(), FOLK), "The built-in was copied into the song.")
    }

    @Test
    fun `a new groove started while the song’s backing plays goes on playing in its groove sheet`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        fun accompaniment() = (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { accompaniment() != null }
        val starts = metronome.starts
        tap(grooveChip())
        openNewGrooveSheetFrom(FOLK)
        assertTrue(accompaniment() != null, "Opening the groove sheet stopped the song's backing.")
        assertEquals(starts, metronome.starts, "The backing was stopped and started again rather than handed over.")
        assertTrue(true in metronome.updatesFromNextBar, "The sheet's loop did not wait for the next bar line.")
        val stop = hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction() and hasAnyAncestor(isDialog())
        onNode(stop).assertExists("The sheet's transport does not offer Stop over the backing handed over.")
        tap(hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `a groove renamed through its sheet’s title is renamed wherever the song names it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to RENAMED_SONG.encodeToByteArray()),
    ) {
        openSong()
        renameGroove(from = "Pad", to = "Strings")
        waitForLibrary {
            songFile().readText().let { file ->
                ChordProBacking.styleIn(file, "Strings") != null && ChordProBacking.styleIn(file, "Pad") == null &&
                    ChordProGridSections.groovesOf(file) == listOf("Strings") && ChordProSungSections.groovesOf(file) == listOf("Strings")
            }
        }
    }

    @Test
    fun `a groove sheet closed by Back while its rename sheet is open writes its edits once`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to RENAMED_SONG.encodeToByteArray()),
    ) {
        openSong()
        openGrooveSheet("Pad")
        renameInGrooveSheet("Strings")
        openGrooveRenaming()
        repeat(MAX_BACKS) { if (onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()) pressBack() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        waitForLibrary { songFile().readText().let { ChordProBacking.styleIn(it, "Strings") != null && ChordProBacking.styleIn(it, "Pad") == null } }
        waitForIdle()
        assertTrue(
            onAllNodes(hasText(string(Res.string.song_groove_not_written))).fetchSemanticsNodes().isEmpty(),
            "The groove sheet's write was taken for a change made underneath.",
        )
    }

    @Test
    fun `read only mode keeps the play button and leaves the groove unpicked`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        openSong()
        onNode(playButton()).assertExists("Read only mode took the play button away.")
        assertTrue(onAllNodes(grooveChip()).fetchSemanticsNodes().isEmpty(), "Read only mode offered to pick a groove.")
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() || backingOff() }
    }

    /** Whether the song's screen is up with no backing offered, which a test with backing tracks off waits for. */
    private fun AppTestScope.backingOff() = onAllNodes(hasText("Down by the", substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.grooveChip() =
        hasContentDescription(text(Res.string.song_details_backing_groove, string(Res.string.backing_groove_automatic))) and hasClickAction()

    private fun AppTestScope.screen() = onRoot().captureToImage().toPixelMap().let { pixels ->
        IntArray(pixels.width * pixels.height) { pixels.buffer[it] }.toList()
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_BACKS = 4
        const val TITLE = "Campfire song backing test"
        const val SONG_PATH = "songs/campfire_tests-song_backing.cho"
        const val FOLK = "Folk"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song on the automatic style whose grid plays the built-in Folk by its id, as a song made in an older version does. */
        val FOLK_SECTIONS_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            {x_campfire_groove: folk}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song whose grid and the section sung over it both play its own groove, Pad. */
        val RENAMED_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}
            {x_campfire_start_of_groove: label="Pad"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_groove}

            {start_of_grid: label="Chorus"}
            {x_campfire_groove: Pad}
            | D . . . | G . . . |
            {end_of_grid}

            {x_campfire_over: label="Chorus"}
            {x_campfire_groove: Pad}
            [D]Down by the [G]water
        """.trimIndent() + "\n"
    }
}
