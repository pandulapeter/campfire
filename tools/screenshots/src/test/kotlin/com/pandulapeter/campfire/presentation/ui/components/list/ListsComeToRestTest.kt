/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistExpansion
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The songs and setlists lists over windows of every width, text sizes, and numbers of songs, each in the window a list is
 * likeliest to be restless in: one a few pixels too short for it, where whatever scrolling changes about the cards can make
 * it fit again. Once its animations have had their time, nothing in a list moves.
 */
internal class ListsComeToRestTest {

    @Test
    fun `the songs and the setlists come to rest at every width and text size and with any number of songs`() = runAppTest(
        extraPreferences = mapOf("isRandomPicksEnabled" to JsonPrimitive(false), "isRandomPicksQuestionAnswered" to JsonPrimitive(true)),
    ) {
        val random = Random(SEED)
        val restless = SONG_COUNTS.flatMap { count ->
            writeSongs(count, random)
            restart()
            mainClock.autoAdvance = false
            val found = listOf(CampfireDestination.Songs, CampfireDestination.Setlists).flatMap { screen ->
                runOnIdle { viewModel.navigator.selectTopLevelDestination(screen) }
                List(WINDOWS_PER_LIST) {
                    val width = random.nextInt(320, 1601)
                    val textScale = listOf(0.8f, 1f, 1.3f, 2f, 2f, 2f).random(random)
                    "$screen, $count songs, $width dp wide, text size $textScale".takeIf { isRestless(width, textScale, missing = random.nextInt(1, 5)) }
                }
            }
            // Out of the last list's window first: one restless there never lets the next start's wait for idle end.
            resizeWindow(TestWindow.PHONE.width, TALL.dp)
            mainClock.advanceTimeBy(ANIMATIONS_MILLIS)
            mainClock.autoAdvance = true
            found.filterNotNull()
        }
        assertEquals("", restless.joinToString("\n"), "Lists that never come to rest")
    }

    /**
     * What a list looks like is its content's alone, however quickly it came to it: each hurry narrows a list that scrolls
     * to a few songs, takes that back, and does it again, and the list ends as one opened on those few songs does.
     */
    @Test
    fun `a list narrowed and widened in a hurry ends as one opened on what it shows`() = runAppTest(
        extraPreferences = mapOf("isRandomPicksEnabled" to JsonPrimitive(false), "isRandomPicksQuestionAnswered" to JsonPrimitive(true)),
    ) {
        val random = Random(SEED)
        val different = HURRIES.flatMap { hurry ->
            List(ROUNDS_PER_HURRY) { round ->
                mainClock.autoAdvance = true
                writeSongs(count = random.nextInt(14, 30), random = random, fewCount = random.nextInt(1, 6))
                restart()
                resizeWindow(random.nextInt(320, 1601).dp, random.nextInt(500, 1000).dp)
                val textScale = listOf(1f, 1.3f, 2f).random(random)
                setTextScale(textScale)
                open(hurry.screen)
                hurry.start(this)
                mainClock.autoAdvance = false
                val pauses = List(2) { random.nextLong(0, 1_001) }
                hurriedly { hurry.narrow(this) }
                mainClock.advanceTimeBy(pauses[0])
                hurriedly { hurry.widen(this) }
                mainClock.advanceTimeBy(pauses[1])
                hurriedly { hurry.narrow(this) }
                mainClock.advanceTimeBy(ANIMATIONS_MILLIS * 2)
                val hurried = shape()
                // A setlist tapped while it folds may end open, which is then what it is compared with.
                val expansion = viewModel.setlistsController.setlistExpansion
                mainClock.autoAdvance = true
                restart()
                hurry.openNarrowed(this, expansion)
                val opened = shape()
                "${hurry.name} at $windowSize, text size $textScale, pauses $pauses, round $round: $hurried, opened: $opened".takeIf { hurried != opened }
            }.filterNotNull()
        }
        assertEquals("", different.joinToString("\n"), "Lists that do not look like their content")
    }

