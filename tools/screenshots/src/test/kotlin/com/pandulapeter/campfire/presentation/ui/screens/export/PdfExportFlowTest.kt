/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeUp
import com.pandulapeter.campfire.data.formats.document.PdfTextExtractor
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.export_pdf_saved
import com.pandulapeter.campfire.presentation.resources.export_setlist_saved
import com.pandulapeter.campfire.presentation.resources.export_songs_saved
import com.pandulapeter.campfire.presentation.resources.instrument_choose
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.instrument_ukulele
import com.pandulapeter.campfire.presentation.resources.print_as_played
import com.pandulapeter.campfire.presentation.resources.print_as_written
import com.pandulapeter.campfire.presentation.resources.print_as_written_description
import com.pandulapeter.campfire.presentation.resources.print_as_written_left_out_description
import com.pandulapeter.campfire.presentation.resources.print_chords
import com.pandulapeter.campfire.presentation.resources.print_format_chordpro
import com.pandulapeter.campfire.presentation.resources.print_format_pdf
import com.pandulapeter.campfire.presentation.resources.print_format_zip
import com.pandulapeter.campfire.presentation.resources.print_new_page
import com.pandulapeter.campfire.presentation.resources.print_overview
import com.pandulapeter.campfire.presentation.resources.print_overview_details
import com.pandulapeter.campfire.presentation.resources.print_page
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.print_song_sheets_include
import com.pandulapeter.campfire.presentation.resources.select_all
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.settings_chord_distance
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.presentation.resources.settings_chord_diagrams
import com.pandulapeter.campfire.presentation.resources.settings_drawings
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_tags
import com.pandulapeter.campfire.presentation.resources.songs_select_multiple
import com.pandulapeter.campfire.presentation.resources.songs_selection_actions
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import java.io.File
import java.text.Normalizer
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive

/**
 * A song with sheet music saved as a PDF from the export screen, the whole way: laid out for the preview, every page drawn
 * on the main thread and written off it, and the file read back as the import reads any PDF, an accent written as a
 * combining mark kept with its letter; a song played transposed here saved as ChordPro as it is played; a setlist and
 * songs picked in the selection mode saved as zips of their files.
 */
@OptIn(ExperimentalTestApi::class)
internal class PdfExportFlowTest {

    @Test
    fun `a song with sheet music saved as a PDF reads back with its title and its lyrics`() = runAppTest(songs = listOf(A_TUNE)) {
        tap(hasText(A_TUNE_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        awaitNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        awaitNode(hasText(string(Res.string.export_pdf_saved), substring = true))
        val (name, bytes) = savedFiles.entries.single()
        assertTrue(name.endsWith(".pdf"), "Saved as $name")
        val lines = pdfLines(bytes)
        assertTrue(lines.any { A_TUNE_TITLE in it }, "No title in $lines")
        assertTrue(lines.any { A_TUNE_LYRIC in it }, "No lyrics in $lines")
        // A letter and its combining accent share one box, which the file maps as one piece of text.
        assertTrue(lines.any { A_TUNE_ACCENTED in Normalizer.normalize(it, Normalizer.Form.NFD) }, "No accented lyric in $lines")
    }

    @Test
    fun `a PDF of several songs is titled with how many it holds`() = runAppTest(window = TestWindow.DESKTOP, setlists = listOf(TWO_SONGS)) {
        val songs = viewModel.libraryState.allSongs.value.take(2)
        assertEquals(2, songs.size)
        runOnIdle { viewModel.dialogHost.setVisibleDialog(DialogType.Export(songs = songs)) }
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        awaitNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        // Double clicked, whose second press lands as the button turns into Cancel.
        onNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction()).performTouchInput { doubleClick() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        val title = "2 songs".map { "%04x".format(it.code) }.joinToString("")
        assertTrue("/Title <FEFF$title>" in savedFiles.values.single().toString(Charsets.ISO_8859_1), "The document's title is not its count of songs.")
    }

    @Test
    fun `what the song preferences hide in the app a PDF still offers and prints as its own options say`() = runAppTest(
        window = TestWindow.DESKTOP,
        extraPreferences = mapOf("isLyricsOnlyModeEnabled" to JsonPrimitive(true), "areChordDiagramsEnabled" to JsonPrimitive(false), "areChordsShownInline" to JsonPrimitive(false)),
    ) {
        tap(hasText(HOUSE_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        awaitNode(box(Res.string.settings_chord_diagrams) and isOn())
        val distance = hasContentDescription(string(Res.string.settings_chord_distance))
        awaitNode(distance)
        toggle(Res.string.settings_show_chords_inline, isOn())
        // The chords no longer stand over the words, so nothing says how far.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(distance).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.preferencesController.userPreferences.value?.printSettings?.showChordsInline == true }
        assertEquals(false, viewModel.preferencesController.userPreferences.value?.areChordsShownInline, "The reader's own choice moved with the PDF's.")
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        val lines = pdfLines(savedFiles.values.single())
        assertTrue(lines.any { "[Am]" in it }, "No chords among the words in $lines")
    }

    @Test
    fun `a PDF for a player of another instrument is for them alone`() = runAppTest(window = TestWindow.DESKTOP) {
        val instrument = hasClickLabel(string(Res.string.instrument_choose))
        fun openPdf() {
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
            awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
            tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
            awaitNode(instrument)
        }
        tap(hasText(HOUSE_TITLE) and hasClickAction())
        openPdf()
        onNode(instrument).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        tap(hasText(string(Res.string.instrument_ukulele)) and hasClickAction())
        awaitNode(instrument and hasText(string(Res.string.instrument_ukulele)))
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        val lines = pdfLines(savedFiles.values.single())
        assertTrue(lines.any { it.startsWith("C|") }, "No tab on the ukulele's strings in $lines")
        assertEquals(UserPreferences.Instrument.GUITAR, viewModel.preferencesController.userPreferences.value?.instrument, "The reader's own instrument moved with the PDF's.")

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.print_save))).fetchSemanticsNodes().isEmpty() }
        openPdf()
        awaitNode(instrument and hasText(string(Res.string.instrument_guitar)))
    }

