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

import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_editor_find
import com.pandulapeter.campfire.presentation.resources.song_editor_find_and_replace
import com.pandulapeter.campfire.presentation.resources.song_editor_find_query
import com.pandulapeter.campfire.presentation.resources.song_editor_find_replacement
import com.pandulapeter.campfire.presentation.resources.song_editor_format_bold
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_artist
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tag
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_title
import com.pandulapeter.campfire.presentation.resources.song_editor_replace_all
import com.pandulapeter.campfire.presentation.resources.song_editor_section_grid
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import com.pandulapeter.campfire.presentation.resources.song_editor_show_shortcuts
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Backing screen's Visual / Text choice: Text is the whole draft, its style and its chart, each in a field of the
 * editor's, the choice the device's, kept through a second start; what is typed there is read back in Visual, a run of it
 * one undo step. The fields stand under the editor's Shortcuts rows and is searched by the editor's Find, both reached from the menu.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingTextTest {

    @Test
    fun `Text shows the whole draft in its fields and the choice is kept through a second start`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction() and hasText("{x_campfire_start_of_style:", substring = true)).assertExists()
        onNode(draftField() and hasText(BackingDraftText.STARTING_GRID, substring = true)).assertExists()
        assertTrue(onAllNodes(laneBar(1)).fetchSemanticsNodes().isEmpty(), "Text still shows the Visual side's chord lane.")
        waitForLibrary { storedPreferences()["isBackingTextShown"]?.toString() == "true" }

        restart()
        openBacking()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        tap(viewChoice(Res.string.backing_view_visual))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !isGone(Res.string.backing_style) && onAllNodes(draftField()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a chord typed into a grid is read back in Visual and its run of typing is one undo step`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        val field = onNode(draftField())
        val typed = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        // Two keystrokes in a row, C turned into A and then Am, the way a typist changes a chord. The rest that ends a run
        // of typing is real time on the view model's thread, which a slow machine can let pass between the two, so it is
        // held back until both have landed.
        val draft = viewModel.metronomeController.backingDraft
        draft.isTypingRestAllowed.value = false
        field.performTextReplacement(typed.replace("| C . . .", "| A . . ."))
        field.performTextReplacement(typed.replace("| C . . .", "| Am . . ."))
        waitForLibrary { storedBackingDraft()?.contains("| G . . . | Am . . . |") == true }
        draft.isTypingRestAllowed.value = true

        tap(viewChoice(Res.string.backing_view_visual))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(laneBar(2)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { barChord(2) == "Am" }

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { barChord(2) == "C" }
        waitForLibrary { storedBackingDraft()?.contains(BackingDraftText.STARTING_GRID) == true }
    }

    @Test
    fun `a German H typed in Text is named B as Visual opens so that a B picked there is no B flat`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        onNode(draftField()).performTextReplacement(fieldText(draftField()).replace("| C . . .", "| H . . ."))
        waitForLibrary { storedBackingDraft()?.contains("| G . . . | H . . . |") == true }

        tap(viewChoice(Res.string.backing_view_visual))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(laneBar(2)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { barChord(2) == "B" }
        waitForLibrary { storedBackingDraft()?.contains("| G . . . | B . . . |") == true }
    }

    @Test
    fun `while the loop plays the bar heard is lit behind its text and nothing is lit while typing has not rested`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        val unlit = fieldPixels()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }

        // The grid is the draft's last line, under the style's, so the lowest rows lit are its bar's. The bars of the
        // starting grid are ten characters apart, bar line to bar line, in the field's monospaced letters.
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lowestLitColumns(unlit, fieldPixels()) != null }
        val second = lowestLitColumns(unlit, fieldPixels())!!
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lowestLitColumns(unlit, fieldPixels())?.first != second.first }
        val third = lowestLitColumns(unlit, fieldPixels())!!
        val barWidth = 10 * characterWidth()
        assertTrue(abs(third.first - second.first - barWidth) <= 2f, "The third bar is lit ${third.first - second.first} px after the second, not $barWidth.")
        assertTrue(abs(third.last - second.last - barWidth) <= 2f, "The lit bars are not of one width.")

        // Typed, not yet rested: the field holds text the loop does not play, so nothing is lit, whatever bar is heard.
        val draft = viewModel.metronomeController.backingDraft
        draft.isTypingRestAllowed.value = false
        val field = onNode(draftField())
        field.performTextReplacement(field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.replace("| C . . .", "| Am . . ."))
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitForIdle()
        val typed = fieldPixels()
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitForIdle()
        assertEquals(null, lowestLitColumns(typed, fieldPixels()), "A beat lit the text while typing had not rested.")

        draft.isTypingRestAllowed.value = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { draft.settled.value?.contains("| Am . . .") == true }
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lowestLitColumns(typed, fieldPixels()) != null }
    }

    @Test
    fun `Text has the backing’s Shortcuts rows and its search and a Shortcuts button writes into the draft`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        // Folded at first in a window as small as a phone's, as the editor's are, and unfolded from the menu.
        showShortcuts()
        // Pressed with no field touched: the header lines are the chart's, whichever field last held the caret.
        tap(hasText(string(Res.string.song_editor_insert_key)) and hasClickAction() and !hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { "{key:" in fieldText(draftField()) }
        onNode(tempoShortcut()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        waitForLibrary { storedBackingDraft()?.let { it.occurrencesOf("{key:") == 1 && it.occurrencesOf("{tempo:") == 1 } == true }
        assertEquals(1, fieldText(draftField()).occurrencesOf("{key:"))
        assertEquals(1, fieldText(draftField()).occurrencesOf("{tempo:"))
        assertTrue("{key:" !in fieldText(styleField()) && "{tempo:" !in fieldText(styleField()), "A header line was written into the style's field.")

        openMenuEntry(Res.string.song_editor_find)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `the backing’s Shortcuts leave out what a draft never uses`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        showShortcuts()
        listOf(
            Res.string.song_editor_insert_title,
            Res.string.song_editor_insert_artist,
            Res.string.song_editor_insert_capo,
            Res.string.song_editor_insert_tag,
            Res.string.song_editor_section_tab,
            Res.string.song_editor_format_bold,
            Res.string.song_editor_section_verse,
        ).forEach { dropped ->
            val node = (hasText(string(dropped)) or hasContentDescription(string(dropped))) and hasClickAction()
            assertTrue(onAllNodes(node).fetchSemanticsNodes().isEmpty(), "The backing's Shortcuts offer ${string(dropped)}.")
        }
        listOf(Res.string.song_editor_insert_key, Res.string.song_editor_section_grid, Res.string.backing, Res.string.song_editor_insert_chord).forEach { kept ->
            val node = hasText(string(kept)) and hasClickAction() and !hasAnyAncestor(isPopup())
            assertTrue(onAllNodes(node).fetchSemanticsNodes().isNotEmpty(), "The backing's Shortcuts leave out ${string(kept)}.")
        }
    }

    @Test
    fun `a section’s style line in Chart offers the draft’s own styles`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        showShortcuts()
        val styleName = BackingDraftReading(storedBackingDraftOrStarting()).style!!.name
        val offered = hasText(styleName) and hasClickAction() and !hasAnyAncestor(isPopup())
        assertTrue(onAllNodes(offered).fetchSemanticsNodes().isEmpty(), "The style was offered before the caret was on a style line.")
        val chart = fieldText(draftField()).replace("{start_of_grid}", "{start_of_grid}\n$STYLE_LINE")
        onNode(draftField()).performTextReplacement(chart)
        onNode(draftField()).performTextInputSelection(TextRange(chart.indexOf(STYLE_LINE) + STYLE_LINE.length - 1))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offered).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `Backing’s New style from Chart writes the new style into the Style field`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        showShortcuts()
        onNode(draftField()).performTextInputSelection(TextRange(0))
        waitForIdle()
        // The rows' Backing menu, past the window's edge in a row that scrolls sideways; the screen's own tab is a radio button.
        onNode(hasText(string(Res.string.backing)) and hasClickAction() and !SemanticsMatcher.keyIsDefined(SemanticsProperties.Role)).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        tap(hasText(string(Res.string.backing_new_style)) and hasClickAction() and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText(styleField()).occurrencesOf("{x_campfire_start_of_style:") == 2 }
        assertTrue("{x_campfire_start_of_style:" !in fieldText(draftField()), "A style was written into the chart's field.")
        waitForLibrary { storedBackingDraft()?.let { it.occurrencesOf("{x_campfire_start_of_style:") == 2 && it.occurrencesOf("{x_campfire_style:") == 1 } == true }
    }

    @Test
    fun `Find searches the chart from the style’s field`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        onNode(styleField()).performTextInputSelection(TextRange(0))
        waitForIdle()
        openMenuEntry(Res.string.song_editor_find)
        val query = hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(query).fetchSemanticsNodes().isNotEmpty() }
        onNode(query).performTextReplacement(CHART_ONLY)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val chart = onNode(draftField()).fetchSemanticsNode().config
            val selection = chart[SemanticsProperties.TextSelectionRange]
            !selection.collapsed && chart[SemanticsProperties.EditableText].text.substring(selection.min, selection.max) == CHART_ONLY
        }
    }

    @Test
    fun `Replace all reaches both fields`() = runAppTest {
        openBacking()
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        val styleName = BackingDraftReading(storedBackingDraftOrStarting()).style!!.name
        openMenuEntry(Res.string.song_editor_find_and_replace)
        val query = hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog())
        val replacement = hasSetTextAction() and hasText(string(Res.string.song_editor_find_replacement)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(replacement).fetchSemanticsNodes().isNotEmpty() }
        onNode(query).performTextReplacement(styleName)
        onNode(replacement).performTextReplacement(RENAMED)
        tap(hasText(string(Res.string.song_editor_replace_all)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary {
            storedBackingDraft()?.let { "label=\"$RENAMED\"" in it && "{x_campfire_style: $RENAMED}" in it && !it.contains(styleName, ignoreCase = true) } == true
        }
    }

    @Test
    fun `on a desktop an M typed into a field of Text plays nothing`() = runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS) {
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        onNode(draftField()).performMouseInput { click() }
        waitForIdle()
        // A bare key-down, as the desktop sends one before the event that types the character.
        onRoot().performKeyInput { pressKey(Key.M) }
        waitForIdle()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        assertTrue(metronome.playback.value !is MetronomePlayback.Playing, "An M typed into the draft played the backing.")
    }

    @Test
    fun `on a desktop Space plays and stops the backing and is typed into a field of Text`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onRoot().performKeyInput { pressKey(Key.Spacebar) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        onRoot().performKeyInput { pressKey(Key.Spacebar) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }

        tap(viewChoice(Res.string.backing_view_text))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        onNode(draftField()).performMouseInput { click() }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertTrue(metronome.playback.value !is MetronomePlayback.Playing, "A space typed into the draft played the backing.")
    }

    private fun AppTestScope.openMenuEntry(title: StringResource) {
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        tap(hasText(string(title)) and hasClickAction() and hasAnyAncestor(isPopup()))
    }

    /** Unfolds the Shortcuts rows where a window as small as a phone's starts them folded. */
    private fun AppTestScope.showShortcuts() {
        if (onAllNodes(tempoShortcut()).fetchSemanticsNodes().isEmpty()) openMenuEntry(Res.string.song_editor_show_shortcuts)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tempoShortcut()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.tempoShortcut() = hasText(string(Res.string.song_editor_insert_tempo)) and hasClickAction() and !hasAnyAncestor(isPopup())

    private fun AppTestScope.storedBackingDraftOrStarting() = storedBackingDraft() ?: viewModel.metronomeController.backingDraft.current!!

    private fun AppTestScope.fieldText(field: SemanticsMatcher) = onNode(field).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun String.occurrencesOf(part: String) = windowed(part.length).count { it == part }

    private fun styleField() = hasSetTextAction() and hasText("{x_campfire_start_of_style:", substring = true)

    private fun AppTestScope.fieldPixels() = onNode(draftField()).captureToImage().toPixelMap()

    private fun AppTestScope.characterWidth() = mutableListOf<TextLayoutResult>()
        .also { val _ = onNode(draftField()).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }
        .single().getBoundingBox(0).width

    /**
     * The first and last column of the lowest band of rows where [lit] differs from [before] by more than the caret's few
     * columns, or null where none does: a highlight drawn behind a line.
     */
    private fun lowestLitColumns(before: PixelMap, lit: PixelMap): IntRange? {
        val rows = (0 until lit.height).filter { y -> (0 until lit.width).count { x -> lit[x, y] != before[x, y] } > CARET_COLUMNS }
        val lowest = rows.lastOrNull() ?: return null
        val band = rows.reversed().zipWithNext().takeWhile { (below, above) -> below - above == 1 }.map { it.second } + lowest
        val columns = (0 until lit.width).filter { x -> band.any { y -> lit[x, y] != before[x, y] } }
        return columns.first()..columns.last()
    }

    private fun AppTestScope.laneBar(number: Int) = hasContentDescription(string(Res.string.backing_bar, number)) and hasClickAction()

    private fun AppTestScope.barChord(number: Int) =
        onNode(laneBar(number)).apply { performScrollTo() }.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    /** A segment of the Visual / Text choice, named by its text where the row has room for it, else by its icon. */
    private fun AppTestScope.viewChoice(name: StringResource) = string(name).let { (hasText(it) or hasContentDescription(it)) and hasClickAction() }

    private fun draftField() = hasSetTextAction() and hasText("{start_of_grid", substring = true)

    private fun AppTestScope.isGone(title: StringResource) =
        onAllNodes(hasText(string(title), substring = true)).fetchSemanticsNodes().isEmpty()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CARET_COLUMNS = 4
        const val STYLE_LINE = "{x_campfire_style: }"
        const val RENAMED = "Renamed"

        /** A stretch only the starting grid holds: a bare `C` also matches the style's directive names, the search ignoring case. */
        const val CHART_ONLY = "| C ."
    }
}
