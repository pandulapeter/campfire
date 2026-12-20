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

import com.pandulapeter.campfire.presentation.resources.backing_style
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chords_longer
import com.pandulapeter.campfire.presentation.resources.backing_chords_shorter
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingSource
import com.pandulapeter.campfire.presentation.ui.backing.backingLoopOf
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.flashesSeenAt
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.runBlocking
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * A style of a section's own on the Backing screen, written in the draft: never offered by the section's sheet, played in
 * its bars alone, kept through a move; and the chart's styles as chips over the step grid, the one picked being the style
 * edited.
 */
internal class BackingSectionStylesTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a section naming a style of its own is offered no style but plays it in its own bars and keeps it when moved`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(chorusStyle = PAD)),
    ) {
        openBacking()
        openSheetOf(CHORUS)
        val picksStyle = string(Res.string.backing_style)
        val stylePill = SemanticsMatcher("picks the style") { it.config.getOrNull(SemanticsActions.OnClick)?.label == picksStyle }
        assertTrue(onAllNodes(stylePill and inSheet).fetchSemanticsNodes().isEmpty(), "The section's sheet offered a style.")

        tap(hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet)
        waitForLibrary { stylesInDraft() == listOf(PAD, null) }
        assertEquals(listOf(CHORUS, VERSE), ChordProGridSections.sectionsOf(storedBackingDraft()!!).map { it.label })
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        val loop = runBlocking { backingLoopOf(BackingSource(storedBackingDraft()!!), emptyMap(), referencePitch = 440) }!!
        assertEquals(listOf(KICK, PAD), loop.styles.map { it.name })
        assertEquals(listOf(1, 0), loop.spans.map { it.styleIndex }, "The moved section does not play its own style.")
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val tracks = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.tracks
        assertEquals(loop.instruments.size, tracks.size, "The engine was not handed both styles' tracks.")
    }

    @Test
    fun `a style chip makes the step grid edit that style alone`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(chorusStyle = PAD)),
    ) {
        openBacking()
        val before = BackingDraftReading(storedBackingDraft()!!)
        tap(hasText(PAD) and hasClickAction() and !inSheet and !isHeading())
        val picksStyle = string(Res.string.backing_style)
        val stylePill = hasText(PAD) and SemanticsMatcher("picks the style") { it.config.getOrNull(SemanticsActions.OnClick)?.label == picksStyle }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stylePill).fetchSemanticsNodes().isNotEmpty() }
        val firstBassStep = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.instrument_bass), "1")) and hasClickAction()
        onNode(firstBassStep).performScrollTo()
        onNode(firstBassStep).performTouchInput { longClick() }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")) and hasClickAction())
        waitForLibrary { storedBackingDraft()?.let { BackingDraftReading(it).styleNamed(PAD) } != before.styleNamed(PAD) }
        val after = BackingDraftReading(storedBackingDraft()!!)
        assertEquals(before.styleNamed(KICK), after.styleNamed(KICK), "The song's style was edited in the section's place.")
        assertNotEquals(before.styleNamed(PAD), after.styleNamed(PAD))
    }

    @Test
    fun `a section’s chords made twice as long and then half as long come back as they were and each closes the sheet`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(chorusStyle = null)),
    ) {
        openBacking()
        val before = verseGrid()
        openSheetOf(VERSE)
        tap(hasText(string(Res.string.backing_chords_longer)) and hasClickAction() and inSheet)
        waitForLibrary { verseGrid() != before }
        assertEquals(before.count { it == '|' } * 2 - 1, verseGrid().count { it == '|' }, "The verse's two bars did not become four: ${verseGrid()}")
        // The sheet covers the bars on a phone, so it closes to show them changed.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        openSheetOf(VERSE)
        tap(hasText(string(Res.string.backing_chords_shorter)) and hasClickAction() and inSheet)
        waitForLibrary { verseGrid() == before }
    }

    @Test
    fun `a section’s chords made twice as long flash that section alone once its sheet has closed`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(chorusStyle = null)),
    ) {
        openBacking()
        openSheetOf(CHORUS)
        tap(hasText(string(Res.string.backing_chords_longer)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        // The verse above it stands still while the chorus grows, so only a flash would tint its row.
        val (chorus, verse) = flashesSeenAt(pencilOf(CHORUS), pencilOf(VERSE))
        assertTrue(chorus, "The chorus did not flash once its sheet had closed.")
        assertTrue(!verse, "The verse flashed in the chorus's place.")
    }

    private fun AppTestScope.pencilOf(name: String) = hasContentDescription(text(Res.string.backing_section_edit, name)) and hasClickAction() and !inSheet

    /** The verse's bars as the stored draft writes them. */
    private fun AppTestScope.verseGrid() = storedBackingDraft()!!.substringAfter("{start_of_grid: $VERSE}").substringBefore("{end_of_grid}").trim()

    private fun AppTestScope.openSheetOf(name: String) {
        val edit = hasContentDescription(text(Res.string.backing_section_edit, name)) and hasClickAction() and !inSheet
        onNode(edit).performScrollTo()
        tap(edit)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(name) and isHeading() and inSheet, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.stylesInDraft() = storedBackingDraft()?.let { text -> ChordProGridSections.sectionsOf(text).map { it.styleName } }

    private fun draftOf(chorusStyle: String?) = listOf(
        "{key: G}",
        "{tempo: 120}",
        "{time: 4/4}",
        "{x_campfire_style: $KICK}",
        "{x_campfire_start_of_style: label=\"$KICK\" time=\"4/4\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"$PAD\" time=\"4/4\"}",
        "{x_campfire_track: bass: R . . .}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: $VERSE}",
        "| G . . . | C . . . |",
        "{end_of_grid}",
        if (chorusStyle == null) "{start_of_grid: $CHORUS}" else "{start_of_grid: label=\"$CHORUS\"}\n{x_campfire_style: $chorusStyle}",
        "| D . . . | G . . . |",
        "{end_of_grid}",
    ).joinToString("\n", postfix = "\n")

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val VERSE = "Verse"
        const val CHORUS = "Chorus"
        const val KICK = "Kick"
        const val PAD = "Pad"
    }
}
