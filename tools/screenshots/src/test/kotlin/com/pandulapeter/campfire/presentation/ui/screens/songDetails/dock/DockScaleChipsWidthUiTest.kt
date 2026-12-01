/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.LocalizedStrings
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.settings_language_choose
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.settings_scale_suggestions
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.components.preferences.nameResource
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.unclippedBounds
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The width of the song's scale chips the dock weighs against the room between its controls, measured as text before
 * they are drawn: the laid-out one within a dp in a language of short names and one of long ones; a switch bringing them
 * staged once, straight to where they go; and a width left stale by a language changed elsewhere snapped on opening.
 */
@OptIn(ExperimentalTestApi::class)
internal class DockScaleChipsWidthUiTest {

    @Test
    fun `the measured width of the scale chips is the laid-out one`() = runAppTest(extraPreferences = WITHOUT_DIAGRAMS_OR_CARD) {
        assertWidthDecidesTheRow()
    }

    @Test
    fun `the measured width of the scale chips is the laid-out one in a language of long scale names`() = runAppTest(
        extraPreferences = WITHOUT_DIAGRAMS_OR_CARD,
        appearance = TestAppearance(language = AppLanguage.GERMAN),
    ) {
        assertWidthDecidesTheRow()
    }

    @Test
    fun `turning Scale suggestions on stages once, straight to where the chips go`() = runAppTest(
        extraPreferences = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false), "areScaleSuggestionsEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction())
        val switch = hasText(string(Res.string.settings_scale_suggestions))
        onNode(switch).performScrollTo()
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(switch).performTouchInput { click() }
        var dockTop = dockTop()
        repeat(SWITCH_FRAMES) { frame ->
            mainClock.advanceTimeByFrame()
            val tempoChip = tempoChip()
            scaleItems().forEach { item ->
                val centre = item.unclippedBounds().center.y
                assertTrue(
                    centre < tempoChip.top || centre > tempoChip.bottom,
                    "On frame $frame a scale chip at ${item.unclippedBounds()} stands in the row of the tempo chip at $tempoChip.",
                )
            }
            val top = dockTop()
            assertTrue(abs(top - dockTop) <= MAX_DOCK_STEP, "On frame $frame the dock's top jumped from $dockTop to $top.")
            dockTop = top
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertScalesOwnRow()
    }

    @Test
    fun `a width a language left stale snaps on opening rather than staging a change`() = runAppTest(extraPreferences = WITHOUT_DIAGRAMS_OR_CARD) {
        openSong()
        waitForIdle()
        val englishWidth = laidOutWidth()
        val room = roomBetweenControls()
        pressBack()
        switchLanguage(from = ENGLISH, to = AppLanguage.GERMAN)
        tap(tab(LocalizedStrings.get(Res.string.songs, GERMAN)))
        openSong()
        waitForIdle()
        val germanWidth = laidOutWidth()
        assertTrue(abs(germanWidth - englishWidth) >= 2f, "The scale chips are $englishWidth wide in English and $germanWidth in German.")
        pressBack()
        switchLanguage(from = GERMAN, to = AppLanguage.ENGLISH)
        // A room between the two widths: the German width the song was last measured with says the opposite of the English one.
        val window = TestWindow.PHONE.width.value + (englishWidth + germanWidth) / 2f - room
        resizeWindow(window.roundToInt().dp, TestWindow.PHONE.height)
        tap(tab(string(Res.string.songs)))
        val fits = englishWidth < germanWidth
        mainClock.autoAdvance = false
        onNode(hasText(RISING_SUN_TITLE) and hasClickAction()).performTouchInput { click() }
        var framesWithChips = 0
        repeat(OPENING_FRAMES) { frame ->
            mainClock.advanceTimeByFrame()
            val items = scaleItems()
            if (items.isEmpty()) return@repeat
            framesWithChips++
            // The frame the page hands up its scales may still be laid out by the guess; the next one is by the width.
            if (framesWithChips < 2) return@repeat
            val tempoChip = tempoChip()
            val centre = items.first().unclippedBounds().center.y
            assertTrue(
                if (fits) centre >= tempoChip.top && centre <= tempoChip.bottom else centre < tempoChip.top,
                "On frame $frame the scale chips at ${items.first().unclippedBounds()} are not where their width puts them by the tempo chip at $tempoChip.",
            )
        }
        assertTrue(framesWithChips >= 2, "The song's scale chips never showed.")
        mainClock.autoAdvance = true
    }

