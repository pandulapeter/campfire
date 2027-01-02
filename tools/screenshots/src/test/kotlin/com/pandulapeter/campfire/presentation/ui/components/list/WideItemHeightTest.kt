/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.ApplyLanguagePreference
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.setlists_choose_songs
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.platform.PlatformImpersonation
import com.pandulapeter.campfire.presentation.ui.screens.setlists.SetlistSummary
import com.pandulapeter.campfire.presentation.ui.screens.setlists.archivedSetlistsToggle
import com.pandulapeter.campfire.presentation.ui.screens.songs.AddSongsHintCard
import com.pandulapeter.campfire.presentation.ui.screens.songs.RandomPicksQuestionCard
import com.pandulapeter.campfire.presentation.ui.screens.songs.christmasCardItem
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import org.jetbrains.compose.resources.painterResource
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the songs and setlists lists show across all their columns, in every language and text size. The fast scroller's
 * column narrows it as it narrows the cards (`SongCardHeightTest`), so it is never lower for that either.
 */
@OptIn(ExperimentalTestApi::class)
internal class WideItemHeightTest {

    @Test
    fun `the Christmas card is never lower beside the fast scroller than without it`() = assertNeverLowerBesideScroller(christmasCard)

    @Test
    fun `the songs list’s other cards are never lower beside the fast scroller than without it`() = assertNeverLowerBesideScroller(songCards)

    /** Theirs names sharing among the ways a song gets in, so it is longer than the desktop's. */
    @Test
    fun `the add songs hint of a phone is never lower beside the fast scroller than without it`() {
        PlatformImpersonation.platform = ImpersonatedPlatform.ANDROID
        try {
            assertNeverLowerBesideScroller(songCards.filterKeys { it == "Add songs hint" })
        } finally {
            PlatformImpersonation.platform = null
        }
    }

    @Test
    fun `the setlists list’s rows are never lower beside the fast scroller than without it`() = assertNeverLowerBesideScroller(setlistRows)

    @Test
    fun `the placeholders with buttons are never lower beside the fast scroller than without it`() =
        assertNeverLowerBesideScroller(placeholders(Placeholder.NO_SONGS, Placeholder.NO_SETLISTS, Placeholder.ERROR))

    @Test
    fun `the placeholders of words alone are never lower beside the fast scroller than without it`() =
        assertNeverLowerBesideScroller(placeholders(Placeholder.ALL_SONGS_HIDDEN, Placeholder.ALL_SETLISTS_HIDDEN, Placeholder.NO_MATCHING_SONGS, Placeholder.NO_MATCHING_SETLISTS))

    @Test
    fun `a setlist’s summary is as tall beside the fast scroller as without it whatever its description says`() =
        assertNeverLowerBesideScroller(summaries, languages = listOf(AppLanguage.ENGLISH))