    @Test
    fun `a song drawn on offers to leave the drawings out of its PDF and remembers the choice`() =
        runAppTest(libraryFiles = mapOf("songs/$DRAWN_FILE" to DRAWN_SONG.encodeToByteArray())) {
            tap(hasText(DRAWN_TITLE) and hasClickAction())
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
            awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
            tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
            val drawings = hasText(string(Res.string.settings_drawings)) and hasClickAction()
            // The last of the options, which stands too near the list's end for the shared scroll to bring it clear of Save.
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
                onRoot().performTouchInput { swipeUp() }
                onAllNodes(drawings and isOn()).fetchSemanticsNodes().isNotEmpty()
            }
            onNode(drawings).performSemanticsAction(SemanticsActions.OnClick)
            awaitNode(drawings and isOff())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.preferencesController.userPreferences.value?.printSettings?.showDrawings == false }
        }

    @Test
    fun `the distance of the chords in a PDF is the export’s own and is offered only while they are printed`() = runAppTest(window = TestWindow.DESKTOP) {
        tap(hasText(HOUSE_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        val distance = hasContentDescription(string(Res.string.settings_chord_distance))
        awaitNode(distance)
        onNode(distance).performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> assertTrue(setProgress(3f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.preferencesController.userPreferences.value?.printSettings?.chordDistance == 3 }
        assertEquals(0, viewModel.preferencesController.userPreferences.value?.chordDistance, "The reader's own distance moved with the PDF's.")
        toggle(Res.string.print_chords, isOff())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(distance).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a setlist saved as its running order alone leaves out the song sheets and the details unticked`() = runAppTest(setlists = listOf(TWO_SONGS)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        toggle(Res.string.print_overview_details, isOff())
        toggle(Res.string.print_new_page, isOff())
        toggle(Res.string.print_song_sheets_include, isOff())
        // A running order left alone could not be taken out too, which would print nothing.
        awaitNode(box(Res.string.print_overview) and isOn())
        awaitNode(hasText(string(Res.string.print_overview)) and isNotEnabled())
        assertTrue(onAllNodes(hasText(string(Res.string.print_new_page))).fetchSemanticsNodes().isEmpty(), "The song sheets' options stay out")
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        awaitNode(hasText(string(Res.string.export_pdf_saved), substring = true))
        val lines = pdfLines(savedFiles.values.single())
        assertTrue(lines.any { TWO_SONGS_TITLE in it }, "No setlist title in $lines")
        assertTrue(lines.any { "1. $HOME_TITLE" in it } && lines.any { "2. $HOUSE_TITLE" in it }, "No running order in $lines")
        assertFalse(lines.any { TWO_SONGS_DESCRIPTION in it }, "The description printed in $lines")
        assertFalse(lines.any { ARTIST in it }, "An artist printed in $lines")
        assertFalse(lines.any { HOUSE_LYRIC in it }, "A song sheet printed in $lines")
    }

    @Test
    fun `a setlist's PDF preview turns its pages by the keys on a desktop`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        setlists = listOf(TWO_SONGS),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        // The pager's label says how many pages the setlist's running order and song sheets take.
        val firstPages = (2..MAXIMUM_PAGES).associateBy { string(Res.string.print_page, 1, it) }
        var pageCount = 0
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            pageCount = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
                .flatMap { it.config[SemanticsProperties.Text] }.firstNotNullOfOrNull { firstPages[it.text] } ?: 0
            pageCount > 2
        }
        listOf(
            Key.PageDown to 2,
            Key.MoveEnd to pageCount,
            Key.PageUp to pageCount - 1,
            Key.MoveHome to 1,
            Key.DirectionRight to 2,
            Key.DirectionLeft to 1,
        ).forEach { (key, page) ->
            onRoot().performKeyInput { pressKey(key) }
            awaitNode(hasText(string(Res.string.print_page, page, pageCount)))
        }
    }

    /** Ticks or unticks the PDF option titled [title], waiting until its box reads [state]. */
    private fun AppTestScope.toggle(title: StringResource, state: SemanticsMatcher) {
        // The options are the tallest list, the preview's pages a short one inside it. A reader scrolls them a step at a time
        // until the row is drawn above the preview's page buttons, which float over the list's end once its pages are
        // drawn, and below the list's top, and holds still there, the PDF's options folding in as the format is picked.
        val row = hasText(string(title)) and hasClickAction()
        val lists = onAllNodes(hasScrollToNodeAction())
        var bounds: Rect? = null
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val options = lists.fetchSemanticsNodes().indices.maxBy { lists[it].fetchSemanticsNode().boundsInRoot.height }
            val shown = onAllNodes(row).fetchSemanticsNodes().singleOrNull()?.boundsInRoot
            val list = lists[options].fetchSemanticsNode().boundsInRoot
            val step = when {
                shown == null || shown.isEmpty || shown.bottom > list.bottom - FLOATING_CONTROLS_HEIGHT -> SCROLL_STEP
                shown.top < list.top -> -SCROLL_STEP
                else -> 0f
            }
            if (step != 0f) {
                lists[options].performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> check(scroll(0f, step)) { "The options end before $title" } }
                bounds = null
                false
            } else {
                (shown == bounds).also { bounds = shown }
            }
        }
        // Placed already, the row is pressed where it stands: the shared tap's scroll to a node, through the preview's
        // pager nested in this list, would carry it out of sight.
        onNode(row).performTouchInput { click() }
        awaitNode(box(title) and state)
    }

    /** The row of the option titled [title] as its box's state is told, around the row's own click. */
    private fun AppTestScope.box(title: StringResource) = hasAnyDescendant(hasText(string(title))) or hasText(string(title))

    private suspend fun pdfLines(bytes: ByteArray) =
        PdfTextExtractor.extract(bytes).pages.flatMap { page -> page.lines.map { line -> line.spans.joinToString(separator = "") { it.text } } }

    @Test
    fun `a song transposed here is saved as ChordPro as it is played when asked`() = runAppTest {
        openSong()
        openPlayingSheet()
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_transpose_up))) }
        pressBack()
        // Played as here unless asked otherwise, as the PDF prints it, saying what it changes.
        openChordProExport()
        onNode(hasText(string(Res.string.print_as_written_description))).assertDoesNotExist()
        val played = save()
        val stored = File(library, "songs").listFiles().orEmpty().single { RISING_SUN_TITLE in it.readText() }.readText()
        assertNotEquals(stored, played)
        // Two semitones up: A minor is played as B minor.
        assertTrue("[Bm]" in played && "[Am]" !in played, played)

        // As written, the file is the library's own.
        openChordProExport()
        tap(hasText(string(Res.string.print_as_written)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_as_written_description)))
        // Nor does it say so once something is left out.
        val tags = box(Res.string.songs_tags) and hasClickAction()
        tap(tags)
        awaitNode(hasText(string(Res.string.print_as_written_left_out_description)))
        onNode(hasText(string(Res.string.print_as_written_description))).assertDoesNotExist()
        tap(tags)
        awaitNode(hasText(string(Res.string.print_as_written_description)))
        assertEquals(stored, save())
    }

    private fun AppTestScope.openChordProExport() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_chordpro)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_chordpro)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_as_played)))
    }

    @Test
    fun `a setlist saved as a zip holds the setlist and every song it names`() = runAppTest(setlists = listOf(TWO_SONGS)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        val entries = saveZip(Res.string.export_setlist_saved)
        assertTrue(entries.any { it.endsWith(".setlist.json") }, "No setlist in $entries")
        assertEquals(TWO_SONGS_FILES, entries.filter { it.endsWith(".cho") }.map { it.substringAfterLast('/') }.toSet())
    }

    @Test
    fun `songs picked in the selection mode are saved as a zip of their files`() = runAppTest {
        onAllNodes(hasContentDescription(string(Res.string.songs_actions)))[0].performClick()
        tap(hasText(string(Res.string.songs_select_multiple)) and hasClickAction())
        val selectionActions = hasContentDescription(string(Res.string.songs_selection_actions)) and hasClickAction()
        awaitNode(selectionActions)
        tap(selectionActions)
        tap(hasText(string(Res.string.select_all)) and hasClickAction())
        tap(selectionActions)
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        val entries = saveZip(Res.string.export_songs_saved)
        val songs = File(library, "songs").list().orEmpty().filter { it.endsWith(".cho") }.toSet()
        assertTrue(songs.size > 1, "The library holds $songs")
        assertEquals(songs, entries.filter { it.endsWith(".cho") }.map { it.substringAfterLast('/') }.toSet())
    }

    /** Picks Zip on the open export screen and saves it, returning the names in the archive once [message] says it is saved. */
    private fun AppTestScope.saveZip(message: StringResource): List<String> {
        awaitNode(hasText(string(Res.string.print_format_zip)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_zip)) and hasClickAction())
        awaitNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        awaitNode(hasText(string(message)))
        val (name, bytes) = savedFiles.entries.single()
        assertTrue(name.endsWith(".zip"), "Saved as $name")
        return ZipInputStream(bytes.inputStream()).use { stream -> generateSequence { stream.nextEntry }.map { it.name }.toList() }
    }

    /** Saves the export's ChordPro file, returning its text once the test's picker holds a new one. */
    private fun AppTestScope.save(): String {
        val before = savedFiles.values.toList()
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.values.toList() != before }
        val (name, bytes) = savedFiles.entries.single()
        assertTrue(name.endsWith(".cho"), "Saved as $name")
        return bytes.decodeToString()
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}

