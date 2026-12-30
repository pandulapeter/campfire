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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.resources.visual_add_section_below
import com.pandulapeter.campfire.presentation.resources.visual_edit_source
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What stands under a line of the editor's Visual pane typed into answers the first press on it, by a mouse and by a
 * finger, pressed and released on frames of their own, and so does what stands under a tab or tune typed as written and
 * under a line still empty: what the press takes from the page as it ends the typing leaves its height until it is over,
 * so nothing moves from under it.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualPressTest {

    private val inSheet = hasAnyAncestor(isDialog())

    private val inMenu = hasAnyAncestor(isPopup())

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    @Test
    fun `Add line answers the first press while a line is typed into`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        press(pointer, hasText(string(Res.string.visual_add_line)) and hasClickAction())
        typedLine().performTextInput("New words $pointer")
        assertShown(hasContentDescription("New words $pointer"))
    }

    @Test
    fun `Add here answers the first press while a line is typed into`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        press(pointer, hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inMenu)
        assertShown(hasText(string(Res.string.visual_section)) and hasClickAction() and inMenu)
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `a section’s pencil answers the first press while a line is typed into`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        press(pointer, hasContentDescription(text(Res.string.backing_section_edit, SECOND_SECTION)) and hasClickAction() and !inSheet)
        assertShown(hasText(string(Res.string.visual_add_section_below)) and inSheet)
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `Add backing answers the first press while a line is typed into`() = runPressTest { pointer ->
        val addBacking = hasText(string(Res.string.backing_add)) and hasClickAction() and !inSheet
        startTyping(VERSE_LINE)
        press(pointer, addBacking)
        assertShown(isDialog())
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `a note answers the first press while a line is typed into`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        press(pointer, hasText(NOTE) and hasClickAction() and !inSheet)
        assertShown(hasText(string(Res.string.visual_note)) and inSheet)
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `another line pressed is typed into at the first press`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        press(pointer, hasContentDescription(LAST_LINE), at = { Offset(CHORD_INSET, it.y - CHORD_INSET) })
        typedLine().performTextInput("$pointer ")
        assertShown(hasContentDescription("$pointer $LAST_LINE"))
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertShown(hasContentDescription(LAST_LINE))
        typedLine().performKeyInput { pressKey(Key.Escape) }
        assertTypingEnded()
    }

    @Test
    fun `a section’s pencil answers the first press while a tab above it is typed as written`() = runPressTest(TAB_SONG) { pointer ->
        startTypingAsWritten()
        press(pointer, hasContentDescription(text(Res.string.backing_section_edit, SECOND_SECTION)) and hasClickAction() and !inSheet)
        assertShown(hasText(string(Res.string.visual_add_section_below)) and inSheet)
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `Add line answers the first press while a tune above it is typed as written`() = runPressTest(TUNE_SONG) { pointer ->
        startTypingAsWritten()
        press(pointer, hasText(string(Res.string.visual_add_line)) and hasClickAction())
        typedLine().performTextInput("New words $pointer")
        assertShown(hasContentDescription("New words $pointer"))
    }

    @Test
    fun `a section’s pencil answers the first press while a line above it is still empty`() = runPressTest { pointer ->
        onAllNodes(hasText(string(Res.string.visual_add_line)) and hasClickAction()).onFirst().performTouchInput { click() }
        typedLine()
        waitForIdle()
        press(pointer, hasContentDescription(text(Res.string.backing_section_edit, SECOND_SECTION)) and hasClickAction() and !inSheet)
        assertShown(hasText(string(Res.string.visual_add_section_below)) and inSheet)
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `a press beside everything ends the typing and moves nothing until it is released`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        val heading = hasText(SECOND_SECTION) and !inSheet
        press(pointer, heading)
        assertTypingEnded()
    }

    @Test
    fun `a touch on another line that scrolls the page keeps the typing and the letters typed next`() = runAppPressTest(TestWindow.PHONE) {
        onNode(hasContentDescription(LAST_LINE)).performScrollTo()
        startTyping(LAST_LINE)
        val top = typedLine().fetchSemanticsNode().positionInRoot.y
        scrollFrom(onNode(hasContentDescription(VERSE_LINE)))
        assertTrue(typedLine().fetchSemanticsNode().positionInRoot.y > top, "The page was not scrolled.")
        typedLine().performTextInput("Big ")
        assertShown(hasContentDescription("Big $LAST_LINE"))
    }

    @Test
    fun `a touch on a button that scrolls the page ends the typing and leaves no gap`() = runAppPressTest(TestWindow.PHONE) {
        val addLine = hasText(string(Res.string.visual_add_line)) and hasClickAction()
        onNode(hasContentDescription(LAST_LINE)).performScrollTo()
        val gap = gapUnderVerse(addLine)
        startTyping(VERSE_LINE)
        scrollFrom(belowTypedLine(addLine))
        assertTypingEnded()
        assertEquals(gap, gapUnderVerse(addLine))
    }

    @Test
    fun `a cancelled press ends the typing`() = runAppPressTest {
        val addLine = hasText(string(Res.string.visual_add_line)) and hasClickAction()
        val gap = gapUnderVerse(addLine)
        startTyping(VERSE_LINE)
        belowTypedLine(addLine).performTouchInput { down(center) }
        waitForIdle()
        cancelPointers()
        assertTypingEnded()
        assertEquals(gap, gapUnderVerse(addLine))
    }

    @Test
    fun `Escape ends the typing and takes no click from a button held under the line`() = runPressTest { pointer ->
        startTyping(VERSE_LINE)
        typedLine().performKeyInput { pressKey(Key.Escape) }
        assertTypingEnded()
        startTyping(VERSE_LINE)
        press(pointer, hasContentDescription(text(Res.string.backing_section_edit, SECOND_SECTION)) and hasClickAction() and !inSheet) {
            onRoot().performKeyInput { pressKey(Key.Escape) }
        }
        assertShown(hasText(string(Res.string.visual_add_section_below)) and inSheet)
        assertTypingEnded()
        pressBack()
    }

    @Test
    fun `a button taken away while it is held leaves the typing ended and the next press heard`() = runPressTest { pointer ->
        // The part Undo takes away has an Add line of its own, the last on the page.
        startTyping(LAST_LINE)
        press(pointer, hasText(string(Res.string.visual_add_line)) and hasClickAction())
        typedLine().performTextInput("Gone")
        assertShown(hasContentDescription("Gone"))
        typedLine().performKeyInput { pressKey(Key.Escape) }
        assertTypingEnded()
        startTyping(LAST_LINE)
        val gone = hasContentDescription("Gone")
        pressDown(pointer, belowTypedLine(gone))
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(gone).fetchSemanticsNodes().isEmpty() }
        letGo(pointer)
        assertTypingEnded()
        startTyping(VERSE_LINE)
        typedLine().performKeyInput { pressKey(Key.Escape) }
        assertTypingEnded()
    }

    @Test
    fun `a line takes every letter while a finger of the other hand rests on the page`() = runRestingTest(SONG, otherLine = LAST_LINE) {
        onNode(hasContentDescription(VERSE_WORDS, substring = true)) to { Offset(CHORD_INSET, it.y - CHORD_INSET) }
    }

    @Test
    fun `a tab takes every letter while a finger of the other hand rests on the page`() = runRestingTest(TAB_SONG, otherLine = VERSE_LINE) { onAllNodes(asWritten()).onFirst() to { it / 2f } }

    @Test
    fun `a tune takes every letter while a finger of the other hand rests on the page`() = runRestingTest(TUNE_SONG, otherLine = VERSE_LINE) { onAllNodes(asWritten()).onFirst() to { it / 2f } }

    @Test
    fun `an empty line takes every letter while a finger of the other hand rests on the page`() = runRestingTest(SONG, otherLine = VERSE_LINE) {
        onAllNodes(hasText(string(Res.string.visual_add_line)) and hasClickAction()).onFirst() to { it / 2f }
    }

    @Test
    fun `a line written from an empty one leaves its height to a press by the other hand`() = runAppPressTest {
        restFinger(onNode(hasText(FIRST_SECTION) and !inSheet))
        tapWithOther(onAllNodes(hasText(string(Res.string.visual_add_line)) and hasClickAction()).onFirst())
        typeLetters("Hello")
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, SECOND_SECTION)) and hasClickAction() and !inSheet
        tapWithOther(onNode(pencil))
        assertShown(hasText(string(Res.string.visual_add_section_below)) and inSheet)
        cancelPointers()
        assertTypingEnded()
    }

    /** Where the finger of the other hand rests, from before the typing starts or from after it, and the letters typed meanwhile. */
    private enum class Rest(val letters: String, val isBeforeTyping: Boolean) {
        ON_THE_SONG("Hello", isBeforeTyping = true),
        ON_ANOTHER_LINE("Stone", isBeforeTyping = true),
        ON_ANOTHER_LINE_WHILE_TYPING("Cloud", isBeforeTyping = false),
        ON_THE_FIELD("Birch", isBeforeTyping = false),
    }

    /** Types into the row that a tap on [row], at a place of its size, starts typing into, with a finger at each [Rest]. */
    private fun runRestingTest(
        song: String,
        otherLine: String,
        row: AppTestScope.() -> Pair<SemanticsNodeInteraction, (Offset) -> Offset>,
    ) = runAppPressTest(song = song) {
        Rest.entries.forEach { rest ->
            val rested = {
                when (rest) {
                    Rest.ON_THE_SONG -> onNode(hasText(FIRST_SECTION) and !inSheet)
                    Rest.ON_ANOTHER_LINE, Rest.ON_ANOTHER_LINE_WHILE_TYPING -> onNode(hasContentDescription(otherLine))
                    Rest.ON_THE_FIELD -> typedLine()
                }
            }
            if (rest.isBeforeTyping) restFinger(rested())
            row().let { (node, at) -> tapWithOther(node, at) }
            typedLine()
            if (!rest.isBeforeTyping) restFinger(rested())
            typeLetters(rest.letters)
            val typed = typedLine().fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            assertTrue(rest.letters in typed, "$rest: $typed")
            liftRestingFinger()
            typedLine().performKeyInput { pressKey(Key.Escape) }
            assertTypingEnded()
        }
    }

    private fun AppTestScope.restFinger(node: SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        assertTrue(!bounds.isEmpty, "What the finger is to rest on is not in the window.")
        onRoot().performTouchInput { down(RESTING_FINGER, bounds.center) }
        waitForIdle()
    }

    private fun AppTestScope.tapWithOther(node: SemanticsNodeInteraction, at: (Offset) -> Offset = { it / 2f }) {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        onRoot().performTouchInput { down(TAPPING_FINGER, bounds.topLeft + at(Offset(bounds.width, bounds.height))) }
        waitForIdle()
        onRoot().performTouchInput {
            moveBy(TAPPING_FINGER, Offset(1f, 0f))
            up(TAPPING_FINGER)
        }
        waitForIdle()
    }

    /** Types [letters] one by one, the resting finger never quite still. */
    private fun AppTestScope.typeLetters(letters: String) = letters.forEachIndexed { index, letter ->
        onRoot().performTouchInput { moveBy(RESTING_FINGER, Offset(if (index % 2 == 0) 1f else -1f, 0f)) }
        waitForIdle()
        typedLine().performTextInput(letter.toString())
        waitForIdle()
    }

    /** Ends the resting finger's press with no tap on what it rests on. */
    private fun AppTestScope.liftRestingFinger() {
        cancelPointers()
        // The scene hears nothing of this one, which lets the finger go down again.
        onRoot().performTouchInput { cancel() }
        waitForIdle()
    }

    private fun AppTestScope.scrollFrom(node: SemanticsNodeInteraction) {
        node.performTouchInput {
            down(center)
            repeat(SCROLL_STEPS) { moveBy(Offset(0f, SCROLL_STEP)) }
        }
        waitForIdle()
        onRoot().performTouchInput { up() }
        waitForIdle()
    }

    /** How far under the verse's line [button] stands, however the page is scrolled. */
    private fun AppTestScope.gapUnderVerse(button: SemanticsMatcher) =
        onAllNodes(button).fetchSemanticsNodes().first().positionInRoot.y - onNode(hasContentDescription(VERSE_LINE)).fetchSemanticsNode().positionInRoot.y

    private enum class Pointer { MOUSE, TOUCH }

    /**
     * Presses the first of [matcher] under the line typed into with [pointer], [at] a place of its size, and lets go of it
     * frames later, after [whileHeld]: checks that it has not moved meanwhile.
     */
    private fun AppTestScope.press(
        pointer: Pointer,
        matcher: SemanticsMatcher,
        at: (Offset) -> Offset = { it / 2f },
        whileHeld: () -> Unit = {},
    ) {
        val target = belowTypedLine(matcher)
        val top = target.fetchSemanticsNode().positionInRoot.y
        pressDown(pointer, target, at)
        whileHeld()
        waitForIdle()
        val heldTop = onAllNodes(matcher).fetchSemanticsNodes().minOf { abs(it.positionInRoot.y - top) }
        assertEquals(0f, heldTop, "What is pressed by $pointer moved while it was held.")
        letGo(pointer)
    }

    private fun AppTestScope.pressDown(pointer: Pointer, target: SemanticsNodeInteraction, at: (Offset) -> Offset = { it / 2f }) {
        when (pointer) {
            Pointer.MOUSE -> target.performMouseInput {
                moveTo(at(Offset(width.toFloat(), height.toFloat())))
                press()
            }
            Pointer.TOUCH -> target.performTouchInput { down(at(Offset(width.toFloat(), height.toFloat()))) }
        }
        waitForIdle()
    }

    private fun AppTestScope.letGo(pointer: Pointer) {
        when (pointer) {
            Pointer.MOUSE -> onRoot().performMouseInput {
                release()
                // Out of the window, or a finger could not touch it next.
                exit()
            }
            Pointer.TOUCH -> onRoot().performTouchInput {
                // A finger never holds still, and a button checks at every move that it is still under it.
                moveBy(Offset(1f, 0f))
                up()
            }
        }
        waitForIdle()
    }

    /** The first of [matcher] under the line typed into, scrolled to where it is not in the window. */
    private fun AppTestScope.belowTypedLine(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        val bottom = typedLine().fetchSemanticsNode().boundsInRoot.bottom
        waitForIdle()
        val nodes = onAllNodes(matcher).fetchSemanticsNodes()
        val index = nodes.indices.filter { nodes[it].boundsInRoot.top >= bottom }.minByOrNull { nodes[it].boundsInRoot.top }
        assertTrue(index != null, "Nothing is under the line typed into: ${nodes.map { it.boundsInRoot }} under $bottom.")
        return onAllNodes(matcher)[index]
    }

    /** Starts typing into the line drawn as [line], at the start of its words. */
    private fun AppTestScope.startTyping(line: String) {
        onNode(hasContentDescription(line)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine()
        waitForIdle()
    }

    /** The song's tab or tune, a tap on which types it as written. */
    private fun AppTestScope.asWritten(): SemanticsMatcher {
        val label = string(Res.string.visual_edit_source)
        return SemanticsMatcher("an item typed as written") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }
    }

    /** Starts typing the tab or tune of the song as written. */
    private fun AppTestScope.startTypingAsWritten() {
        assertShown(asWritten())
        onAllNodes(asWritten()).onFirst().performTouchInput { click() }
        typedLine()
        waitForIdle()
    }

    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    private fun AppTestScope.assertShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** No line is typed into any more, nor do the actions of one stand on the page. */
    private fun AppTestScope.assertTypingEnded() {
        val chord = string(Res.string.song_editor_insert_chord)
        val actions = (hasText(chord) or hasContentDescription(chord)) and hasClickAction() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(typedField).fetchSemanticsNodes().isEmpty() && onAllNodes(actions).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun runPressTest(song: String = SONG, block: AppTestScope.(Pointer) -> Unit) =
        runAppPressTest(song = song) { Pointer.entries.forEach { block(it) } }

    private fun runAppPressTest(window: TestWindow = TestWindow.DESKTOP, song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = window,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        assertShown(hasContentDescription(VERSE_LINE))
        scrollPastSongHeading()
        waitForIdle()
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val SCROLL_STEPS = 6
        const val SCROLL_STEP = 12f
        const val TITLE = "Campfire visual press test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_press.cho"
        const val RESTING_FINGER = 0
        const val TAPPING_FINGER = 1
        const val VERSE_WORDS = "aper boat on the river"
        const val VERSE_LINE = "[G]P$VERSE_WORDS"
        const val LAST_LINE = "[C]Drifting down to the sea"
        const val NOTE = "Softly now"
        const val FIRST_SECTION = "First verse"
        const val SECOND_SECTION = "Second verse"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse: $FIRST_SECTION}
            $VERSE_LINE
            {comment: $NOTE}
            {end_of_verse}

            {start_of_verse: $SECOND_SECTION}
            $LAST_LINE
            {end_of_verse}

        """.trimIndent()
        val TAB_SONG = SONG.replace("{comment: $NOTE}", "{comment: $NOTE}\n{start_of_tab}\ne|--0--2--3--|\nB|--1--3--0--|\n{end_of_tab}")
        val TUNE_SONG = SONG.replace("{comment: $NOTE}", "{start_of_abc}\nX:1\nK:G\nGABc|\n{end_of_abc}")
    }
}
