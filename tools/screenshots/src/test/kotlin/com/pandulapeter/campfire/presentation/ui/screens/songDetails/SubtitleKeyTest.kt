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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.resources.song_details_shapes_of
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.resources.songs_key
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The key in song details' app bar, its key chip and the subtitle, read on every frame of the navigation into the screen
 * with the clock in the test's hands: each is what the settled screen shows from the bar's first frame, never a key that
 * appears and leaves as the page says what it has, nor a chip that comes in after the screen.
 */
@OptIn(ExperimentalTestApi::class)
internal class SubtitleKeyTest {

    @Test
    fun `a song whose key chip names its key has the chip and never the key in the subtitle as it opens on a phone`() = runAppTest(
        window = TestWindow.PHONE,
    ) {
        // House of the Rising Sun is in Am, which its key chip names.
        assertOpeningHolds(RISING_SUN_TITLE, subtitleKey = null, chip = text(Res.string.song_details_key_change, "Am"))
        // Opened again, its page's model is read ahead and its text known.
        pressBack()
        assertOpeningHolds(RISING_SUN_TITLE, subtitleKey = null, chip = text(Res.string.song_details_key_change, "Am"))
    }

    @Test
    fun `a song whose key chip names its key has the chip and never the key in the subtitle as it opens in the desktop window`() =
        runAppTest(window = TestWindow.DESKTOP) {
            assertOpeningHolds(RISING_SUN_TITLE, subtitleKey = null, chip = text(Res.string.song_details_key_change, "Am"))
        }

    @Test
    fun `in read only mode the key chip that opens nothing is there from the first frame too`() = runAppTest(
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        assertOpeningHolds(RISING_SUN_TITLE, subtitleKey = null, chip = text(Res.string.song_details_key_change, "Am"))
    }

    @Test
    fun `with the chords switched off no frame of the opening has a key chip or a key in the subtitle`() = runAppTest(
        extraPreferences = mapOf("isLyricsOnlyModeEnabled" to JsonPrimitive(true)),
    ) {
        assertOpeningHolds(RISING_SUN_TITLE, subtitleKey = null, chip = null, absentChip = text(Res.string.song_details_key_change, "Am"))
    }

    @Test
    fun `a song naming no key never shows the key found in its chords in the subtitle as it opens`() = runAppTest(
        libraryFiles = mapOf(NO_KEY_SONG_PATH to NO_KEY_SONG.encodeToByteArray()),
    ) {
        assertOpeningHolds(NO_KEY_SONG_TITLE, subtitleKey = null, chip = text(Res.string.song_details_key_change, "C"))
    }

    @Test
    fun `a song played above a capo names the shapes on the chip and the key that sounds in the subtitle from the first frame`() =
        runAppTest(libraryFiles = mapOf(CAPO_SONG_PATH to CAPO_SONG.encodeToByteArray())) {
            // Em shapes above the second fret sound in F#m, which the key chip leaves to the subtitle.
            assertOpeningHolds(CAPO_SONG_TITLE, subtitleKey = "F♯m", chip = capoShapesChip())
        }

    @Test
    fun `in read only mode a song played above a capo names the shapes and the key that sounds from the first frame`() = runAppTest(
        libraryFiles = mapOf(CAPO_SONG_PATH to CAPO_SONG.encodeToByteArray()),
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        assertOpeningHolds(CAPO_SONG_TITLE, subtitleKey = "F♯m", chip = capoShapesChip())
    }

