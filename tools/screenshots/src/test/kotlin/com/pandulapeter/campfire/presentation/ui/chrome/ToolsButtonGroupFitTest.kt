/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * The selected tool's name, behind the navigation bar's Tools item, shown whole beside its icon at the smallest phone's
 * width in every language, with every other tool's icon whole beside it; and a wide window's group as it always was.
 */
@OptIn(ExperimentalTestApi::class)
internal class ToolsButtonGroupFitTest {

    @Test
    fun `every tool’s name fits its button at 360dp in every language`() {
        val failures = mutableListOf<String>()
        APP_LANGUAGES.forEach { language ->
            runAppTest(window = TestWindow.PHONE, appearance = TestAppearance(language = language)) {
                val names = tools()
                tap(hasText(string(Res.string.tools)) and hasClickAction())
                names.forEach { name ->
                    tap(toolButton(name))
                    waitForIdle()
                    mainClock.advanceTimeBy(SETTLE_MILLIS)
                    val case = "${language.id}, $name"
                    val selected = button(name)
                    val row = names.map { button(it) }
                    if (!textLayout(hasText(name)).isWhole) failures += "$case: the name is cut."
                    val rowLeft = row.minOf { it.boundsInRoot.left }
                    val rowRight = row.maxOf { it.boundsInRoot.right }
                    if (selected.boundsInRoot.left < rowLeft - TOLERANCE || selected.boundsInRoot.right > rowRight + TOLERANCE) failures += "$case: the button leaves the row."
                    names.filter { it != name }.forEach { other ->
                        val width = button(other).boundsInRoot.width
                        if (width < MIN_UNSELECTED_BUTTON_WIDTH.value - TOLERANCE) failures += "$case: $other is $width wide."
                    }
                }
            }
        }
        if (failures.isNotEmpty()) fail(failures.joinToString(separator = "\n"))
    }

    @Test
    fun `a wide window keeps the selected button two and a half times the others`() = runAppTest(window = TestWindow(width = 560.dp, height = 900.dp)) {
        val names = tools()
        tap(hasText(string(Res.string.tools)) and hasClickAction())
        tap(toolButton(string(Res.string.tuner)))
        waitForIdle()
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        val selected = button(string(Res.string.tuner)).boundsInRoot.width
        val other = button(names.first { it != string(Res.string.tuner) }).boundsInRoot.width
        assertEquals(MIN_SELECTED_BUTTON_WEIGHT, selected / other, 0.02f)
    }

    private fun AppTestScope.tools() =
        listOf(Res.string.metronome, Res.string.tuner, Res.string.backing, Res.string.chords, Res.string.scales).map { string(it) }

    /** The button of the tool [name], the tooltip's anchor around it being of the same width. */
    private fun AppTestScope.button(name: String): SemanticsNode = onNode(toolButton(name)).fetchSemanticsNode()
}

/** A tool's button, which shows its name only while selected and is named by its description otherwise. */
private fun toolButton(name: String) = (hasText(name) or hasContentDescription(name)) and hasClickAction()

private const val SETTLE_MILLIS = 2_000L
private const val TOLERANCE = 0.5f