    @Test
    fun `an item leaving the fast scroller’s room is as wide to the pixel with it and without it at any density`() = runComposeUiTest {
        var density by mutableStateOf(Density(1f))
        var isBesideScroller by mutableStateOf(false)
        var endPadding by mutableStateOf(0.dp)
        var width = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides density) {
                val column = remember(density, isBesideScroller) { FastScrollerColumn(ScrollPosition().also { it.isScrollable = isBesideScroller }, density) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    contentPadding = PaddingValues(end = endPadding).only(end = true, deferredExtraEnd = column.width),
                ) {
                    item { Box(modifier = Modifier.asWideAsBesideFastScroller(column).onSizeChanged { width = it.width }) }
                }
            }
        }
        val different = listOf(1f, 1.3125f, 1.35f, 1.7f, 2.625f, 2.8125f).flatMap { scale ->
            listOf(0.dp, 0.4.dp, 7.dp, 23.3.dp).mapNotNull { padding ->
                density = Density(scale)
                endPadding = padding
                val (without, beside) = listOf(false, true).map { isShown ->
                    isBesideScroller = isShown
                    waitForIdle()
                    width
                }
                "$padding at $scale: $without, beside the scroller $beside".takeIf { without != beside }
            }
        }
        assertEquals("", different.joinToString("\n"), "Items of another width beside the fast scroller")
    }

    private fun assertNeverLowerBesideScroller(
        items: Map<String, LazyGridScope.(FastScrollerColumn) -> Unit>,
        languages: List<AppLanguage> = AppLanguage.entries - AppLanguage.SYSTEM_DEFAULT,
    ) = runComposeUiTest {
        val columns = listOf(false, true).associateWith { isScrollable -> FastScrollerColumn(ScrollPosition().also { it.isScrollable = isScrollable }, Density(1f)) }
        val heights = mutableMapOf<String, Int>()
        var language by mutableStateOf(languages.first())
        var listWidth by mutableIntStateOf(WIDTHS.last())
        var textScale by mutableStateOf(1f)
        var isBesideScroller by mutableStateOf(false)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = textScale)) {
                ApplyLanguagePreference(language)
                CampfireTheme(uiMode = null, themeColor = null, accentColor = null, backgroundWarmth = 0) { _, _, _ ->
                    val column = columns.getValue(isBesideScroller)
                    Column(modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true).requiredWidth(listWidth.dp - column.width())) {
                        items.forEach { (name, content) ->
                            LazyVerticalGrid(
                                modifier = Modifier.heightIn(max = 5_000.dp).onSizeChanged { heights[name] = it.height },
                                columns = GridCells.Fixed(1),
                                content = { content(column) },
                            )
                        }
                    }
                }
            }
        }
        val lower = languages.flatMap { shownLanguage ->
            language = shownLanguage
            TEXT_SCALES.flatMap { scale ->
                textScale = scale
                WIDTHS.flatMap { width ->
                    listWidth = width
                    val (without, beside) = listOf(false, true).map { isShown ->
                        isBesideScroller = isShown
                        waitForIdle()
                        heights.toMap()
                    }
                    without.filter { (name, height) -> beside.getValue(name) < height }
                        .map { (name, height) -> "$name, $shownLanguage, text size $scale, $width dp: $height, beside the scroller ${beside[name]}" }
                }
            }
        }
        assertEquals("", lower.joinToString("\n"), "Items lower beside the fast scroller (${lower.size})")
    }

    private companion object {
        /** Phones from the narrowest up, and around where a card gives its words another share of itself. */
        val WIDTHS = (300..420 step 10) + listOf(480, 560, 620, 640, 800)
        val TEXT_SCALES = listOf(0.85f, 1f, 1.3f, 1.5f, 1.8f, 2f)

        fun item(content: @Composable (FastScrollerColumn) -> Unit): LazyGridScope.(FastScrollerColumn) -> Unit = { column -> item { content(column) } }

        fun placeholders(vararg shown: Placeholder) = shown.associate { placeholder ->
            "Placeholder $placeholder" to item { column ->
                ListPlaceholder(
                    placeholder = placeholder,
                    scrollerColumn = column,
                    onRetry = {},
                    onNewSong = {},
                    onNewSetlist = {},
                    onDemoLibrary = {},
                    onImport = {},
                    onPaste = {},
                )
            }
        }

        val christmasCard: Map<String, LazyGridScope.(FastScrollerColumn) -> Unit> = mapOf(
            "Christmas card" to { column -> christmasCardItem(itemModifier = { Modifier }, scrollerColumn = column, isEnabled = true, onImport = {}, onClose = {}) },
        )

        val songCards = mapOf(
            "Add songs hint" to item { AddSongsHintCard(isEnabled = true, canReadLinks = true, onPaste = {}, onImport = {}, onNewSong = {}) },
            "Add songs hint without links" to item { AddSongsHintCard(isEnabled = true, canReadLinks = false, onPaste = {}, onImport = {}, onNewSong = {}) },
            "Random picks question" to item { RandomPicksQuestionCard(isWidthSettled = false, onKeep = {}, onTurnOff = {}) },
        )

        val setlistRows: Map<String, LazyGridScope.(FastScrollerColumn) -> Unit> = mapOf(
            "Choose songs" to item { ActionListItem(title = stringResource(Res.string.setlists_choose_songs), icon = painterResource(Res.drawable.ic_add), onClick = {}) },
            "Show archived" to { column -> archivedSetlistsToggle(itemModifier = { Modifier }, scrollerColumn = column, isChecked = false, onCheckedChange = {}) },
        )

        /** Every one with a word that is longer than a phone's line, after a few that leave it some of the line before. */
        val summaries: Map<String, LazyGridScope.(FastScrollerColumn) -> Unit> = List(20) { wordCount ->
            (List(wordCount) { "rain" } + "Megszentségteleníthetetlenségeskedéseitekért" + List(wordCount / 2) { "🎸 song" }).joinToString(" ")
        }.associate { description ->
            "Summary with $description" to item { column ->
                SetlistSummary(
                    isAnimated = true,
                    status = null,
                    countdown = "In 12 days",
                    onCountdownClick = {},
                    runningTime = "1 h 12 min",
                    setTimes = "Sets: 32:10 · 39:50",
                    description = description,
                    descriptionAlpha = { 1f },
                    contentPadding = PaddingValues(),
                    scrollerColumn = column,
                    onClick = {},
                    interactionSource = remember { MutableInteractionSource() },
                    pressOrigin = { Offset.Zero },
                    onContextClick = null,
                )
            }
        }
    }
}
