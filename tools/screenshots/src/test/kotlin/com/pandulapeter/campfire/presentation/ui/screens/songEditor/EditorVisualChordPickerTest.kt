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

import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere_suggestion
import com.pandulapeter.campfire.presentation.resources.backing_bar_bass
import com.pandulapeter.campfire.presentation.resources.backing_bar_typed_error
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.suggestedChord
import com.pandulapeter.campfire.screenshots.tap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_left
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_right
import androidx.compose.ui.test.assertIsNotEnabled

/**
 * The chord picker of the editor's Visual pane: a place in the second verse offers the first verse's chord there first,
 * and a suggestion tapped writes it and closes the sheet; a slash chord is picked through Bass; a chord is typed by name,
 * Enter writing it, while a name that is no chord is refused.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualChordPickerTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `the second verse offers the first verse’s chord first and a suggestion tapped writes it and closes the sheet`() = runPickerTest {
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        val suggestions = onAllNodes(hasClickAction() and !isSelectable() and inSheet and hasText("⁦", substring = true)).fetchSemanticsNodes()
        assertEquals("G".isolatedLeftToRight(), suggestions.first().config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text)
        tap(suggestedChord("G") and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("[G]$SECOND_VERSE_WORDS"))
    }

    @Test
    fun `the chord sheet stays open and picks as the window is made taller under it`() = runPickerTest {
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        resizeWindow(TALLER_WIDTH.dp, TALLER_HEIGHT.dp)
        waitForIdle()
        tap(suggestedChord("G") and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("[G]$SECOND_VERSE_WORDS"))
    }

    @Test
    fun `on the smallest phone a line stands with its chords above the sheet of one of them`() = runPickerTest(LONG_SONG, window = TestWindow.PHONE) {
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        assertStandsOverSheet(hasContentDescription(SECOND_VERSE_WORDS))
        tap(suggestedChord("G") and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val line = hasContentDescription("[G]$SECOND_VERSE_WORDS")
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertStandsOverSheet(line)
        // What the sheet has no height for is a scroll away.
        onNode(hasSetTextAction() and inSheet).performScrollTo()
    }

    @Test
    fun `on the smallest phone an empty line stands above the sheet of its first chord`() = runPickerTest(LONG_SONG, window = TestWindow.PHONE) {
        val line = hasContentDescription(SECOND_VERSE_WORDS)
        onNode(line).performScrollTo()
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        val typed = hasSetTextAction() and isFocused() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typed).fetchSemanticsNodes().isNotEmpty() }
        onNode(typed).performTextInputSelection(TextRange(1))
        onNode(typed).performKeyInput { pressKey(Key.Enter) }
        tap(hasText(string(Res.string.song_editor_insert_chord)) and hasClickAction() and !inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_chord)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        // The empty line, which has nothing to find it by, ends where the line under it starts.
        val lineEnd = onNode(line and !inSheet).fetchSemanticsNode().positionInRoot.y
        val sheetTop = onNode(hasContentDescription(string(Res.string.close)) and inSheet).fetchSemanticsNode().boundsInRoot.top
        assertTrue(lineEnd <= sheetTop, "The empty line ends at $lineEnd with the sheet from $sheetTop.")
    }

    private fun AppTestScope.assertStandsOverSheet(line: SemanticsMatcher) {
        waitForIdle()
        val bounds = onNode(line and !inSheet).fetchSemanticsNode().boundsInRoot
        val sheetTop = onNode(hasContentDescription(string(Res.string.close)) and inSheet).fetchSemanticsNode().boundsInRoot.top
        val isUnderBar = bounds.top > onNode(hasText(string(Res.string.backing_view_visual)) and !inSheet).fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(isUnderBar && bounds.bottom <= sheetTop, "The line is at $bounds with the sheet from $sheetTop.")
    }

    @Test
    fun `the offer of backing coming with a song’s first chord pushes the line it is added to nowhere`() = runPickerTest(
        song = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$SECOND_VERSE_WORDS\n{end_of_verse}\n",
        window = TestWindow.PHONE,
        drawn = SECOND_VERSE_WORDS,
    ) {
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        tap(pickerChord("G") and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val offer = hasText(string(Res.string.backing_add_everywhere_suggestion))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer).fetchSemanticsNodes().isNotEmpty() }
        val line = onNode(hasContentDescription("[G]$SECOND_VERSE_WORDS")).fetchSemanticsNode().boundsInRoot
        val offered = onNode(offer).fetchSemanticsNode().positionInRoot.y
        assertTrue(offered > line.bottom, "The offer is at $offered over the line at $line.")
    }

    @Test
    fun `the offer of backing stands over the song it came with and at its end once its only chord was taken`() = runPickerTest(
        song = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]$SECOND_VERSE_WORDS\n{end_of_verse}\n",
        window = TestWindow.PHONE,
        drawn = "[G]$SECOND_VERSE_WORDS",
    ) {
        val offer = hasText(string(Res.string.backing_add_everywhere_suggestion))
        val line = hasContentDescription("[G]$SECOND_VERSE_WORDS")
        fun isOfferOver() = onNode(offer).fetchSemanticsNode().positionInRoot.y < onNode(line).fetchSemanticsNode().positionInRoot.y
        assertDrawn(offer)
        assertTrue(isOfferOver(), "The offer the song was opened with is not over it.")
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() && onAllNodes(offer).fetchSemanticsNodes().isEmpty() }
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        tap(pickerChord("G") and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(offer)
        assertTrue(!isOfferOver(), "The offer came over the line the chord was added to.")
    }

    @Test
    fun `wherever a line fits above the least of the chord sheet it shows whole and elsewhere the sheet is as tall as its content`() = listOf(1f, 1.3f).forEach { textScale ->
        (360..640 step 10).forEach { height ->
            runPickerTest(LONG_SONG, window = TestWindow(width = 375.dp, height = height.dp), drawn = null, textScale = textScale) {
                val page = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and !inSheet
                val line = hasContentDescription(SECOND_VERSE_WORDS) and !inSheet
                waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
                    // A line far down a window this short is not there to be scrolled to yet.
                    val isThere = onAllNodes(line).fetchSemanticsNodes().isNotEmpty()
                    if (!isThere) onAllNodes(page).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, SCROLL_STEP) }
                    isThere
                }
                openPlace(line)
                waitForIdle()
                val pageTop = onAllNodes(page).onFirst().fetchSemanticsNode().boundsInRoot.top
                val place = onNode(line).fetchSemanticsNode().let { Rect(it.positionInRoot, it.size.toSize()) }
                val closeTop = onNode(hasContentDescription(string(Res.string.close)) and inSheet).fetchSemanticsNode().boundsInRoot.top
                val contentHeight = onAllNodes(hasScrollAction() and inSheet).fetchSemanticsNodes().maxOf { it.boundsInRoot.height }
                val spare = height - LEAST_SHEET - pageTop - place.height
                val found = "At $height and $textScale: the line at $place under $pageTop, the sheet's button at $closeTop, its content $contentHeight tall."
                if (spare >= SPARE_ROUNDING) assertTrue(place.top >= pageTop && place.bottom <= closeTop, found)
                if (spare < 0) assertTrue(contentHeight > WHOLE_CONTENT, found)
            }
        }
    }

    @Test
    fun `a window too short for a line above the sheet leaves it all of its height until it is turned`() = runPickerTest(LONG_SONG, window = TestWindow.PHONE_ON_ITS_SIDE) {
        // A line far down a window this short is not there to be scrolled to yet.
        val page = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(hasContentDescription(FIRST_VERSE_LINE))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(page).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, SCROLL_STEP) }
            onAllNodes(hasContentDescription(SECOND_VERSE_WORDS)).fetchSemanticsNodes().isNotEmpty()
        }
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        waitForIdle()
        // Its height rather than its place, since the renderer keeps a dialog where the window's size before put it.
        val contentHeight = { onAllNodes(hasScrollAction() and inSheet).fetchSemanticsNodes().maxOf { it.boundsInRoot.height } }
        assertTrue(contentHeight() > LEAST_CONTENT, "The sheet shows ${contentHeight()} of its content.")
        resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height)
        waitForIdle()
        val lineEnd = onNode(hasContentDescription(SECOND_VERSE_WORDS) and !inSheet).fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(contentHeight() < TestWindow.PHONE.height.value - lineEnd, "The sheet shows ${contentHeight()} of its content under a line ending at $lineEnd.")
    }

    @Test
    fun `a song’s first chord is suggested and written by one press on it`() = runPickerTest(
        song = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$SECOND_VERSE_WORDS\n{end_of_verse}\n",
        window = TestWindow.PHONE,
        drawn = SECOND_VERSE_WORDS,
    ) {
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        tap(suggestedChord("G") and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("[G]$SECOND_VERSE_WORDS"))
    }

    @Test
    fun `the page goes back to where it stood once the chord sheet has closed with nothing changed`() = assertPageGoesBack { pressBack() }

    @Test
    fun `the page goes back to where it stood once the chord sheet has closed with a chord added`() = assertPageGoesBack {
        tap(suggestedChord("G") and inSheet)
        assertDrawn(hasContentDescription("[G]$SECOND_VERSE_WORDS"))
    }

    /**
     * Opens the chord sheet low on the page, which scrolls it, and checks that [close] takes it back, as the line above the
     * part the sheet is open in tells: the part itself may grow with its first chord.
     */
    private fun assertPageGoesBack(close: AppTestScope.() -> Unit) = runPickerTest(LONG_SONG) {
        val line = hasContentDescription(SECOND_VERSE_WORDS)
        onNode(line).performScrollTo()
        waitForIdle()
        val topOfLineAbove = { onNode(hasContentDescription(CHORUS_LINE)).fetchSemanticsNode().positionInRoot.y }
        val top = topOfLineAbove()
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { topOfLineAbove() < top - MOVED }
        close()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertEquals(top, topOfLineAbove(), absoluteTolerance = 1f)
    }

    @Test
    fun `a chord is moved by a letter from its sheet`() = runPickerTest {
        val (left, right) = listOf(Res.string.visual_chord_move_left, Res.string.visual_chord_move_right).map { hasText(text(it, "G")) and hasClickAction() and inSheet }
        onNode(hasContentDescription(FIRST_VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(right)
        assertDrawn(hasContentDescription("P[G]aper boat on the [Em]river"))
        tap(right)
        assertDrawn(hasContentDescription("Pa[G]per boat on the [Em]river"))
        repeat(2) { tap(left) }
        assertDrawn(hasContentDescription(FIRST_VERSE_LINE))
        onNode(left).assertIsNotEnabled()
    }

    @Test
    fun `the chord its sheet is open on is marked and the mark follows it as it is moved`() = runPickerTest {
        assertEquals(0, longestMarkedRun().count(), "A chord is marked with no sheet open.")
        onNode(hasContentDescription(FIRST_VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        val right = hasText(text(Res.string.visual_chord_move_right, "G")) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(right).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val opened = longestMarkedRun(FIRST_VERSE_LINE)
        assertTrue(!opened.isEmpty() && opened.first <= 0, "The chord at the line's start is not marked: $opened")
        repeat(2) { tap(right) }
        val movedLine = "Pa[G]per boat on the [Em]river"
        assertDrawn(hasContentDescription(movedLine))
        waitForIdle()
        val moved = longestMarkedRun(movedLine)
        assertTrue(moved.first > opened.first + MARK_MOVED && moved.count() in opened.count() - 1..opened.count() + 1, "The mark went from $opened to $moved.")
    }

    @Test
    fun `the mark of a chord on a background stands clear of it and leaves its name as bright as another one`() = runPickerTest(preferences = mapOf("areChordBackgroundsShown" to JsonPrimitive(true))) {
        onNode(hasContentDescription(FIRST_VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val rows = chordRows(FIRST_VERSE_LINE)
        val row = rows[rows.size / 2]
        val page = row.last()
        val (marked, other) = row.runsApartFrom(page).let { it.first() to it.last() }
        val background = row.slice(other).groupingBy { it }.eachCount().maxBy { it.value }.key
        // From the outline's side inwards: the gap, blended with what it lies between, then the chord's own background.
        val inwards = row.drop(row.indexOf(background)).dropWhile { it == background }
        assertTrue(inwards.first().distanceTo(page) < inwards.first().distanceTo(background), "No page is seen between the outline and the background.")
        assertTrue(background in inwards.take(GAP_WIDTH), "The gap is wider than a sliver.")
        val (markedName, otherName) = listOf(marked.first..other.first - 1, other).map { place -> rows.flatMap { it.slice(place) }.maxOf { it.luminance() } }
        assertEquals(otherName, markedName, absoluteTolerance = 0.01f, "The marked chord's name is dulled.")
    }

    @Test
    fun `no other chord is marked while the sheet of a removed one slides out`() = runPickerTest {
        onNode(hasContentDescription(FIRST_VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        val remove = hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(remove).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(remove).performClick()
        repeat(FRAMES_INTO_CLOSING) { mainClock.advanceTimeByFrame() }
        val marked = runWithoutImplicitWait { longestMarkedRun("Paper boat on the [Em]river") }
        val isSheetShown = onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty()
        mainClock.autoAdvance = true
        assertTrue(isSheetShown, "The sheet has closed before the line was looked at.")
        assertEquals(0, marked.count(), "The chord after the one removed is marked: $marked")
    }

    private fun Color.distanceTo(other: Color) = abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue)

    /**
     * The pixels of the chord row of the line [line], from the line's start, that the mark around a chord covers: the
     * longest run at any height of it differing from the row's empty end, longer than any stroke of a chord's own letters,
     * or none.
     */
    private fun AppTestScope.longestMarkedRun(line: String = FIRST_VERSE_LINE): IntRange {
        val longest = chordRows(line).flatMap { row -> row.runsApartFrom(row.last()) }.maxByOrNull { it.count() } ?: IntRange.EMPTY
        return if (longest.count() < MARK_WIDTH) IntRange.EMPTY else longest.first - MARK_ROOM..longest.last - MARK_ROOM
    }

    /** The colors of the upper half of the line [line], where its chords stand over its words, from [MARK_ROOM] before its start. */
    private fun AppTestScope.chordRows(line: String): List<List<Color>> {
        val bounds = onNode(hasContentDescription(line) and !inSheet).fetchSemanticsNode().boundsInRoot
        val pixels = captureWindow().toPixelMap(
            startX = bounds.left.roundToInt() - MARK_ROOM,
            startY = bounds.top.roundToInt(),
            width = bounds.width.roundToInt(),
            height = bounds.height.roundToInt() / 2,
        )
        return List(pixels.height) { y -> List(pixels.width) { x -> pixels[x, y] } }
    }

    /** Where these pixels of a row differ from [empty], each run of them on its own. */
    private fun List<Color>.runsApartFrom(empty: Color): List<IntRange> {
        val starts = indices.filter { this[it] != empty && getOrNull(it - 1).let { before -> before == null || before == empty } }
        return starts.map { start -> start until ((start until size).firstOrNull { this[it] == empty } ?: size) }
    }

    @Test
    fun `a chord sheet closing after Remove moves no other chord`() = assertMovesNothingClosing(left = "Paper boat on the [Em]river") {
        onNode(hasContentDescription(string(Res.string.song_file_remove)) and inSheet).performClick()
    }

    @Test
    fun `a chord sheet closing with nothing changed moves no chord`() = assertMovesNothingClosing(left = FIRST_VERSE_LINE) { pressBack() }

    /** Presses Move right twice as the sheet of the first chord slides out after [close], which is to leave the line [left]. */
    private fun assertMovesNothingClosing(left: String, close: AppTestScope.() -> Unit) = runPickerTest {
        onNode(hasContentDescription(FIRST_VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        val moveRight = hasText(text(Res.string.visual_chord_move_right, "G")) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(moveRight).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        whileClosing(close) {
            repeat(2) {
                onNode(moveRight).performSemanticsAction(SemanticsActions.OnClick)
                mainClock.advanceTimeByFrame()
            }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription(left))
    }

    @Test
    fun `a slash chord is picked through Bass`() = runPickerTest {
        onNode(hasContentDescription(FIRST_VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(hasText(string(Res.string.backing_bar_bass)) and hasClickAction() and inSheet)
        // The roots come first, so the second B is the bass's.
        onAllNodes(pickerChord("B") and inSheet)[1].performScrollTo()
        onAllNodes(pickerChord("B") and inSheet)[1].performTouchInput { click() }
        assertDrawn(hasContentDescription(FIRST_VERSE_LINE.replace("[G]", "[G/B]")))
    }

    @Test
    fun `a chord is typed by name and a name that is no chord is refused`() = runPickerTest {
        openPlace(hasContentDescription(SECOND_VERSE_WORDS))
        val field = hasSetTextAction() and inSheet
        onNode(field).performScrollTo()
        onNode(field).performTextInput("nope")
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_bar_typed_error)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextInput("7")
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_bar_typed_error)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        clearAndType(field, "am7")
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("[Am7]$SECOND_VERSE_WORDS"))
    }

    private fun AppTestScope.clearAndType(field: SemanticsMatcher, text: String) {
        onNode(field).performKeyInput { repeat(FIELD_CLEARING_PRESSES) { pressKey(Key.Backspace) } }
        onNode(field).performTextInput(text)
    }

    /** Opens Add chord at the start of the line [line] finds, over its chord row. */
    private fun AppTestScope.openPlace(line: SemanticsMatcher) {
        onNode(line).performScrollTo()
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_chord)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private fun runPickerTest(song: String = SONG, preferences: Map<String, JsonElement> = emptyMap(), window: TestWindow = TestWindow.DESKTOP, drawn: String? = FIRST_VERSE_LINE, textScale: Float = 1f, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = window,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = preferences,
        appearance = TestAppearance(textScale = textScale),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        if (drawn != null) assertDrawn(hasContentDescription(drawn))
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val TALLER_WIDTH = 800
        const val TALLER_HEIGHT = 1000
        const val FIELD_CLEARING_PRESSES = 8
        const val TITLE = "Campfire picker test"
        const val SONG_PATH = "songs/campfire_tests-editor_picker.cho"
        const val FIRST_VERSE_LINE = "[G]Paper boat on the [Em]river"
        const val CHORUS_LINE = "[C]Hold on to the [D]ember"
        const val SECOND_VERSE_WORDS = "Lanterns on the water"

        /** How far the page is seen to move for the sheet at least. */
        const val MOVED = 50f

        /** How far before a line's start its chord row is looked at (inside its backdrop), and how a chord's mark is told from its letters there. */
        const val MARK_ROOM = 5
        const val MARK_WIDTH = 15
        const val GAP_WIDTH = 4
        const val FRAMES_INTO_CLOSING = 4
        const val MARK_MOVED = 8
        val LONG_SONG by lazy { SONG + (1..40).joinToString("\n", prefix = "\n{start_of_bridge}\n", postfix = "\n{end_of_bridge}\n") { "Ember number $it" } }

        const val SCROLL_STEP = 40f

        /** More than a sheet squeezed for a line above it is left with at the least. */
        const val LEAST_CONTENT = 220f

        /** What the sheet takes of the window at the least it is squeezed to, and nearly all of its content at any text size. */
        const val LEAST_SHEET = 219f
        const val WHOLE_CONTENT = 300f

        /** How much more than its height a line may need to be given its room. */
        const val SPARE_ROUNDING = 4f

        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $FIRST_VERSE_LINE
            {end_of_verse}

            {start_of_chorus}
            $CHORUS_LINE
            {end_of_chorus}

            {start_of_verse}
            $SECOND_VERSE_WORDS
            {end_of_verse}

        """.trimIndent()
    }
}