    /**
     * Narrows the window so the room between the controls is a dp wider than the chips are laid out, which keeps them in
     * the tempo chip's row, and then a dp narrower, which gives them a row of their own: only a width measured within a dp
     * of the laid-out one does both.
     */
    private fun AppTestScope.assertWidthDecidesTheRow() {
        openSong()
        waitForIdle()
        val width = laidOutWidth()
        val windowWidth = TestWindow.PHONE.width.value - roomBetweenControls()
        resizeWindow((windowWidth + width + 1f).roundToInt().dp, TestWindow.PHONE.height)
        waitForIdle()
        val tempoChip = tempoChip()
        val centre = scaleItems().first().unclippedBounds().center.y
        assertTrue(centre >= tempoChip.top && centre <= tempoChip.bottom, "Scale chips $width wide do not stand beside the tempo chip at $tempoChip.")
        resizeWindow((windowWidth + width - 1f).roundToInt().dp, TestWindow.PHONE.height)
        waitForIdle()
        assertScalesOwnRow()
    }

    private fun AppTestScope.assertScalesOwnRow() {
        val tempoChip = tempoChip()
        val chips = scaleItems().first().unclippedBounds()
        assertTrue(chips.center.y < tempoChip.top, "The scale chips at $chips do not stand on a row of their own over the tempo chip at $tempoChip.")
    }

    /** The room between the row's start and the tempo chip in a window [TestWindow.PHONE] wide, the gap before the chip taken. */
    private fun AppTestScope.roomBetweenControls(): Float {
        val start = scaleItems().first().unclippedBounds().left
        return tempoChip().left - DOCK_ITEM_GAP.value - start
    }

    /** How wide the scale chips are laid out in one line, their first one's start to their last one's end. */
    private fun AppTestScope.laidOutWidth(): Float {
        val items = scaleItems()
        return items.last().unclippedBounds().right - items.first().unclippedBounds().left
    }

    /** The titles and chips of the dock's row of scale suggestions, the one row scrolling sideways with a title in it. */
    private fun AppTestScope.scaleItems(): List<SemanticsNode> = onAllNodes(SCALE_ROW).fetchSemanticsNodes().firstOrNull()?.children.orEmpty()

    /** Where the song's pages end, which is where the dock under them starts. */
    private fun AppTestScope.dockTop() = onNode(SONG_PAGER).fetchSemanticsNode().boundsInRoot.bottom

    /** Picks [to] on Settings' General tab, read in the language [from] the app is in. */
    private fun AppTestScope.switchLanguage(from: AppLocale, to: AppLanguage) {
        tap(tab(LocalizedStrings.get(Res.string.settings, from)))
        val generalTab = tab(LocalizedStrings.get(Res.string.settings_general, from))
        onNode(generalTab).performScrollTo()
        tap(generalTab)
        val chooser = clickLabelled(LocalizedStrings.get(Res.string.settings_language_choose, from))
        onNode(chooser).performScrollTo()
        tap(chooser)
        val ownName = LocalizedStrings.get(to.nameResource, AppLocale.findByCode(to.id))
        tap(hasText(ownName, substring = true) and hasClickAction())
    }

    /** A tab named [name], of the navigation or of Settings, which a setting of the same name is not. */
    private fun tab(name: String) = hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun clickLabelled(label: String) = SemanticsMatcher("clicks to $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }
}

/** The diagrams off, and with them the instrument card while the dock's tuner is off: the row is the scales and the tempo chip. */
private val WITHOUT_DIAGRAMS_OR_CARD = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false), "isDockTunerEnabled" to JsonPrimitive(false))

private val SCALE_ROW = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and hasAnyChild(isHeading())

private val SONG_PAGER = SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo) and
    SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
    hasAnyDescendant(hasText(FIRST_LINE, substring = true))

private val ENGLISH = AppLocale.findByCode(AppLanguage.ENGLISH.id)
private val GERMAN = AppLocale.findByCode(AppLanguage.GERMAN.id)

/** The words House of the Rising Sun starts with, a comment over its picking pattern. */
private const val FIRST_LINE = "Pick the strings one at a time"

/** About a second of frames, more than a switch's staged change takes. */
private const val SWITCH_FRAMES = 60

/** More frames than opening a song takes, its push and its dock's change included. */
private const val OPENING_FRAMES = 40

/** The most the dock's top may move in a frame while it glides: a row arriving at once moves it by a whole row. */
private const val MAX_DOCK_STEP = 16f