    /** Select multiple makes room under the list for its Done button, which a list that all but fills its window then scrolls by. */
    @Test
    fun `a songs list with less room to spare than the Done button takes looks after Done as it did before the selection`() = runAppTest(
        extraPreferences = mapOf("isRandomPicksEnabled" to JsonPrimitive(false), "isRandomPicksQuestionAnswered" to JsonPrimitive(true)),
    ) {
        val random = Random(SEED)
        writeSongs(count = 12, random = random)
        restart()
        open(CampfireDestination.Songs)
        val different = listOf(360, 800, 1_200).flatMap { width ->
            listOf(1f, 2f).flatMap { textScale ->
                listOf(5, 71).mapNotNull { spare ->
                    setTextScale(textScale)
                    resizeWindow(width.dp, TALL.dp)
                    waitForIdle()
                    val end = onNode(hasScrollToIndexAction()).fetchSemanticsNode().children.maxOf { it.boundsInRoot.bottom }
                    resizeWindow(width.dp, (end.roundToInt() + LIST_BOTTOM_PADDING + spare).dp)
                    waitForIdle()
                    val opened = itemBounds()
                    runOnIdle { viewModel.songSelection.start("song_0.cho") }
                    waitForIdle()
                    val selecting = itemBounds()
                    onNode(hasContentDescription(string(Res.string.done), substring = true) and hasClickAction()).performClick()
                    waitForIdle()
                    "$width dp wide, text size $textScale, $spare dp to spare: $opened, after Done: ${itemBounds()}"
                        .takeIf { itemBounds() != opened || selecting == opened }
                }
            }
        }
        assertEquals("", different.joinToString("\n"), "Lists changed by a selection that ended")
    }

    /** How one kind of hurry narrows [screen]'s list and widens it again, and how the list is opened already narrowed. */
    private class Hurry(
        val name: String,
        val screen: CampfireDestination.TopLevel,
        val start: AppTestScope.() -> Unit = {},
        val narrow: AppTestScope.() -> Unit,
        val widen: AppTestScope.() -> Unit,
        val openNarrowed: AppTestScope.(expansion: SetlistExpansion) -> Unit,
    )

    /** Does [change] and waits, in real time, for the list the app works out off its main thread, so that pauses start there. */
    private fun AppTestScope.hurriedly(change: () -> Unit) {
        fun items() = onNode(hasScrollToIndexAction()).fetchSemanticsNode().children.map { it.id }
        val before = items()
        change()
        repeat(MOST_LOOKS_FOR_CHANGE) {
            if (items() != before) return
            Thread.sleep(REAL_LOOK_MILLIS)
            mainClock.advanceTimeByFrame()
        }
    }

    /** Where every item stands where all of them do, and else how far the cards reach, a scrolled list being anywhere. */
    private fun AppTestScope.shape(): List<Rect> {
        val list = onNode(hasScrollToIndexAction()).fetchSemanticsNode()
        val bounds = list.children.map { it.boundsInRoot }.sortedWith(compareBy({ it.top }, { it.left }))
        val fits = list.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() == 0f
        return if (fits) bounds else listOf(Rect(0f, 0f, bounds.maxOf { it.right }, 0f))
    }

    private fun AppTestScope.isRestless(width: Int, textScale: Float, missing: Int): Boolean {
        setTextScale(textScale)
        resizeWindow(width.dp, TALL.dp)
        mainClock.advanceTimeBy(ANIMATIONS_MILLIS)
        val list = onNode(hasScrollToIndexAction()).fetchSemanticsNode()
        val end = list.children.maxOfOrNull { it.boundsInRoot.bottom } ?: return false
        resizeWindow(width.dp, (end.roundToInt() + LIST_BOTTOM_PADDING - missing).dp)
        mainClock.advanceTimeBy(ANIMATIONS_MILLIS)
        return List(LOOKS) {
            mainClock.advanceTimeByFrame()
            itemBounds()
        }.distinct().size > 1
    }

    private fun AppTestScope.itemBounds(): List<Rect> = onNode(hasScrollToIndexAction()).fetchSemanticsNode().children.map { it.boundsInRoot }

    /** A library of [count] songs, the first [fewCount] of them tagged and titled [FEW], and a setlist of all of them. */
    private fun AppTestScope.writeSongs(count: Int, random: Random, fewCount: Int = 0) {
        songsFolder.listFiles().orEmpty().forEach { it.delete() }
        val names = List(count) { index ->
            "song_$index.cho".also { name ->
                val title = TITLES.random(random)
                val lines = listOfNotNull(
                    "{title: $title $index${if (index < fewCount) " $FEW" else ""}}",
                    "{tag: $FEW}".takeIf { index < fewCount },
                    "{artist: ${TITLES.random(random)}}".takeIf { random.nextBoolean() },
                    "{duration: 3:20}".takeIf { random.nextBoolean() },
                    "{time: 6/8}".takeIf { random.nextBoolean() },
                    "{tag: Easy}".takeIf { random.nextInt(4) == 0 },
                    if (random.nextBoolean()) "[Am]Every line" else "Every line",
                )
                File(songsFolder, name).writeText(lines.joinToString("\n"))
            }
        }
        // Folding is offered from two setlists on.
        File(library, "setlists").apply { mkdirs() }.resolve("none.setlist.json").writeText("{\"title\": \"Nothing\", \"description\": \"\", \"isArchived\": false, \"songs\": []}")
        val songs = (names + "$MISSING.cho").joinToString { "{\"file\": \"$it\", \"transposition\": 0}" }
        File(library, "setlists/$SETLIST")
            .writeText("{\"title\": \"$SETLIST_TITLE\", \"description\": \"${(TITLES - LONG_WORD).joinToString(" ")}\", \"isArchived\": false, \"songs\": [$songs]}")
    }

