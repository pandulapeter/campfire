/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_details_duration
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.avoidedLabels
import com.pandulapeter.campfire.screenshots.labels
import com.pandulapeter.campfire.screenshots.nodeWithId
import com.pandulapeter.campfire.screenshots.offlineFakes
import com.pandulapeter.campfire.screenshots.openSetlistDetails
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.walkName
import com.pandulapeter.campfire.screenshots.walkTargets
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every button of a screen does what it does whether or not a field there is being typed into: pressed by hand while one is,
 * frames going by before it is let go of, it leaves the app showing what the same press leaves it showing while none is.
 * Each button takes two starts of the app, so a run presses some of a screen's: the first below the field, which are what
 * the end of the typing moves, and others picked by the random walk's seed, which the log names. One in three is held, and
 * one in three is pressed twice in a row.
 *
 * The random walk fails on a press lost so too, but meets one only by chance, in thousands of steps: this test is the guard.
 */
internal class PressWhileTypingTest {

    @Test
    fun `the editor’s Text pane`() = assertButtonsAnswer(open = { openShortSong() }, phonePlatform = ImpersonatedPlatform.IOS)

    @Test
    fun `the editor’s Visual pane`() = assertButtonsAnswer(
        open = {
            openShortSong()
            tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
            waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(LINE).fetchSemanticsNodes().isNotEmpty() }
            onNode(LINE).performScrollTo()
        },
        startTyping = { onNode(LINE).performTouchInput { click(Offset(4f, height - 4f)) } },
    )

    @Test
    fun `the song’s sheet`() = assertButtonsAnswer(open = {
        openSongWithoutTags()
        tap(hasText(SONG, substring = true) and hasClickAction())
        tap(hasText(string(Res.string.song_details_duration), substring = true) and hasClickAction())
    })

    @Test
    fun `the search`() = assertButtonsAnswer(open = { tap(hasContentDescription(string(Res.string.songs_search)) and hasClickAction()) })

    @Test
    fun `the setlist’s sheet`() = assertButtonsAnswer(open = { openSetlistDetails() }, phonePlatform = ImpersonatedPlatform.IOS)

    @Test
    fun `the tuner on a phone on its side`() = assertButtonsAnswer(
        open = {
            runOnIdle { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Tuner) }
            waitForIdle()
        },
        phone = TestWindow.PHONE_ON_ITS_SIDE,
        keyboard = 200.dp,
        phonePlatform = ImpersonatedPlatform.IOS,
    )

    /** @param keyboard How tall the keyboard is that a [phone] has up as a button is pressed, sliding away after the press. */
    private fun assertButtonsAnswer(
        open: AppTestScope.() -> Unit,
        phone: TestWindow = TestWindow.PHONE,
        phonePlatform: ImpersonatedPlatform = ImpersonatedPlatform.ANDROID,
        keyboard: Dp = 0.dp,
        startTyping: AppTestScope.() -> Unit = { onAllNodes(hasSetTextAction()).onFirst().performSemanticsAction(SemanticsActions.RequestFocus) },
    ) {
        val random = Random(checkNotNull(System.getProperty("campfire.randomWalk.seed")) { "Run through Gradle, which passes the seed." }.toLong())
        listOf(PointerType.Mouse, PointerType.Touch).forEach { pointer ->
            val isDesktop = pointer == PointerType.Mouse
            runAppTest(
                window = if (isDesktop) TestWindow.DESKTOP else phone,
                platform = if (isDesktop) ImpersonatedPlatform.WINDOWS else phonePlatform,
                songs = listOf("campfire_tests-a_song_with_a_backing.cho"),
                setlists = listOf(DATED_SETLIST),
                extraFakes = listOf(offlineFakes),
            ) {
                val data = copyData()
                val avoided = avoidedLabels()
                fun buttons() = walkTargets(avoided, setOf(SONG_WITH_TUNE)).filter { SemanticsActions.SetText !in it.config && it.boundsInWindow.width < windowSize.width }
                    .groupBy { it.walkName() }.flatMap { (name, nodes) -> nodes.mapIndexed { index, node -> "$name #$index" to node } }.toMap()
                fun openAnew() {
                    kill(data)
                    open()
                    keyboardHeight = 0.dp
                    waitForIdle()
                }
                openAnew()
                val names = buttons().keys
                startTyping()
                waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { isTyping() }
                waitForIdle()
                val fieldBottom = onAllNodes(hasSetTextAction() and isFocused()).onFirst().fetchSemanticsNode().boundsInWindow.bottom
                val belowField = buttons().filter { (name, node) -> name in names && node.boundsInWindow.top >= fieldBottom }
                    .entries.sortedBy { it.value.boundsInWindow.top }.map { it.key }
                val lost = (belowField.take(PRESSED_BELOW_FIELD) + names.shuffled(random)).distinct().take(PRESSED_BUTTONS).mapIndexedNotNull { index, name ->
                    openAnew()
                    // What it opens typing in is only clicked for comparison, which says nothing of a hold (a tooltip) or a second press.
                    val holds = if (isTyping()) HOLDS_MILLIS.first() else HOLDS_MILLIS[index % HOLDS_MILLIS.size]
                    val clicked = buttons()[name] ?: return@mapIndexedNotNull "$name was there once only"
                    // A screen that opens typing (a search) has no way to stop that leaves the rest as it is.
                    if (isTyping()) onNode(nodeWithId(clicked.id)).performSemanticsAction(SemanticsActions.OnClick) else press(clicked, pointer, holds)
                    waitForIdle()
                    val expected = shown()
                    openAnew()
                    startTyping()
                    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { isTyping() }
                    if (!isDesktop) keyboardHeight = keyboard
                    waitForIdle()
                    val pressed = buttons()[name] ?: return@mapIndexedNotNull null
                    press(pressed, pointer, holds)
                    keyboardHeight = 0.dp
                    try {
                        waitUntil(timeoutMillis = ANSWER_TIMEOUT_MILLIS) { shown() == expected }
                        null
                    } catch (_: ComposeTimeoutException) {
                        val actual = shown()
                        "$name, pressed for $holds ms, lacks ${expected - actual.toSet()} and shows ${actual - expected.toSet()}"
                    }
                }
                assertTrue(lost.isEmpty(), "Pressed by $pointer while a field is typed into:\n${lost.joinToString("\n")}")
            }
        }
    }

    /** A song whose every part, a line of lyrics, grids, and a change of tempo, the window shows. */
    private fun AppTestScope.openShortSong() {
        openSongWithoutTags()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    /** Without tags, one of which would lie under the middle of its row in the list. */
    private fun AppTestScope.openSongWithoutTags() = tap(hasText(SONG) and hasClickAction())

    private fun AppTestScope.isTyping() = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty()

    private fun AppTestScope.press(button: SemanticsNode, pointer: PointerType, holds: List<Long>) {
        holds.forEach { hold(button.boundsInWindow.center, it, pointer, drift = Offset(1f, 0f)) }
        // Out of the window, or the button hovered over would name itself.
        if (pointer == PointerType.Mouse) sendPointer(PointerEventType.Exit, Offset(-1f, -1f), pointer, isPressed = false)
        waitForIdle()
    }

    /** What the app reads as now: every text and state on the screen, but not where the focus is. */
    private fun AppTestScope.shown() = onAllNodes(SemanticsMatcher("anything") { true }).fetchSemanticsNodes().map { node ->
        node.labels() + listOf(
            node.config.getOrNull(SemanticsProperties.ToggleableState),
            node.config.getOrNull(SemanticsProperties.Selected),
            node.config.getOrNull(SemanticsProperties.StateDescription),
        ).mapNotNull { it?.toString() }
    }.filter { it.isNotEmpty() }.map { it.toString() }.sorted()

    private companion object {
        const val SONG = "A Song with a Backing"
        val LINE = hasContentDescription("[C]Every part", substring = true)

        /** Engraved after it is opened, on another thread. */
        const val SONG_WITH_TUNE = "Home on the Range"
        const val PRESSED_BUTTONS = 5
        const val PRESSED_BELOW_FIELD = 3
        /** A press, one held long enough to repeat a stepper or open a menu, and two in a row. */
        val HOLDS_MILLIS = listOf(listOf(100L), listOf(700L), listOf(60L, 60L))
        const val ANSWER_TIMEOUT_MILLIS = 2_000L
    }
}
