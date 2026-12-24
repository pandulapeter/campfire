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
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The section played on the audience's screen itself, as its pixels have it. */
@OptIn(ExperimentalTestApi::class)
internal class AudienceHighlightScreenTest {

    @Test
    fun `the section played is as bright as before while the rest dims and nothing of the page moves`() = listOf(false, true).forEach { isLight ->
        runSkikoComposeUiTest(size = Size(1920f, 1080f)) {
            val page = AudienceFrame(
                mode = AudienceMode.LYRICS,
                title = "Song",
                accentColor = 0xFF0000,
                isLight = isLight,
                sections = List(2) { AudienceFrame.Section(lines = listOf(AudienceFrame.Line("Some words to sing"))) },
            )
            var frame by mutableStateOf<AudienceFrame?>(page)
            setContent { AudienceScreen(frame = frame) }
            waitForIdle()
            val allBright = strongestInHalves(isLight)
            assertTrue(allBright.all { it.second > 240 }, "$allBright")
            frame = page.copy(playedSections = listOf(1))
            waitForIdle()
            val secondPlayed = strongestInHalves(isLight)
            assertTrue(secondPlayed.first().second in 100..160, "$secondPlayed")
            assertEquals(allBright.last(), secondPlayed.last())
            assertEquals(allBright.map { it.first }, secondPlayed.map { it.first })
            frame = page
            waitForIdle()
            assertEquals(allBright, strongestInHalves(isLight))
        }
    }

    /** The first row with anything on it in the upper and the lower half of the screen, and how far its words are from the background at most. */
    private fun SkikoComposeUiTest.strongestInHalves(isLight: Boolean): List<Pair<Int, Int>> {
        val image = onRoot().captureToImage().toAwtImage()
        fun strengthOf(rows: IntRange) = rows.maxOf { y -> (0 until image.width).maxOf { x -> (image.getRGB(x, y) shr 8 and 0xFF).let { if (isLight) 255 - it else it } } }
        return listOf(0 until image.height / 2, image.height / 2 until image.height).map { half ->
            val strongest = strengthOf(half)
            // By its own strength, as the soft edge of a dimmed letter is fainter than that of a bright one.
            half.first { strengthOf(it..it) > strongest / 4 } to strongest
        }
    }

    @Test
    fun `a page is set and shown however fast its sections go by meanwhile`() = runSkikoComposeUiTest(size = Size(1920f, 1080f)) {
        var frame by mutableStateOf<AudienceFrame?>(null)
        setContent { AudienceScreen(frame = frame) }
        // The fonts are loaded.
        waitForIdle()
        mainClock.autoAdvance = false
        var count = 0
        while (count < MOST_FRAMES && !isAnythingShown(isLookedAt = count % FRAMES_BETWEEN_LOOKS == 0)) {
            frame = SONG.copy(playedSections = listOf(count / FRAMES_PER_SECTION % SECTIONS))
            mainClock.advanceTimeByFrame()
            count++
        }
        assertTrue(count > 2 * FRAMES_PER_SECTION, "The song was set within $count frames, too soon to tell anything.")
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
        const val FRAMES_PER_SECTION = 8
        const val FRAMES_BETWEEN_LOOKS = 5
        val SONG = AudienceFrame(
            mode = AudienceMode.LYRICS_AND_CHORDS,
            title = "Song",
            accentColor = 0xFFB86C,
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