private const val A_TUNE = "campfire_tests-a_tune.cho"
private const val DRAWN_FILE = "campfire_tests-drawn_on.cho"
private const val DRAWN_TITLE = "Drawn On"
private const val DRAWN_SONG = "{title: $DRAWN_TITLE}\n{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0 100 0\"}\nA line with a stroke under it"
private const val TWO_SONGS = "campfire_tests-two_songs.setlist.json"
private val TWO_SONGS_FILES = setOf("traditional_american-home_on_the_range_my_western_home.cho", "traditional_american-house_of_the_rising_sun.cho")
private const val A_TUNE_TITLE = "A Tune"
private const val A_TUNE_LYRIC = "The first verse stands above the tune"
private const val A_TUNE_ACCENTED = "A cafe\u0301 by the fire"
private const val TWO_SONGS_TITLE = "Two Songs"
private const val TWO_SONGS_DESCRIPTION = "The two demo songs in the order they are sung"
private const val HOME_TITLE = "Home on the Range"
private const val HOUSE_TITLE = "House of the Rising Sun"
private const val ARTIST = "Traditional American"
private const val HOUSE_LYRIC = "ruin of"
private const val FLOATING_CONTROLS_HEIGHT = 160f
private const val MAXIMUM_PAGES = 40
private const val SCROLL_STEP = 100f
private const val TIMEOUT_MILLIS = 30_000L
