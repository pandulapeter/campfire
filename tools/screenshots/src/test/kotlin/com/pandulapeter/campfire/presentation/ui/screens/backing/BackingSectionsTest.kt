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

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.flashesSeenAt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar_halves
import com.pandulapeter.campfire.presentation.resources.backing_reorder_sections
import com.pandulapeter.campfire.presentation.resources.backing_repeat_bar
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.backing_section_repeats_written
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_outro
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The chart's sections edited on the Backing screen: moved in their sheet, which goes with them, removed with the sheet
 * sliding out on the section it was opened for, dragged one place as one edit, and added at a place from the dropdown of the line with a plus there,
 * each written into the stored draft and taken back by Undo; and the pencils opening the sheets in one column, whatever
 * the names.
 */
internal class BackingSectionsTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a section moved in its sheet takes the sheet along`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(INTRO, VERSE, CHORUS)),
    ) {
        openBacking()
        openSheetOf(VERSE)
        val moveUp = hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet
        val moveDown = hasText(string(Res.string.setlists_move_down)) and hasClickAction() and inSheet
        tap(moveUp)
        waitForLibrary { labelsInDraft() == listOf(VERSE, INTRO, CHORUS) }
        assertEquals(listOf(VERSE, INTRO, CHORUS), headsOnLane(INTRO, VERSE, CHORUS))
        onNode(sheetTitle(VERSE), useUnmergedTree = true).assertExists("The sheet did not follow the moved section.")
        onNode(moveUp).assertIsNotEnabled()
        tap(moveDown)
        waitForLibrary { labelsInDraft() == listOf(INTRO, VERSE, CHORUS) }
        onNode(sheetTitle(VERSE), useUnmergedTree = true).assertExists("The sheet did not follow the moved section.")
        onNode(moveUp).assertIsEnabled()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        undo()
        waitForLibrary { labelsInDraft() == listOf(VERSE, INTRO, CHORUS) }
        undo()
        waitForLibrary { labelsInDraft() == listOf(INTRO, VERSE, CHORUS) }
        assertEquals(listOf(INTRO, VERSE, CHORUS), headsOnLane(INTRO, VERSE, CHORUS))
    }

    @Test
    fun `a removed section’s sheet slides out showing that section`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(INTRO, VERSE)),
    ) {
        openBacking()
        openSheetOf(VERSE)
        val remove = hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet
        mainClock.autoAdvance = false
        onNode(remove).performClick()
        repeat(2) { mainClock.advanceTimeByFrame() }
        onNode(sheetTitle(VERSE), useUnmergedTree = true).assertExists("The sheet sliding out shows another section.")
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitForLibrary { labelsInDraft() == listOf(INTRO) }
        assertEquals(listOf(INTRO), headsOnLane(INTRO, VERSE))

        openSheetOf(INTRO)
        assertTrue(onAllNodes(remove).fetchSemanticsNodes().isEmpty(), "The last section's sheet offers Remove.")
    }

    @Test
    fun `a section dragged one place is one edit`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(INTRO, VERSE)),
    ) {
        openBacking()
        onNode(head(VERSE)).performScrollTo()
        waitForIdle()
        val distance = onNode(head(VERSE)).fetchSemanticsNode().positionInRoot.y - onNode(head(INTRO)).fetchSemanticsNode().positionInRoot.y
        onAllNodes(hasContentDescription(string(Res.string.backing_reorder_sections)))[1].performTouchInput {
            down(center)
            repeat(DRAG_STEPS) { moveBy(Offset(0f, -(distance + viewConfiguration.touchSlop) / DRAG_STEPS)) }
            up()
        }
        waitForLibrary { labelsInDraft() == listOf(VERSE, INTRO) }
        assertEquals(listOf(VERSE, INTRO), headsOnLane(INTRO, VERSE))
        undo()
        waitForLibrary { labelsInDraft() == listOf(INTRO, VERSE) }
        assertEquals(listOf(INTRO, VERSE), headsOnLane(INTRO, VERSE))
    }

    @Test
    fun `every section’s pencil follows its pill and is level with its handle`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(INTRO, LONG_NAME, VERSE)),
    ) {
        openBacking()
        val names = listOf(INTRO, LONG_NAME, VERSE)
        onNode(editButton(VERSE)).performScrollTo()
        waitForIdle()
        val handles = onAllNodes(hasContentDescription(string(Res.string.backing_reorder_sections))).fetchSemanticsNodes().map { it.boundsInRoot }
        val pencils = names.map { onNode(editButton(it)).fetchSemanticsNode().boundsInRoot }
        val titles = names.map { onNode(hasText(it) and isHeading() and !inSheet, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        assertEquals(1, pencils.indices.map { (pencils[it].left - titles[it].right).roundToInt() }.distinct().size, "A pencil is not by its pill: $pencils, $titles.")
        assertTrue(pencils.all { it.right <= onRoot().fetchSemanticsNode().boundsInRoot.right }, "A pencil is pushed out of the window: $pencils.")
        assertEquals(1, pencils.indices.map { pencils[it].top - handles[it].top }.distinct().size, "A pencil sits lower on its card: $pencils.")
    }

    @Test
    fun `a section is added before the first, between two, and after the last from the line at each place`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(VERSE, CHORUS)),
    ) {
        openBacking()
        val intro = string(Res.string.song_editor_section_intro)
        val outro = string(Res.string.song_editor_section_outro)
        // Lines before Verse, between the two, and after Chorus: the last holds the chord the lane ends on.
        addSectionAt(2) { tap(hasText(outro) and hasClickAction() and hasAnyAncestor(isPopup())) }
        waitForLibrary { labelsInDraft() == listOf(VERSE, CHORUS, outro) }
        assertEquals(List(4) { listOf(listOf("C")) }, sections().last().bars.map { it.cells })
        // The first leads into the chord the lane opens on.
        addSectionAt(0) { tap(hasText(intro) and hasClickAction() and hasAnyAncestor(isPopup())) }
        waitForLibrary { labelsInDraft() == listOf(intro, VERSE, CHORUS, outro) }
        assertEquals(List(4) { listOf(listOf("G")) }, sections().first().bars.map { it.cells })
        // Other asks for a name of the player's own, typed in a sheet; between Verse and Chorus it holds what Verse ends on.
        addSectionAt(2) {
            tap(hasText(string(Res.string.backing_section_other_name)) and hasClickAction() and hasAnyAncestor(isPopup()))
            onNode(hasSetTextAction() and inSheet).performTextInput(BRIDGE)
            tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        }
        val order = listOf(intro, VERSE, BRIDGE, CHORUS, outro)
        waitForLibrary { labelsInDraft() == order }
        assertEquals(List(4) { listOf(listOf("C")) }, sections()[2].bars.map { it.cells })
        assertEquals(order, headsOnLane(*order.toTypedArray()))
        assertEquals(order, ChordProPlays.playsOf(ChordProParser.parse(draft()!!), player = null).map { it.grid?.label })

        undo()
        waitForLibrary { labelsInDraft() == listOf(intro, VERSE, CHORUS, outro) }
        assertEquals(listOf(intro, VERSE, CHORUS, outro), headsOnLane(intro, VERSE, BRIDGE, CHORUS, outro))
    }

    @Test
    fun `a section played twice is duplicated and its bars are added to, divided, halved, and repeated`() = runAppTest {
        openBacking()
        val first = string(Res.string.backing_section_untitled, 1)
        openSheetOf(first)
        tap(choice(2))
        onNode(choice(2)).assertIsSelected()
        waitForLibrary { sections().singleOrNull()?.passes == 2 }
        tap(hasText(string(Res.string.duplicate)) and hasClickAction() and inSheet)
        // It closes by itself, as the copy stands under it.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (copy, original) = flashesSeenAt(editButton(string(Res.string.backing_section_untitled, 2)), editButton(first))
        assertTrue(copy, "The copy did not flash once the sheet had closed.")
        assertTrue(!original, "The section copied flashed in its copy's place.")
        waitForLibrary { sections().map { it.passes } == listOf(2, 2) }

        val bars = sections().first().bars.size
        val addBar = onAllNodes(hasContentDescription(string(Res.string.backing_add_bar)) and hasClickAction())[0]
        addBar.performScrollTo()
        addBar.performClick()
        waitForLibrary { sections().first().bars.size == bars + 1 }

        val firstBar = hasContentDescription(string(Res.string.backing_bar, 1)) and hasClickAction() and !inSheet
        onNode(firstBar).performScrollTo()
        tap(firstBar)
        tap(choice(2))
        onNode(choice(2)).assertIsSelected()
        waitForLibrary { sections().first().bars.first().cells.size == 2 }
        tap(hasText(string(Res.string.backing_bar_halves)) and inSheet)
        waitForLibrary { sections().first().bars.first().cells.any { it.size == 2 } }
        val repeatBar = hasText(string(Res.string.backing_repeat_bar)) and hasClickAction() and inSheet
        onNode(repeatBar).performScrollTo()
        tap(repeatBar)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (flashed) = flashesSeenAt(editButton(first))
        assertTrue(flashed, "The section did not flash once the repeated bar's sheet had closed.")
        waitForLibrary { sections().first().bars.size == bars + 2 }
    }

    @Test
    fun `a bar’s parts are listed from the left in Hebrew as the lane plays them`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        preferenceFiles = mapOf(
            BACKING_DRAFT_FILE to BackingDraftText.of(bpm = 120, style = null).substringBefore("{start_of_grid}") +
                "{start_of_grid: label=\"$VERSE\"}\n| F Bb |\n{end_of_grid}\n",
        ),
    ) {
        openBacking()
        val bar = hasContentDescription(string(Res.string.backing_bar, 1)) and hasClickAction() and !inSheet
        onNode(bar).performScrollTo()
        tap(bar)
        // The bar's parts come before the suggested chords, which may name the same ones.
        val (first, second) = listOf("F", "B♭").map { chord ->
            onAllNodes(hasText(chord.isolatedLeftToRight()) and isSelectable() and inSheet).fetchSemanticsNodes().first().boundsInRoot
        }
        assertTrue(first.right < second.left, "The bar's first part is at $first and its second at $second.")
    }

    @Test
    fun `a section whose repeats are written in its bars says so instead of offering how many times it plays`() = runAppTest(
        preferenceFiles = mapOf(
            BACKING_DRAFT_FILE to BackingDraftText.of(bpm = 120, style = null).substringBefore("{start_of_grid}") +
                "{start_of_grid: label=\"$VERSE\"}\n| G . . . |: C . . . :| D . . . |\n{end_of_grid}\n",
        ),
    ) {
        openBacking()
        openSheetOf(VERSE)
        val written = hasText(string(Res.string.backing_section_repeats_written)) and inSheet
        onNode(written).performScrollTo()
        onNode(written).assertExists()
        assertTrue((1..4).all { onAllNodes(choice(it)).fetchSemanticsNodes().isEmpty() }, "The sheet offered how many times it plays.")
    }

    /** A section's name on the lane. */
    private fun head(name: String): SemanticsMatcher = hasText(name) and isHeading() and !inSheet

    /** The pencil of the section named [name], which opens its sheet. */
    private fun AppTestScope.editButton(name: String): SemanticsMatcher =
        hasContentDescription(text(Res.string.backing_section_edit, name)) and hasClickAction() and !inSheet

    /** The segment of a sheet's number choice (the times a section plays, a bar's parts) reading [count]. */
    private fun choice(count: Int) = hasText(count.toString()) and isSelectable() and inSheet

    /** The title of the sheet of the section named [name]. */
    private fun sheetTitle(name: String) = hasText(name) and isHeading() and inSheet

    private fun AppTestScope.openSheetOf(name: String) {
        onNode(editButton(name)).performScrollTo()
        tap(editButton(name))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(sheetTitle(name), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.undo() = tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())

    /** Which of the sections named [names] the lane shows, in the order it draws them, top to bottom. */
    private fun AppTestScope.headsOnLane(vararg names: String) = names
        .mapNotNull { name -> onAllNodes(laneHeading(name), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.let { name to it.positionInRoot.y } }
        .sortedBy { it.second }
        .map { it.first }

    private fun laneHeading(name: String) = hasText(name) and isHeading() and !inSheet

    /** Opens the menu of the line with a plus at the chart's place [index] (0 before the first section) and picks from it. */
    private fun AppTestScope.addSectionAt(index: Int, pick: AppTestScope.() -> Unit) {
        val line = onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inSheet)[index]
        line.performScrollTo()
        line.performClick()
        waitForIdle()
        pick()
    }

    private fun AppTestScope.sections() = draft()?.let { ChordProGridSections.sectionsOf(it) }.orEmpty()

    /** The section names in the order the stored draft writes their grids. */
    private fun AppTestScope.labelsInDraft() = draft()?.let { text -> ChordProGridSections.sectionsOf(text).map { it.label } }

    private fun AppTestScope.draft() = storedBackingDraft()

    private fun draftOf(vararg names: String): String {
        val grids = names.joinToString(separator = "\n") { name -> "{start_of_grid: $name}\n| G . . . | C . . . |\n{end_of_grid}\n" }
        return BackingDraftText.of(bpm = 120, style = null).substringBefore("{start_of_grid}") + grids
    }
}

private const val TIMEOUT_MILLIS = 10_000L

/** How many moves a short drag is made of, so the library sees it pass the section above. */
private const val DRAG_STEPS = 10

private const val INTRO = "Intro"
private const val VERSE = "Verse"
private const val CHORUS = "Chorus"
private const val BRIDGE = "Bridge, quietly"

/** A name that wraps beside the handle and the pencil on a phone. */
private const val LONG_NAME = "The last chorus, loud, everybody singing along until the very end"
