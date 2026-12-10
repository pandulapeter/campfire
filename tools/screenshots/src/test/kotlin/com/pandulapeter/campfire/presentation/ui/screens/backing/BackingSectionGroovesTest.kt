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

import com.pandulapeter.campfire.presentation.resources.backing_groove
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
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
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
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.runBlocking
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * A groove of a section's own on the Backing screen: picked in the section's sheet, written on its grid, played in its
 * bars alone, kept through a move; and the chart's grooves as chips over the step grid, the one picked being the groove
 * edited.
 */
internal class BackingSectionGroovesTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a section given another groove plays it in its own bars and keeps it when moved`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(chorusGroove = null)),
    ) {
        openBacking()
        openSheetOf(CHORUS)
        tap(hasText(string(Res.string.backing_songs_groove)) and hasClickAction() and inSheet)
        tap(hasText(BOOM_CHUCK) and hasClickAction() and inSheet)
        waitForLibrary { groovesInDraft() == listOf(null, BOOM_CHUCK) }

        tap(hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet)
        waitForLibrary { groovesInDraft() == listOf(BOOM_CHUCK, null) }
        assertEquals(listOf(CHORUS, VERSE), ChordProGridSections.sectionsOf(storedBackingDraft()!!).map { it.label })
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        val loop = runBlocking { backingLoopOf(BackingSource(storedBackingDraft()!!), emptyMap(), referencePitch = 440) }!!
        assertEquals(listOf(KICK, BOOM_CHUCK), loop.grooves.map { it.name })
        assertEquals(listOf(1, 0), loop.spans.map { it.groove }, "The moved section does not play its own groove.")
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val tracks = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.tracks
        assertEquals(loop.instruments.size, tracks.size, "The engine was not handed both grooves' tracks.")
    }

    @Test
    fun `a groove chip makes the step grid edit that groove alone`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to draftOf(chorusGroove = PAD)),
    ) {
        openBacking()
        val before = BackingDraftReading(storedBackingDraft()!!)
        tap(hasText(PAD) and hasClickAction() and !inSheet and !isHeading())
        val picksStyle = string(Res.string.backing_groove)
        val stylePill = hasText(PAD) and SemanticsMatcher("picks the style") { it.config.getOrNull(SemanticsActions.OnClick)?.label == picksStyle }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stylePill).fetchSemanticsNodes().isNotEmpty() }
        val firstBassStep = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.instrument_bass), "1")) and hasClickAction()
        onNode(firstBassStep).performScrollTo()
        onNode(firstBassStep).performTouchInput { longClick() }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")) and hasClickAction())
        waitForLibrary { storedBackingDraft()?.let { BackingDraftReading(it).grooveNamed(PAD) } != before.grooveNamed(PAD) }
        val after = BackingDraftReading(storedBackingDraft()!!)
        assertEquals(before.grooveNamed(KICK), after.grooveNamed(KICK), "The song's groove was edited in the section's place.")
        assertNotEquals(before.grooveNamed(PAD), after.grooveNamed(PAD))
    }

    private fun AppTestScope.openSheetOf(name: String) {
        val edit = hasContentDescription(text(Res.string.backing_section_edit, name)) and hasClickAction() and !inSheet
        onNode(edit).performScrollTo()
        tap(edit)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(name) and isHeading() and inSheet, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.groovesInDraft() = storedBackingDraft()?.let { text -> ChordProGridSections.sectionsOf(text).map { it.groove } }

    private fun draftOf(chorusGroove: String?) = listOf(
        "{key: G}",
        "{tempo: 120}",
        "{time: 4/4}",
        "{x_campfire_groove: $KICK}",
        "{x_campfire_start_of_groove: label=\"$KICK\" time=\"4/4\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"$PAD\" time=\"4/4\"}",
        "{x_campfire_track: bass: R . . .}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid: $VERSE}",
        "| G . . . | C . . . |",
        "{end_of_grid}",
        if (chorusGroove == null) "{start_of_grid: $CHORUS}" else "{start_of_grid: label=\"$CHORUS\"}\n{x_campfire_groove: $chorusGroove}",
        "| D . . . | G . . . |",
        "{end_of_grid}",
    ).joinToString("\n", postfix = "\n")

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val VERSE = "Verse"
        const val CHORUS = "Chorus"
        const val KICK = "Kick"
        const val PAD = "Pad"
        const val BOOM_CHUCK = "Boom-chuck"
    }
}
