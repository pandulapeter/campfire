/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.resources.backing_bass
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_choose_label
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_automatic_note
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bars_style
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_automatic
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.backing_track_fill
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.edit_style
import com.pandulapeter.campfire.presentation.resources.style_play
import com.pandulapeter.campfire.presentation.resources.style_plays_in
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.style_from_scratch
import com.pandulapeter.campfire.presentation.resources.style_replace_title
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.breaksAWord
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * In a desktop's window the editor's Visual pane edits the song's styles in its side panel, never in a style sheet: a
 * part's style chip shows its style there (and opens its styles' sheet), a row's pencil shows the one it names and
 * closes the sheet, the panel says which parts play the style, and a step edited there is written into the song's text.
 * On a phone the page's head lists the song's styles instead, each opening its style sheet. New style, there and in the
 * panel, starts one from scratch.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualStylePanelTest {

    @Test
    fun `a part’s style opens in the side panel, which names the parts playing it and writes a step edited into the song`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        val chip = hasContentDescription(text(Res.string.song_details_backing_style, BASS_STYLE)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().size == 2 }
        onAllNodes(chip)[0].performScrollTo().performClick()
        // The part's style is the panel's at once, with the parts that play it named under the chips.
        val note = text(Res.string.style_plays_in, listOf(VERSE_1, VERSE_2).joinIsolated(", "))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_bars_style)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        // A row's pencil shows its style in the panel and closes the sheet, opening no style sheet over the pane.
        val pencil = hasContentDescription(string(Res.string.edit_style)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pencil).fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Disabled) == null } }
        onAllNodes(pencil).fetchSemanticsNodes().size.let { onAllNodes(pencil)[it - 1].performClick() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(hasText(string(Res.string.backing_chart_replace))).fetchSemanticsNodes().isNotEmpty(), "The panel lost its style.")
        assertTrue(onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty(), "The panel does not show the style the pencil named.")
        // The panel's row of the song's styles shows the one it edits picked, and a press on another edits that one.
        onNode(hasText(BASS_STYLE) and isSelected()).assertExists("The panel's row does not show its style picked.")
        tap(hasText(string(Res.string.backing_songs_style_automatic)) and isSelectable())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(BASS_STYLE) and isSelected()).fetchSemanticsNodes().isEmpty() }
        tap(hasText(BASS_STYLE) and isSelectable())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty() }
        // A step edited in the panel is one edit of the song's text.
        val step = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.backing_bass), "2")) and hasClickAction()
        onNode(step).performScrollTo().performTouchInput { click() }
        waitForIdle()
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().lines().any { it.startsWith("{x_campfire_track: bass:") && it != BASS_LINE } }
    }

    @Test
    fun `a song on the automatic style is offered one of its styles as its own in the side panel, which plays it alone`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        // The panel opens on the song's style, which the song does not have: it says so and offers its styles.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_songs_style_automatic_note))).fetchSemanticsNodes().isNotEmpty()
        }
        tap(hasClickLabel(string(Res.string.backing_songs_style_choose_label)))
        tap(hasText(BASS_STYLE) and hasAnyAncestor(isPopup()))
        // The song names it as its own, and the panel edits it.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_chart_replace))).fetchSemanticsNodes().isNotEmpty() }
        // Play this style on repeat starts the backing, stopped until then, and its chip stops it again.
        tap(hasText(string(Res.string.style_play)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.metronome_stop)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.metronome_stop)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.style_play)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        // Replace… says that the starting point picked takes the place of the style edited, which keeps its name.
        tap(hasText(string(Res.string.backing_chart_replace)) and hasClickAction())
        val replaceTitle = hasText(string(Res.string.style_replace_title)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(replaceTitle).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(BASS_STYLE) and hasAnyAncestor(isDialog() and hasAnyDescendant(replaceTitle))).assertExists("The sheet does not name the style it replaces.")
        val folk = hasText(FOLK) and hasClickAction() and hasAnyAncestor(isDialog())
        onNode(folk).performScrollTo()
        tap(folk)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().lines().count { it == "{x_campfire_style: $BASS_STYLE}" } == 3 }
        assertTrue(BASS_LINE !in fieldText(), "The style picked did not replace the one edited.")
        assertTrue(fieldText().contains("{x_campfire_start_of_style: label=\"$BASS_STYLE\""), "The style replaced lost its name.")
    }

    @Test
    fun `a song on the automatic style is given a new style of its own from scratch in the side panel`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_songs_style_automatic_note))).fetchSemanticsNodes().isNotEmpty()
        }
        tap(hasText(string(Res.string.backing_new_style)) and hasClickAction() and !hasAnyAncestor(isDialog()))
        val fromScratch = hasText(string(Res.string.style_from_scratch)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromScratch).fetchSemanticsNodes().isNotEmpty() }
        tap(fromScratch)
        // The new style asks for its name at once, the one offered kept by Done, and the panel edits it.
        val done = hasText(string(Res.string.done)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(done).fetchSemanticsNodes().isNotEmpty() }
        tap(done)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_chart_replace))).fetchSemanticsNodes().isNotEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        // The song holds a second style, named as the song's own beside the two parts' Walking Bass.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val lines = fieldText().lines()
            lines.count { it.startsWith("{x_campfire_start_of_style") } == 2 &&
                lines.count { it.startsWith("{x_campfire_style:") && it != "{x_campfire_style: $BASS_STYLE}" } == 1
        }
    }

    @Test
    fun `on a phone the page’s head lists the song’s styles, each opening its style sheet, and starts a new one`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        openVisualPane()
        // The song plays the automatic style and holds one style of its own: a pill for each.
        val pill = { name: String -> hasText(name) and hasClickLabel(string(Res.string.edit_style)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pill(BASS_STYLE)).fetchSemanticsNodes().isNotEmpty() }
        onNode(pill(string(Res.string.backing_songs_style_automatic))).assertExists("The song's own style has no pill.")
        // New style ends the row, scrolled to past the song's own.
        val newStyle = hasContentDescription(string(Res.string.backing_new_style)) and hasClickAction()
        onNode(hasScrollToNodeAction() and hasAnyDescendant(pill(BASS_STYLE))).performScrollToNode(newStyle)
        onNode(newStyle).assertExists("No new style is offered.")
        tap(pill(BASS_STYLE))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_chart_replace)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(hasText(BASS_STYLE) and isSelected() and hasAnyAncestor(isDialog())).assertExists("The style sheet is not on the pill's style.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }

        // New style starts one from scratch, named at once, and its sheet opens on it.
        onNode(hasScrollToNodeAction() and hasAnyDescendant(pill(BASS_STYLE))).performScrollToNode(newStyle)
        tap(newStyle)
        val fromScratch = hasText(string(Res.string.style_from_scratch)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromScratch).fetchSemanticsNodes().isNotEmpty() }
        tap(fromScratch)
        val done = hasText(string(Res.string.done)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(done).fetchSemanticsNodes().isNotEmpty() }
        tap(done)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_chart_replace)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().lines().count { it.startsWith("{x_campfire_start_of_style") } == 2 }
    }

    @Test
    fun `the side panel scrolls a long style sideways to its last step, a fill’s single bar beside it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to LONG_STYLE_SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        val last = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.backing_bass), "32")) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(last).fetchSemanticsNodes().isNotEmpty() }
        onNode(last).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a fill’s name a letter wider than its head in Hungarian is drawn whole on two lines in the side panel`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to LONG_STYLE_SONG.encodeToByteArray()),
        appearance = TestAppearance(language = AppLanguage.HUNGARIAN),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        val head = hasText(text(Res.string.backing_track_fill, string(Res.string.backing_bass))) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(head, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val layout = textLayout(head)
        assertTrue(layout.isWhole && !layout.breaksAWord, "The fill's name is cut short or broken inside a word.")
    }

    @Test
    fun `on a phone a style sheet opened from the page’s head starts a new style of the song from scratch`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        openVisualPane()
        val pill = hasText(BASS_STYLE) and hasClickLabel(string(Res.string.edit_style))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pill).fetchSemanticsNodes().isNotEmpty() }
        tap(pill)
        // The song plays the automatic style, so the sheet's row of its styles ends in New style.
        val newStyle = hasContentDescription(string(Res.string.backing_new_style)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(newStyle).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasScrollToNodeAction() and hasAnyDescendant(newStyle) and hasAnyAncestor(isDialog())).performScrollToNode(newStyle)
        tap(newStyle)
        val fromScratch = hasText(string(Res.string.style_from_scratch)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromScratch).fetchSemanticsNodes().isNotEmpty() }
        tap(fromScratch)
        val done = hasText(string(Res.string.done)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(done).fetchSemanticsNodes().isNotEmpty() }
        tap(done)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(done).fetchSemanticsNodes().isEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val lines = fieldText().lines()
            lines.count { it.startsWith("{x_campfire_start_of_style") } == 2 &&
                lines.count { it.startsWith("{x_campfire_style:") && it != "{x_campfire_style: $BASS_STYLE}" } == 1
        }
    }

    @Test
    fun `a style sheet open as the window widens closes itself, and the side panel shows its style with the step edited in it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        openVisualPane()
        tap(hasText(BASS_STYLE) and hasClickLabel(string(Res.string.edit_style)))
        val step = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.backing_bass), "2")) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(step and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        onNode(step and hasAnyAncestor(isDialog())).performScrollTo().performTouchInput { click() }
        waitForIdle()

        resizeWindow(TestWindow.DESKTOP.width, TestWindow.DESKTOP.height)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        // The panel is on the sheet's style, not the song's own (the automatic one, which has no Replace…).
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_chart_replace))).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(BASS_STYLE) and isSelected()).assertExists("The panel does not show the style the sheet showed.")
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().lines().any { it.startsWith("{x_campfire_track: bass:") && it != BASS_LINE } }
    }

    private fun AppTestScope.openVisualPane() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual style panel test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_style_panel.cho"
        const val BASS_STYLE = "Walking Bass"
        const val FOLK = "Folk"
        const val BASS_LINE = "{x_campfire_track: bass: R . . .}"
        const val VERSE_1 = "Verse 1"
        const val VERSE_2 = "Verse 2"
        const val LONG_BAR = "R . . . 5 . . ."
        val LONG_STYLE_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {x_campfire_style: $BASS_STYLE}
            {x_campfire_start_of_style: label="$BASS_STYLE"}
            {x_campfire_track: bass: $LONG_BAR | $LONG_BAR | $LONG_BAR | $LONG_BAR}
            {x_campfire_fill: bass: R R R R R R R R}
            {x_campfire_end_of_style}

            {start_of_verse}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}
        """.trimIndent() + "\n"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {x_campfire_start_of_style: label="$BASS_STYLE"}
            $BASS_LINE
            {x_campfire_end_of_style}

            {start_of_grid: label="Verse"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: $VERSE_1}
            {x_campfire_over: Verse}
            {x_campfire_style: $BASS_STYLE}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}

            {start_of_verse: $VERSE_2}
            {x_campfire_over: Verse}
            {x_campfire_style: $BASS_STYLE}
            [G]'Twas grace that [C]taught my heart
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