    private companion object {
        const val SEED = 4
        val SONG_COUNTS = listOf(0, 1, 8, 24, 60)
        const val WINDOWS_PER_LIST = 8

        /** A window no list here scrolls in. */
        const val TALL = 12_000

        /** What a list leaves under its last row. */
        const val LIST_BOTTOM_PADDING = 8
        const val ANIMATIONS_MILLIS = 1_500L
        const val LOOKS = 20
        const val ROUNDS_PER_HURRY = 2
        const val MOST_LOOKS_FOR_CHANGE = 100
        const val REAL_LOOK_MILLIS = 5L

        /** On the few songs a hurry narrows the list to, and in no other title. */
        const val FEW = "Zzyzx"

        /** A song the setlist names and the library does not have. */
        const val MISSING = "Sing it louder 🎸🔥 and again, and once more"
        const val SETLIST = "all.setlist.json"
        const val SETLIST_TITLE = "Everything"

        private fun AppTestScope.open(screen: CampfireDestination.TopLevel) {
            runOnIdle { viewModel.navigator.selectTopLevelDestination(screen) }
            waitForIdle()
        }

        private fun AppTestScope.openAfter(screen: CampfireDestination.TopLevel, change: () -> Unit) {
            open(CampfireDestination.Settings)
            runOnIdle(change)
            // The few songs are worked out off the main thread, whatever the clock of the test says.
            Thread.sleep(200)
            open(screen)
        }

        private fun AppTestScope.type(query: String) = runOnIdle { viewModel.songListState.songsSearch.textFieldState.setTextAndPlaceCursorAtEnd(query) }

        private fun AppTestScope.tapSetlist() = onNode(hasText(SETLIST_TITLE) and hasClickAction()).performTouchInput { click() }

        val HURRIES = listOf(
            Hurry(
                name = "A tag filter",
                screen = CampfireDestination.Songs,
                narrow = { runOnIdle { viewModel.songListState.toggleTagFilter(FEW) } },
                widen = { runOnIdle { viewModel.songListState.toggleTagFilter(FEW) } },
                openNarrowed = { openAfter(CampfireDestination.Songs) { viewModel.songListState.toggleTagFilter(FEW) } },
            ),
            Hurry(
                name = "A search",
                screen = CampfireDestination.Songs,
                start = {
                    runOnIdle { viewModel.songListState.songsSearch.open() }
                    waitForIdle()
                },
                narrow = { type(FEW) },
                widen = { type("") },
                openNarrowed = {
                    openAfter(CampfireDestination.Songs) {
                        viewModel.songListState.songsSearch.open()
                        viewModel.songListState.songsSearch.textFieldState.setTextAndPlaceCursorAtEnd(FEW)
                    }
                },
            ),
            Hurry(
                name = "A folded setlist",
                screen = CampfireDestination.Setlists,
                narrow = { tapSetlist() },
                widen = { tapSetlist() },
                openNarrowed = { expansion -> openAfter(CampfireDestination.Setlists) { viewModel.setlistsController.setlistExpansion = expansion } },
            ),
        )

        /**
         * In no description: a word longer than its line starts on the line before it, so a narrower description, whose lines
         * are not counted, can take one line fewer around it.
         */
        const val LONG_WORD = "Megszentségteleníthetetlenségeskedéseitekért"
        val TITLES = listOf(
            "A",
            "House of the Rising Sun",
            "The Long and Winding Road That Never Ends (Live at the Old Town Hall)",
            LONG_WORD,
            "ที่นี่มีเพลงที่ยิ่งใหญ่",
            "सुबह की पहली किरण",
            "한국의 노래",
            "שיר ערב",
            "Χριστὸς ἀνέστη ἐκ νεκρῶν",
            "Sing it louder 🎸🔥 and again",
        )
    }
}
