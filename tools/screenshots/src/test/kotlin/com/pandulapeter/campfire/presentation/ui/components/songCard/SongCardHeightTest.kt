/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songCard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelsOnEverySong
import com.pandulapeter.campfire.presentation.ui.screens.setlists.MissingSongListItem
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Song cards of every mix of details, in every width a list gives them. The fast scroller's column narrows the cards of a
 * list that scrolls, so a card that is lower where it is narrower can make the list fit, which widens it again, for ever.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongCardHeightTest {

    @Test
    fun `a narrower song card is never lower than a wider one`() = runComposeUiTest {
        val cards = generatedCards(Random(SEED))
        val heights = IntArray(cards.size)
        var width by mutableIntStateOf(WIDTHS.last)
        var textScale by mutableStateOf(1f)
        var isWindowNarrow by mutableStateOf(false)
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = textScale),
                LocalWindowInfo provides if (isWindowNarrow) NARROW_WINDOW else WIDE_WINDOW,
            ) {
                CampfireTheme(uiMode = null, themeColor = null, accentColor = null, backgroundWarmth = 0) { _, _, _ ->
                    Column(modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true).requiredWidth(width.dp)) {
                        cards.forEachIndexed { index, card ->
                            Box(modifier = Modifier.onSizeChanged { heights[index] = it.height }) { card.content() }
                        }
                    }
                }
            }
        }
        val lower = TEXT_SCALES.flatMap { scale ->
            listOf(true, false).flatMap { isNarrow ->
                textScale = scale
                isWindowNarrow = isNarrow
                WIDTHS.reversed().filter { !isNarrow || it < NARROW_WINDOW.containerDpSize.width.value }.map { cardWidth ->
                    width = cardWidth
                    waitForIdle()
                    cardWidth to heights.copyOf()
                }.zipWithNext { (_, wider), (narrowWidth, narrower) ->
                    cards.indices.filter { narrower[it] < wider[it] }.map { index ->
                        "$narrowWidth dp, text size $scale, narrow window: $isNarrow, ${wider[index]} to ${narrower[index]}: ${cards[index].name}"
                    }
                }.flatten()
            }
        }
        assertEquals("", lower.joinToString("\n"), "Cards lower than a wider one (${lower.size})")
    }

    private class Card(
        val name: String,
        val content: @Composable () -> Unit,
    )

    private fun generatedCards(random: Random): List<Card> {
        val songs = listOf(null, "C", "F♯m / A♯", LYRICS_ONLY).flatMap { key ->
            listOf(null, 90, 120).flatMap { tempo ->
                listOf(null, 200.seconds, 3_800.seconds).flatMap { duration ->
                    TIMES.map { time -> songCard(random, key, tempo, time, duration) }
                }
            }
        }
        val found = NAMES.map { excerpt -> songCard(random, key = "C", tempo = 120, time = null, duration = null, lyricsExcerpt = excerpt) }
        val missing = NAMES.map { name ->
            Card("missing, $name") {
                MissingSongListItem(index = 3, indexDigits = 2, songFileName = "$name.cho", actions = { Actions(2) })
            }
        }
        return songs + found + missing
    }

    private fun songCard(random: Random, key: String?, tempo: Int?, time: String?, duration: Duration?, lyricsExcerpt: String? = null): Card {
        val song = Song(
            fileName = "song.cho",
            title = NAMES.random(random),
            artist = (NAMES + "").random(random),
            key = key,
            transpose = 0,
            tags = if (random.nextInt(4) == 0) NAMES.shuffled(random).take(3) else emptyList(),
            languages = emptyList(),
            coverArtUrl = null,
            hasChords = key != LYRICS_ONLY,
            canUpdateFileName = false,
            lastModified = 0,
            size = 0,
            time = time,
        )
        val index = random.nextInt(20).takeIf { random.nextBoolean() }
        val hasCover = random.nextBoolean()
        val isArtistShown = random.nextInt(4) != 0
        val isShared = random.nextInt(4) == 0
        val actionCount = random.nextInt(3)
        return Card(
            "${song.title} by ${song.artist}, $key, $tempo, $time, $duration, $lyricsExcerpt, tags: ${song.tags.size}, index: $index, " +
                "cover: $hasCover, artist shown: $isArtistShown, actions: $actionCount",
        ) {
            SongListItem(
                song = song,
                index = index,
                indexDigits = 2,
                key = key.takeIf { song.hasChords },
                tempo = tempo,
                lyricsExcerpt = lyricsExcerpt,
                duration = duration,
                isShared = isShared,
                labelsOnEverySong = LabelsOnEverySong(),
                isArtistShown = isArtistShown,
                coverArtUrl = if (hasCover) "https://example.com/cover.jpg" else null,
                onClick = {},
                actions = if (actionCount == 0) null else ({ Actions(actionCount) }),
            )
        }
    }

    @Composable
    private fun Actions(count: Int) = Row {
        repeat(count) { Box(modifier = Modifier.size(48.dp)) }
    }

    private class Window(override val containerDpSize: DpSize) : WindowInfo {
        override val isWindowFocused = true
    }

    private companion object {
        const val SEED = 7
        val WIDTHS = 200..900 step 7
        val TEXT_SCALES = listOf(0.8f, 1f, 1.3f, 2f)
        val NARROW_WINDOW = Window(DpSize(479.dp, 800.dp))
        val WIDE_WINDOW = Window(DpSize(1_000.dp, 800.dp))
        const val LYRICS_ONLY = "no chords"
        val TIMES = listOf(null, "6/8")
        val NAMES = listOf(
            "A",
            "House of the Rising Sun",
            "The Long and Winding Road That Never Ends (Live at the Old Town Hall)",
            "Megszentségteleníthetetlenségeskedéseitekért",
            "ที่นี่มีเพลงที่ยิ่งใหญ่",
            "Rain ที่นี่มีเพลงที่ยิ่งใหญ่ and more rain than anybody ever saw",
            "The river runs down to the sea सुबह की पहली किरण",
            "한국의 노래",
            "The morning came and Χριστὸς ἀνέστη ἐκ νεκρῶν",
            "Sing it louder 🎸🔥 and again",
            "שיר ערב של כל הלילות שלא נגמרים לעולם",
        )
    }
}
