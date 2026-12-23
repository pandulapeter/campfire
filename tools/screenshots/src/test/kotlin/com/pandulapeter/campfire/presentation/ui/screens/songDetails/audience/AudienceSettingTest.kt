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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceScreen
import kotlin.test.Test
import kotlin.test.assertTrue

/** A long song set for the audience's screen, a few milliseconds of every frame. */
@OptIn(ExperimentalTestApi::class)
internal class AudienceSettingTest {

    @Test
    fun `a song is set and shown however fast its lines go by meanwhile`() = runSkikoComposeUiTest(size = Size(1920f, 1080f)) {
        var frame by mutableStateOf<AudienceFrame?>(null)
        setContent { AudienceScreen(frame = frame) }
        // The fonts are loaded.
        waitForIdle()
        mainClock.autoAdvance = false
        var count = 0
        while (count < MOST_FRAMES && !isAnythingShown(isLookedAt = count % FRAMES_BETWEEN_LOOKS == 0)) {
            val sung = count / FRAMES_PER_LINE
            frame = SONG.copy(place = AudienceFrame.Place(section = sung / LINES, line = sung % LINES))
            mainClock.advanceTimeByFrame()
            count++
        }
        assertTrue(count > 2 * FRAMES_PER_LINE, "The song was set within $count frames, too soon to tell anything.")
        assertTrue(count < MOST_FRAMES, "Nothing was shown for as long as the song went on.")
    }

    private fun SkikoComposeUiTest.isAnythingShown(isLookedAt: Boolean): Boolean {
        if (!isLookedAt) return false
        val image = onRoot().captureToImage().toAwtImage()
        return (0 until image.height step 4).any { y -> (0 until image.width step 4).any { x -> image.getRGB(x, y) and 0xFFFFFF != 0 } }
    }

    private companion object {
        const val SECTIONS = 150
        const val LINES = 6
        const val MOST_FRAMES = 2_000
        const val FRAMES_PER_LINE = 8
        const val FRAMES_BETWEEN_LOOKS = 5
        val SONG = AudienceFrame(
            mode = AudienceMode.LYRICS_AND_CHORDS,
            title = "Song",
            accentColor = 0xFFB86C,
            view = AudienceView.LINES,
            sections = List(SECTIONS) { section ->
                AudienceFrame.Section(
                    heading = "Verse $section",
                    lines = List(LINES) { line ->
                        AudienceFrame.Line(text = "Some words of line $line in verse $section to be sung", chords = listOf(AudienceFrame.Chord(0, "Am"), AudienceFrame.Chord(14, "G")))
                    },
                )
            },
        )
    }
}