    @Test
    fun `an artist the key leaves no room for at the largest text size is read out with the key`() = runAppTest(
        appearance = TestAppearance(textScale = 2f),
        libraryFiles = mapOf(CAPO_SONG_PATH to CAPO_SONG.encodeToByteArray()),
    ) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(CAPO_SONG_TITLE))
        tap(hasText(CAPO_SONG_TITLE) and hasClickAction())
        assertTrue(
            onAllNodes(hasText("Campfire Tests, " + text(Res.string.songs_key, "F♯m")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    /** What a screen reader hears of the capo song's chip: its capo, then the shapes' key. */
    private fun AppTestScope.capoShapesChip() = string(Res.string.song_details_capo, 2) + ", " + text(Res.string.song_details_shapes_of, "Em")

    /**
     * Opens [title] from the songs list with the clock stopped and reads the bar on every frame of the opening, then lets
     * the screen settle by itself. The settled screen's subtitle names [subtitleKey] (none for null) and its key chip is
     * heard as [chip] (no chip for null, none heard as [absentChip] either); every frame from the bar's first said the same.
     */
    private fun AppTestScope.assertOpeningHolds(title: String, subtitleKey: String?, chip: String?, absentChip: String? = null) {
        val subtitleProbe = subtitleKey ?: "Am"
        val chipProbe = checkNotNull(chip ?: absentChip)
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
        waitForIdle()
        val frames = mutableListOf<BarKeys>()
        mainClock.autoAdvance = false
        try {
            onNode(hasText(title) and hasClickAction()).performTouchInput { click() }
            // The press reads the song ahead of the screen, on threads the stopped clock does not wait for: a busy machine
            // would draw frames before the text is there, and with it the key found in its chords.
            waitUntil(timeoutMillis = READING_MILLIS) { viewModel.songTextStore.songTexts.value.isNotEmpty() }
            repeat(OPENING_FRAMES) {
                mainClock.advanceTimeByFrame()
                // From the first frame the screen's bar is there: before it the list is all there is to see.
                if (frames.isNotEmpty() || isTitleShown()) frames += BarKeys(isSubtitleKeyShown(subtitleProbe), isChipShown(chipProbe))
            }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()
        check(frames.isNotEmpty()) { "Song details never opened." }
        val settled = BarKeys(isSubtitleKeyShown(subtitleProbe), isChipShown(chipProbe))
        assertEquals(BarKeys(subtitleKey != null, chip != null), settled, "The settled bar is not the expected one.")
        val wrongFrames = frames.withIndex().filter { it.value != settled }.map { "${it.index}: ${it.value}" }
        assertEquals(emptyList(), wrongFrames, "These frames of the opening differ from the settled bar ($settled).")
    }

    /** What a frame of the bar says: whether the subtitle names the key, and whether the key chip is heard as expected. */
    private data class BarKeys(val isKeyInSubtitle: Boolean, val isChipShown: Boolean)

    /** Whether the key chip is heard as [description]: its one description, with no text, which a list card's key has. */
    private fun AppTestScope.isChipShown(description: String) = runWithoutImplicitWait {
        onAllNodes(
            hasContentDescription(description) and SemanticsMatcher.keyNotDefined(SemanticsProperties.Text),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().isNotEmpty()
    }

    /** Whether song details' bar is composed: its title, the one control whose press is said as opening About the song. */
    private fun AppTestScope.isTitleShown() = runWithoutImplicitWait { onAllNodes(opensSongInfo()).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.opensSongInfo() =
        SemanticsMatcher("opens About the song") { it.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.song_details_song_info) }

    /** Whether the subtitle names [key]: drawn in words ("Key of Am"), and heard in a screen reader's ("Key: Am"). */
    private fun AppTestScope.isSubtitleKeyShown(key: String) = runWithoutImplicitWait {
        onAllNodes(
            hasText(text(Res.string.songs_key, key), substring = true) and hasAnyAncestor(opensSongInfo()),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().any { text(Res.string.song_details_dock_key_short, key) in it.textLayout.layoutInput.text.text }
    }

    private companion object {
        const val OPENING_FRAMES = 90
        const val READING_MILLIS = 10_000L
        const val NO_KEY_SONG_TITLE = "Chords Without a Key"
        const val NO_KEY_SONG_PATH = "songs/campfire_tests-chords_without_a_key.cho"
        const val NO_KEY_SONG = "{title: $NO_KEY_SONG_TITLE}\n{artist: Campfire Tests}\n\n[C]Words over [G]chords that [Am]name no [F]key\n" +
            "[C]Sung again [F]and they [G]end at [C]home\n"
        const val CAPO_SONG_TITLE = "Shapes Above a Capo"
        const val CAPO_SONG_PATH = "songs/campfire_tests-shapes_above_a_capo.cho"
        const val CAPO_SONG = "{title: $CAPO_SONG_TITLE}\n{artist: Campfire Tests}\n{key: Em}\n{capo: 2}\n\n[Em]Words over [C]shapes a[G]bove a [D]capo\n"
    }
}
