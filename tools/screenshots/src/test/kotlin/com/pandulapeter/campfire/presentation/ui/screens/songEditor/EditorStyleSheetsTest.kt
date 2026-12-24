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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.backing_style_automatic
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_choose_label
import com.pandulapeter.campfire.presentation.resources.style_default_for_song
import com.pandulapeter.campfire.presentation.resources.style_default_other_meter
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.edit_style
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.style_main_name
import com.pandulapeter.campfire.presentation.resources.style_same_as
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * On a phone the editor's Visual pane picks and edits a song's styles in their sheets, the one place they are: a new
 * style started from a part's chip, in a song playing none, is written into the text as the song's once its style sheet
 * closes; a song on the automatic style takes a built-in its parts play as its own from the styles sheet; and a style
 * renamed in its sheet is renamed wherever the song names it, once, however the sheet closes.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorStyleSheetsTest {

    @Test
    fun `a new style started from a part’s chip becomes the song’s where the song has none`() = runStyleSheetsTest(SONG) {
        onAllNodes(styleChip(string(Res.string.backing_style_automatic)))[0].performScrollTo().performClick()
        startStyleFrom(FOLK)
        // A style made from a starting point is the song's own, its main style, written in full rather than by the built-in's id.
        val main = string(Res.string.style_main_name)
        assertText { "{x_campfire_style: $main}" in it && ChordProBacking.styleIn(it, main) != null && ChordProGridSections.stylesOf(it) == listOf(null) }
    }

    @Test
    fun `the automatic style’s sheet starts a new style and goes on naming the built-in it is the same as`() = runStyleSheetsTest(SONG) {
        // The song's row of the page, whose sheet offers New style in words as the side panel does.
        tap(hasClickLabel(string(Res.string.edit_style)))
        tap(hasText(string(Res.string.backing_new_style)) and hasClickAction() and hasAnyAncestor(isDialog()))
        tap(hasText(FOLK) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.style_main_name)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(text(Res.string.style_same_as, FOLK), substring = true) and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun `a song on the automatic style takes a built-in its parts play as its own style from the styles sheet`() = runStyleSheetsTest(FOLK_SECTIONS_SONG) {
        onAllNodes(styleChip(FOLK))[0].performScrollTo().performClick()
        // The song's row says it plays the automatic style and offers Choose, which lists the built-in by its name.
        tap(hasClickLabel(string(Res.string.backing_songs_style_choose_label)) and hasAnyAncestor(isDialog()))
        tap(hasText(FOLK) and hasAnyAncestor(isPopup()))
        // The song names it by the built-in's id, as its parts do, nothing copied.
        assertText { text -> text.lines().count { it == "{x_campfire_style: folk}" } == 2 && ChordProBacking.styleIn(text, FOLK) == null }
    }

    @Test
    fun `a song with a style of its own takes another it holds from that style’s sheet, the first back from the styles sheet, and none once unticked`() = runStyleSheetsTest(TWO_STYLES_SONG) {
        // The page's row of the song's styles opens the style sheet on the one pressed.
        tap(hasText("Pad") and hasClickLabel(string(Res.string.edit_style)))
        val default = hasText(string(Res.string.style_default_for_song)) and hasAnyAncestor(isDialog())
        onNode(default).performScrollTo().assertIsOff()
        tap(default)
        // It is the song's now, which its checkbox goes on saying.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(default and isOn()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertText { songsStyle(it) == "Pad" && ChordProBacking.styleIn(it, "Main") != null }

        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(styleChip("Pad")).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(styleChip("Pad"))[0].performScrollTo().performClick()
        tap(hasClickLabel(string(Res.string.backing_songs_style_choose_label)) and hasAnyAncestor(isDialog()))
        tap(hasText("Main") and hasAnyAncestor(isPopup()))
        assertText { songsStyle(it) == "Main" && ChordProBacking.styleIn(it, "Pad") != null && ChordProGridSections.stylesOf(it) == listOf("Pad", null) }

        // Unticked, the song names no style of its own, every part naming none on the automatic one, and the style stays.
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        // The song's default style leads its chip with Default.
        val main = hasText("Main", substring = true) and hasClickLabel(string(Res.string.edit_style))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(main).fetchSemanticsNodes().isNotEmpty() }
        tap(main)
        onNode(default).performScrollTo().assertIsOn()
        tap(default)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(default and isOff()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertText { songsStyle(it) == null && ChordProBacking.styleIn(it, "Main") != null && ChordProGridSections.stylesOf(it) == listOf("Pad", null) }
    }

    @Test
    fun `a style of another meter than the song’s has its default checkbox greyed out and says why`() = runStyleSheetsTest(
        TWO_STYLES_SONG.replace("label=\"Pad\"", "label=\"Pad\" time=\"3/4\"").replace("{x_campfire_style: Pad}\n", ""),
    ) {
        tap(hasText("Pad") and hasClickLabel(string(Res.string.edit_style)))
        val default = hasText(string(Res.string.style_default_for_song)) and hasAnyAncestor(isDialog())
        onNode(default).performScrollTo().assertIsNotEnabled().assertIsOff()
        onNode(hasText(text(Res.string.style_default_other_meter, "3/4", "4/4")) and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun `a style of another meter than the song’s is moved to the song’s from its sheet’s meter pill`() = runStyleSheetsTest(
        TWO_STYLES_SONG.replace("label=\"Pad\"", "label=\"Pad\" time=\"3/4\"").replace("{x_campfire_style: Pad}\n", ""),
    ) {
        tap(hasText("Pad") and hasClickLabel(string(Res.string.edit_style)))
        tap(hasText("3/4") and hasClickLabel(string(Res.string.metronome_time_signature)) and hasAnyAncestor(isDialog()))
        tap(hasText("4/4") and hasClickAction() and hasAnyAncestor(isDialog()))
        // Of the song's meter now, it may be the song's default.
        val default = hasText(string(Res.string.style_default_for_song)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(default and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        repeat(MAX_BACKS) { if (onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()) pressBack() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertText { ChordProBacking.styleIn(it, "Pad")?.let { pad -> pad.beats to pad.unit } == (4 to 4) && songsStyle(it) == "Main" }
    }

    @Test
    fun `a style renamed through its sheet’s title is renamed wherever the song names it`() = runStyleSheetsTest(RENAMED_SONG) {
        renameStyle(from = "Pad", to = "Strings")
        assertText { isRenamed(it) }
    }

    @Test
    fun `a style sheet closed by Back while its rename sheet is open writes its edits`() = runStyleSheetsTest(RENAMED_SONG) {
        openStyleSheet("Pad")
        renameInStyleSheet("Strings")
        openStyleRenaming()
        repeat(MAX_BACKS) { if (onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()) pressBack() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertText { isRenamed(it) }
    }

    private fun runStyleSheetsTest(song: String, test: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        test()
    }

    private fun AppTestScope.styleChip(styleName: String) = hasContentDescription(text(Res.string.song_details_backing_style, styleName)) and hasClickAction()

    /** Waits for the editor's text, read on its Text pane, to be what [isWritten] wants. */
    private fun AppTestScope.assertText(isWritten: (String) -> Boolean) {
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isWritten(fieldText()) }
        assertEquals(true, isWritten(fieldText()))
    }

    private fun songsStyle(text: String) = ChordProBacking.styleNameOf(ChordProParser.parse(text))

    private fun isRenamed(text: String) = ChordProBacking.styleIn(text, "Strings") != null && ChordProBacking.styleIn(text, "Pad") == null &&
        ChordProGridSections.stylesOf(text) == listOf("Strings") && ChordProSungSections.stylesOf(text) == listOf("Strings")

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_BACKS = 4
        const val TITLE = "Campfire editor style sheets test"
        const val SONG_PATH = "songs/campfire_tests-editor_style_sheets.cho"
        const val FOLK = "Folk"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song on the automatic style whose grid plays the built-in Folk by its id, as a song made in an older version does. */
        val FOLK_SECTIONS_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            {x_campfire_style: folk}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song of two styles: its own, Main, which its verse plays, and its chorus's, Pad. */
        val TWO_STYLES_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}
            {x_campfire_style: Main}
            {x_campfire_start_of_style: label="Main"}
            {x_campfire_track: bass: R . . .}
            {x_campfire_end_of_style}
            {x_campfire_start_of_style: label="Pad"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_style}

            {start_of_grid: label="Chorus"}
            {x_campfire_style: Pad}
            | D . . . | G . . . |
            {end_of_grid}

            {start_of_grid: label="Verse"}
            | G . . . | C . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song whose grid and the section sung over it both play its own style, Pad. */
        val RENAMED_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}
            {x_campfire_start_of_style: label="Pad"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_style}

            {start_of_grid: label="Chorus"}
            {x_campfire_style: Pad}
            | D . . . | G . . . |
            {end_of_grid}

            {x_campfire_over: label="Chorus"}
            {x_campfire_style: Pad}
            [D]Down by the [G]water
        """.trimIndent() + "\n"
    }
}
