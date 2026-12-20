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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_bars
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_sung_matching
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * On a phone a part already played over bars gets new bars of its own chords from its sheet, right under what it is
 * played over: House of the Rising Sun's first verse, played over the hidden Verse grid every verse shares, is given a
 * hidden grid of its own chords, which its sheet then shows picked, the other verses still on Verse; Save writes it, and
 * after a new start the part's sheet still shows it picked.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorNewBarsTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a part played over shared bars gets new bars of its own chords from its sheet`() = runAppTest {
        openVisualPane()
        openPart(VERSE)
        val newBars = hasText(string(Res.string.backing_new_bars)) and hasClickAction() and inSheet
        onNode(newBars).performScrollTo()
        tap(newBars)
        // The new bars are named first, the part's own name offered.
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        val picked = hasText(VERSE) and hasText(string(Res.string.backing_sung_matching)) and isSelected() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(picked).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val save = hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(save).fetchSemanticsNodes().isNotEmpty() }
        val before = songFile().readText()
        tap(save)
        waitForLibrary { songFile().readText() != before }
        val saved = songFile().readText()
        val sungOver = ChordProSungSections.sectionsOf(saved).map { it.sungOver?.name }
        assertEquals(listOf(VERSE) + List(6) { "Verse" } + "Last verse", sungOver, saved)
        val grid = ChordProGrids.gridsOf(ChordProParser.parse(saved)).single { it.label == VERSE }
        assertEquals(true, grid.isHidden, saved)
        assertEquals(listOf("Am", "C", "D", "F", "Am", "C", "E7", "E7", "Am", "C", "D", "F", "Am", "E7", "Am", "Am"), grid.bars.flatMap { bar -> bar.chords.map { it.name } }, saved)

        restart()
        openVisualPane()
        openPart(VERSE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(picked).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.openVisualPane() {
        openEditor()
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Opens the sheet of the lyric part named [title] on the chart, by its pencil; a grid of its name is drawn before it. */
    private fun AppTestScope.openPart(title: String) {
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, title)) and hasClickAction() and !inSheet
        // The chart is a lazy list, which composes a part only once it is scrolled near.
        repeat(MAX_SWIPES) {
            if (onAllNodes(pencil).fetchSemanticsNodes().isEmpty()) {
                onRoot().performTouchInput { swipeUp() }
                waitForIdle()
            }
        }
        onAllNodes(pencil).onLast().performScrollTo()
        onAllNodes(pencil).onLast().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_new_bars)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.songFile() = File(songsFolder, HOUSE_OF_THE_RISING_SUN)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val VERSE = "Verse 1"
        const val MAX_SWIPES = 12
    }
}
