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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_tags_manage
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_filter
import com.pandulapeter.campfire.presentation.resources.songs_filter_active
import com.pandulapeter.campfire.presentation.resources.songs_languages_none
import com.pandulapeter.campfire.presentation.resources.songs_tags_none
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The filter for the songs still to be tagged, worked through as a reader with untagged songs does. */
@OptIn(ExperimentalTestApi::class)
internal class SongsWithoutTagsTest {

    @Test
    fun `songs tagged one by one leave the No tags list, and the last one brings the whole library back`() = runAppTest(
        libraryFiles = mapOf(fileOf(FIRST) to untagged(FIRST), fileOf(SECOND) to untagged(SECOND)),
    ) {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        tap(noTagsChip(songCount = 2))
        pressBack()
        waitUntil { !isListed(RISING_SUN_TITLE) }
        assertTrue(isListed(FIRST) && isListed(SECOND))

        tagFromItsMenu(FIRST)
        waitUntil { !isListed(FIRST) }
        assertTrue(isListed(SECOND))
        tap(hasContentDescription(string(Res.string.songs_filter_active)))
        onNode(noTagsChip(songCount = 1)).assertExists()
        pressBack()

        tagFromItsMenu(SECOND)
        waitUntil { isListed(RISING_SUN_TITLE) && isListed(FIRST) && isListed(SECOND) }
        waitUntil { onAllNodes(hasContentDescription(string(Res.string.songs_filter))).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasContentDescription(string(Res.string.songs_filter_active))).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.songs_filter)))
        onNode(hasText(string(Res.string.songs_tags_none)) and hasAnyAncestor(isDialog())).assertDoesNotExist()
    }

    @Test
    fun `No tags and No language are in sight whole under many tags, in large text and from right to left`() {
        listOf(AppLanguage.ENGLISH, AppLanguage.GREEK, AppLanguage.HEBREW).forEach { language ->
            runAppTest(
                window = TestWindow.PHONE,
                appearance = TestAppearance(language = language, textScale = 2f),
                libraryFiles = (1..40).associate { fileOf("Tagged $it") to tagged("Tagged $it", tag = "Label $it") } + (fileOf(FIRST) to bare(FIRST)),
            ) {
                tap(hasContentDescription(string(Res.string.songs_filter)))
                listOf(Res.string.songs_tags_none, Res.string.songs_languages_none).forEach { label ->
                    val chip = onNode(hasText(string(label)) and hasClickAction() and hasAnyAncestor(isDialog()))
                    chip.performScrollTo()
                    val bounds = chip.fetchSemanticsNode().boundsInRoot
                    assertTrue(bounds.left >= 0f && bounds.right <= windowSize.width, "$language: ${string(label)} at $bounds")
                    val text = textLayout(hasText(string(label)) and hasAnyAncestor(isDialog()) and !hasClickAction())
                    assertTrue(text.isWhole, "$language: ${string(label)} is cut off")
                }
            }
        }
    }

    private fun AppTestScope.isListed(title: String) = onAllNodes(hasText(title) and !hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()

    /** The sheet's chip, which reads its label and its count as one. */
    private fun AppTestScope.noTagsChip(songCount: Int): SemanticsMatcher =
        hasText(string(Res.string.songs_tags_none)) and hasText(songCount.toString()) and hasAnyAncestor(isDialog())

    private fun AppTestScope.tagFromItsMenu(title: String) {
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(title)))
        tap(hasText(string(Res.string.song_details_tags_manage)) and hasClickAction())
        tap(hasText("Easy") and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { "{tag: Easy}" in File(library, fileOf(title)).readText() }
        pressBack()
    }

    private companion object {
        const val FIRST = "Apple Orchard"
        const val SECOND = "Birch Grove"

        fun fileOf(title: String) = "songs/campfire_tests-${title.lowercase().replace(' ', '_')}.cho"

        fun bare(title: String) = "{title: $title}\n{artist: Campfire Tests}\n[C]A line to sing\n".encodeToByteArray()

        fun untagged(title: String) = "{title: $title}\n{artist: Campfire Tests}\n{meta: language en}\n[C]A line to sing\n".encodeToByteArray()

        fun tagged(title: String, tag: String) =
            "{title: $title}\n{artist: Campfire Tests}\n{tag: $tag}\n{meta: language en}\n[C]A line to sing\n".encodeToByteArray()
    }
}
