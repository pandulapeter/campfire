/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_filter
import com.pandulapeter.campfire.presentation.resources.songs_tags
import com.pandulapeter.campfire.presentation.resources.songs_tags_search
import com.pandulapeter.campfire.presentation.resources.songs_filters_show_all
import com.pandulapeter.campfire.presentation.resources.songs_filters_show_less
import com.pandulapeter.campfire.presentation.resources.songs_languages_no_search_results
import com.pandulapeter.campfire.presentation.resources.songs_tags_match_mode_all
import com.pandulapeter.campfire.presentation.resources.songs_tags_match_mode_any
import com.pandulapeter.campfire.presentation.resources.songs_tags_no_search_results
import com.pandulapeter.campfire.presentation.resources.songs_clear
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/** The search field of the filter sheet's tag group, over the demo songs' tags (Demo, Easy, Singalong, and Fingerpicking). */
@OptIn(ExperimentalTestApi::class)
internal class SongFilterSearchTest {

    @Test
    fun `typing into the tag search leaves only the tags spelling it`() = runAppTest {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        onNode(inSheet(hasSetTextAction())).performTextInput("SING")
        waitForIdle()
        onNode(inSheet(hasText("Singalong"))).assertExists()
        onNode(inSheet(hasText("Fingerpicking"))).assertDoesNotExist()
        onNode(inSheet(hasText("Demo"))).assertDoesNotExist()
    }

    @Test
    fun `a tag selected before the search stays in sight, and emptying the search brings every tag back`() = runAppTest {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        tap(inSheet(hasText("Demo")))
        onNode(inSheet(hasSetTextAction())).performTextInput("easy")
        waitForIdle()
        onNode(inSheet(hasText("Easy"))).assertExists()
        onNode(inSheet(hasText("Demo"))).assertExists()
        onNode(inSheet(hasText("Singalong"))).assertDoesNotExist()
        tap(inSheet(hasContentDescription(string(Res.string.songs_clear))))
        onNode(inSheet(hasText("Singalong"))).assertExists()
    }

    @Test
    fun `the tag group's title and search are shown whole at the largest text`() = runAppTest(appearance = TestAppearance(textScale = 2f)) {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        listOf(Res.string.songs_tags, Res.string.songs_tags_search).map { string(it) }.forEach { text ->
            assertTrue(textLayout(inSheet(hasText(text))).isWhole, "\"$text\" is cut short.")
        }
    }

    @Test
    fun `a search no tag matches says so in place of the chips`() = runAppTest {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        onNode(inSheet(hasText(string(Res.string.songs_tags_no_search_results)))).assertDoesNotExist()
        onNode(inSheet(hasSetTextAction())).performTextInput("polka")
        waitForIdle()
        onNode(inSheet(hasText(string(Res.string.songs_tags_no_search_results)))).assertExists()
    }

    @Test
    fun `two tags selected ask whether a song carries any or every one of them, and Every tag leaves the songs carrying both`() =
        runAppTest {
            tap(hasContentDescription(string(Res.string.songs_filter)))
            tap(inSheet(hasText("Singalong")))
            onNode(inSheet(hasText(string(Res.string.songs_tags_match_mode_all)))).assertDoesNotExist()
            tap(inSheet(hasText("Fingerpicking")))
            waitForIdle()
            onNode(outsideSheet(hasText(RISING_SUN_TITLE))).assertExists()
            tap(inSheet(hasText(string(Res.string.songs_tags_match_mode_all))))
            waitUntil { onAllNodes(outsideSheet(hasText(RISING_SUN_TITLE))).fetchSemanticsNodes().isEmpty() }
            tap(inSheet(hasText(string(Res.string.songs_tags_match_mode_any))))
            waitUntil { onAllNodes(outsideSheet(hasText(RISING_SUN_TITLE))).fetchSemanticsNodes().isNotEmpty() }
        }

    @Test
    fun `a library of many tags and languages folds its tags behind Show all, and finds a language by its name`() = runAppTest(
        libraryFiles = MANY_LABELS,
    ) {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        val showAll = inSheet(hasText(string(Res.string.songs_filters_show_all, MANY_LABELS.size + DEMO_TAGS)))
        waitUntil { onAllNodes(showAll).fetchSemanticsNodes().isNotEmpty() }
        tap(showAll)
        waitUntil { onAllNodes(inSheet(hasText(string(Res.string.songs_filters_show_less)))).fetchSemanticsNodes().isNotEmpty() }
        // The languages' own search, under the tags'.
        val languageSearch = onAllNodes(inSheet(hasSetTextAction()))[1]
        languageSearch.performScrollTo()
        languageSearch.performTextInput("hungar")
        waitForIdle()
        onNode(inSheet(hasText(string(Res.string.songs_languages_no_search_results)))).assertDoesNotExist()
        languageSearch.performTextInput("zzz")
        waitUntil { onAllNodes(inSheet(hasText(string(Res.string.songs_languages_no_search_results)))).fetchSemanticsNodes().isNotEmpty() }
    }
}

private const val DEMO_TAGS = 4
private val MANY_LABEL_LANGUAGES = listOf("de", "fr", "hu", "es")
private val MANY_LABELS = (1..40).associate { index ->
    val number = index.toString().padStart(2, '0')
    "songs/campfire_tests-labelled_$number.cho" to (
        "{title: Labelled Song $number}\n{artist: Campfire Tests}\n{tag: Label $number}\n" +
            "{meta: language ${MANY_LABEL_LANGUAGES[index % MANY_LABEL_LANGUAGES.size]}}\n[C]A line to sing\n"
        ).encodeToByteArray()
}

/** [matcher] outside the filter sheet, in the songs list under it. */
private fun outsideSheet(matcher: SemanticsMatcher) = matcher and !hasAnyAncestor(isDialog())

/** [matcher] inside the filter sheet, since the song cards under it show the same tags. */
private fun inSheet(matcher: SemanticsMatcher) = matcher and hasAnyAncestor(isDialog())
