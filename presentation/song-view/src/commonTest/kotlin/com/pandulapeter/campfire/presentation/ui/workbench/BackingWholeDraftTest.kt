/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas.Area
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BackingWholeDraftTest {

    private val styleText = "{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}"
    private val chartText = "{tempo: 90}\n\n| G |\n"
    private val style = field(Area.STYLE, styleText)
    private val chart = field(Area.CHART, chartText)
    private val activeArea = mutableStateOf(Area.CHART)
    private val whole = TextFieldState(BackingDraftAreas.join(styleText, chartText))

    @Test
    fun `a style line typed at the end of the chart keeps the caret in the whole draft behind it`() = runMirrored {
        typeIn(chart, "{x_campfire_track: kick: x}")
        assertEquals(chart.textFieldState.text.toString().length, whole.text.length - style.textFieldState.text.length - 1)
        assertEquals(TextRange(whole.text.length), whole.selection)
    }

    @Test
    fun `a line typed under a style line in the chart keeps the caret inside the whole draft`() = runMirrored {
        typeIn(chart, "{x_campfire_track: kick: x}\n")
        assertEquals(TextRange(whole.text.length), whole.selection)
        typeIn(chart, "| C |")
        assertEquals(TextRange(whole.text.length), whole.selection)
    }

    @Test
    fun `letters typed or pasted at any place of either field keep the caret in the whole draft behind them`() = runMirrored {
        Area.entries.forEach { area ->
            val field = (if (area == Area.STYLE) style else chart).textFieldState
            val text = field.text.toString()
            activeArea.value = area
            (0..text.length).forEach { offset ->
                listOf(1, 2, 38, 100).forEach { count ->
                    // Ending in a letter nothing else holds, which the caret stands behind.
                    field.edit {
                        replace(0, length, text.substring(0, offset) + "a".repeat(count - 1) + "ő" + text.substring(offset))
                        selection = TextRange(offset + count)
                    }
                    settle()
                    assertEquals(TextRange(whole.text.indexOf("ő") + 1), whole.selection, "$count letters at $offset of $area")
                }
            }
            field.edit { replace(0, length, text) }
            settle()
        }
    }

    @Test
    fun `a chart line typed at the end of the style keeps the caret in the whole draft behind it`() = runMirrored {
        activeArea.value = Area.STYLE
        typeIn(style, "\n| C |")
        val end = whole.text.indexOf("| C |") + "| C |".length
        assertEquals(TextRange(end), whole.selection)
    }

    @Test
    fun `a match selected in the whole draft leaves a line half typed in the other field’s words where it is`() = runMirrored {
        typeIn(chart, "{x_campfire_track: kick: x}")
        val typed = chart.textFieldState.text.toString()
        val match = whole.text.lastIndexOf("kick")
        whole.edit { selection = TextRange(match, match + 4) }
        settle()
        assertEquals(styleText to typed, style.textFieldState.text.toString() to chart.textFieldState.text.toString())
        val inField = typed.lastIndexOf("kick")
        assertEquals(TextRange(inField, inField + 4), chart.textFieldState.selection)
        assertEquals(Area.CHART, activeArea.value)
    }

    @Test
    fun `a style line written into the whole draft lands in the style`() = runMirrored {
        val at = whole.text.indexOf("{x_campfire_end_of_style}")
        val line = "{x_campfire_track: bass: x}\n"
        whole.edit {
            replace(at, at, line)
            selection = TextRange(at + line.length)
        }
        settle()
        assertEquals(styleText.replace("{x_campfire_end", "$line{x_campfire_end"), style.textFieldState.text.toString())
        assertEquals(chartText, chart.textFieldState.text.toString())
        assertEquals(Area.STYLE, activeArea.value)
        assertEquals(TextRange(styleText.indexOf("{x_campfire_end") + line.length), style.textFieldState.selection)
    }

    private fun runMirrored(block: TestScope.() -> Unit) = runTest {
        val mirror = launch { mirrorWholeDraft(whole, style, chart, activeArea) }
        settle()
        block()
        mirror.cancel()
    }

    /** Types [text] at the end of the field, a letter at a time, as a hand does. */
    private fun TestScope.typeIn(field: BackingTextArea, text: String) = text.forEach { letter ->
        field.textFieldState.edit {
            append(letter)
            selection = TextRange(length)
        }
        settle()
    }

    private fun TestScope.settle() = repeat(3) {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun field(area: Area, text: String) = TextFieldState(text).let { state ->
        BackingTextArea(
            area = area,
            textFieldState = state,
            text = mutableStateOf(text),
            fieldFocus = FocusRequester(),
            typingRequest = TypingRequest(fieldFocusRequester = { FocusRequester() }, keyboardController = null),
            scrollState = ScrollState(0),
            horizontalScrollState = ScrollState(0),
        )
    }
}
