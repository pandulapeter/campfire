/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A section's own tempo and time signature on the Backing screen: set in its sheet, written as the `{tempo}` and
 * `{time}` lines before its grid, named on its head, offering the grooves of its meter, and played from its first bar,
 * its bars lit as they are heard.
 */
internal class BackingSectionTimingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a section in a tempo and a time signature of its own plays in them and lights its bars`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT),
    ) {
        openBacking()
        openSheetOf(CHORUS)
        tap(hasText("4/4") and hasClickAction() and inSheet)
        tap(hasText("3/4") and hasClickAction() and inSheet)
        waitForLibrary { chorusTiming()?.let { it.time == "3/4" && it.hasOwnTime } == true }
        pressBack()
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)) and hasClickAction() and inSheet)
        waitForLibrary { chorusTiming()?.let { it.tempo == "121" && it.hasOwnTempo } == true }
        assertEquals(VERSE_TIMING, ChordProSectionTimings.timingsOf(storedBackingDraft()!!).first().let { it.tempo to it.time }, "The verse was moved too.")

        // The section's groove picker offers the grooves of its own meter.
        tap(hasText(string(Res.string.backing_songs_groove)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(WALTZ) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasText(BOOM_CHUCK) and inSheet).fetchSemanticsNodes().isEmpty(), "A groove of another meter was offered.")
        pressBack()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val head = string(Res.string.song_details_tempo, "121")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(head, substring = true)).fetchSemanticsNodes().isNotEmpty() }

        val chorusLastBar = laneBar(4)
        val unlit = colorOf(chorusLastBar)
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val spans = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.spans
        assertEquals(listOf(0, 2), spans.map { it.firstBar })
        assertEquals(listOf(TimeSignature.COMMON_TIME, TimeSignature(3, 4)), spans.map { it.timeSignature })
        assertEquals(listOf(120, 121), spans.map { it.bpm })
        metronome.beat(beatIndex = 2, accompanimentBar = 3)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { colorOf(chorusLastBar) != unlit }
    }

    private fun AppTestScope.chorusTiming() = storedBackingDraft()?.let { ChordProSectionTimings.timingsOf(it).getOrNull(1) }

    private fun AppTestScope.openSheetOf(name: String) {
        val edit = hasContentDescription(text(Res.string.backing_section_edit, name)) and hasClickAction() and !inSheet
        onNode(edit).performScrollTo()
        tap(edit)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(name) and isHeading() and inSheet, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.laneBar(number: Int) = hasContentDescription(string(Res.string.backing_bar, number)) and hasClickAction()

    /** The color [matcher]'s first node is filled with, read off its top edge, clear of its text and rounded corners. */
    private fun AppTestScope.colorOf(matcher: SemanticsMatcher): Color {
        val node = onAllNodes(matcher)[0]
        node.performScrollTo()
        val pixels = node.captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 5]
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val VERSE = "Verse"
        const val CHORUS = "Chorus"
        const val WALTZ = "Waltz"
        const val BOOM_CHUCK = "Boom-chuck"
        val VERSE_TIMING = "120" to "4/4"
        val DRAFT = listOf(
            "{key: G}",
            "{tempo: 120}",
            "{time: 4/4}",
            "{x_campfire_backing: boom-chuck}",
            "{start_of_grid: $VERSE}",
            "| G . . . | C . . . |",
            "{end_of_grid}",
            "{start_of_grid: $CHORUS}",
            "| D . . | G . . |",
            "{end_of_grid}",
        ).joinToString("\n", postfix = "\n")
    }
}
