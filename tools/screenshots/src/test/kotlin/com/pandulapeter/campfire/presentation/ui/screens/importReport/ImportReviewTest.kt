/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.deselect_all
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.import_conflicts_keep_both
import com.pandulapeter.campfire.presentation.resources.import_conflicts_replace
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.import_files_empty
import com.pandulapeter.campfire.presentation.resources.import_preview_title
import com.pandulapeter.campfire.presentation.resources.import_review_already_there
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.import_review_conflicts
import com.pandulapeter.campfire.presentation.resources.import_review_parts_left_out
import com.pandulapeter.campfire.presentation.resources.import_review_repeated
import com.pandulapeter.campfire.presentation.resources.import_review_name_taken_counts
import com.pandulapeter.campfire.presentation.resources.import_review_summary_counts
import com.pandulapeter.campfire.presentation.resources.import_review_tags
import com.pandulapeter.campfire.presentation.resources.import_review_title
import com.pandulapeter.campfire.presentation.resources.import_replace_title
import com.pandulapeter.campfire.presentation.resources.import_warning_setlists_off
import com.pandulapeter.campfire.presentation.resources.import_review_songs
import com.pandulapeter.campfire.presentation.resources.select_all
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.breaksAWord
import com.pandulapeter.campfire.screenshots.demoSongText
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class ImportReviewTest {

    @Test
    fun `the review sorts a new, an identical, and a colliding song into their groups`() = runAppTest(pickedFiles = listOf(archive)) {
        startImport()
        onNodeWithText(pluralString(Res.plurals.import_review_conflicts, 1)).assertExists()
        onNodeWithText(pluralString(Res.plurals.import_review_already_there, 1)).assertExists()
        onNodeWithText(string(Res.string.import_review_name_taken_counts, 0, 1)).assertExists()
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).assertExists()
    }

    @Test
    fun `Import keeps clear of both edges of a narrow window when large text wraps it`() = runAppTest(
        window = TestWindow.PHONE,
        appearance = TestAppearance(language = AppLanguage.GERMAN, textScale = 2f),
        pickedFiles = listOf(archive),
    ) {
        startImport()
        val button = onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).fetchSemanticsNode().boundsInRoot
        assertTrue(button.left >= 16f && button.right <= TestWindow.PHONE.width.value - 16f, "Import stands from ${button.left} to ${button.right}.")
    }

    @Test
    fun `every tick box of the review says what it ticks`() = runAppTest(pickedFiles = listOf(archive)) {
        startImport()
        val boxes = onAllNodes(isToggleable()).fetchSemanticsNodes()
        assertTrue(boxes.isNotEmpty())
        boxes.forEach { box ->
            val isNamed = SemanticsProperties.ContentDescription in box.config || SemanticsProperties.Text in box.config
            assertTrue(isNamed, "A tick box at ${box.boundsInRoot} has no name.")
        }
    }

    @Test
    fun `a score of too many parts says in its row and its preview how many are left out`() = runAppTest(
        pickedFiles = listOf(ImportedFile("new.cho", resourceText("songs/$NEW_SONG").encodeToByteArray()), score(parts = 40)),
    ) {
        startImport()
        val leftOut = hasText(pluralString(Res.plurals.import_review_parts_left_out, 8), substring = true)
        onNode(hasScrollToIndexAction()).performScrollToNode(leftOut)
        onNode(leftOut and hasText(SCORE_TITLE, substring = true) and hasClickAction()).performClick()
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) { onAllNodesWithText(string(Res.string.import_preview_title)).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(pluralString(Res.plurals.import_review_parts_left_out, 8))).assertExists()
    }

    @Test
    fun `a score of too many parts picked alone says so in its preview, in a short window too`() = listOf(TestWindow.PHONE, TestWindow.PHONE_ON_ITS_SIDE).forEach { window ->
        runAppTest(window = window, pickedFiles = listOf(score(parts = 40))) {
            onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
            onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()
            val leftOut = hasText(pluralString(Res.plurals.import_review_parts_left_out, 8), substring = true)
            waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) { onAllNodes(leftOut).fetchSemanticsNodes().isNotEmpty() }
            assertTrue(textLayout(leftOut).isWhole, "$window: the note is cut short.")
        }
    }

    @Test
    fun `importing writes the new song and numbers the colliding one`() = runAppTest(pickedFiles = listOf(archive)) {
        val before = libraryContents()
        startImport()
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        waitForLibrary { songFileNames().size == before.size + 2 }
        assertEquals(
            before + mapOf(
                NEW_SONG to resourceText("songs/$NEW_SONG"),
                NUMBERED_COLLISION to resourceText("songs/$COLLISION"),
            ),
            libraryContents(),
        )
    }

    @Test
    fun `a confirmed replace overwrites the colliding file and nothing else`() = runAppTest(pickedFiles = listOf(archive)) {
        val before = libraryContents()
        startImport()
        onAllNodesWithText(string(Res.string.import_conflicts_keep_both)).onFirst().performClick()
        onNodeWithText(string(Res.string.import_conflicts_replace)).performClick()
        onNodeWithText(string(Res.string.import_review_name_taken_counts, 1, 0)).assertExists()
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        onNodeWithText(pluralString(Res.plurals.import_replace_title, 1)).assertExists()
        onNode(hasText(string(Res.string.import_conflicts_replace)) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        waitForLibrary { NEW_SONG in songFileNames() && libraryContents()[HOUSE_OF_THE_RISING_SUN] == resourceText("songs/$COLLISION") }
        assertEquals(
            before + mapOf(
                NEW_SONG to resourceText("songs/$NEW_SONG"),
                HOUSE_OF_THE_RISING_SUN to resourceText("songs/$COLLISION"),
            ),
            libraryContents(),
        )
    }

    @Test
    fun `nothing is written before the replace question is answered`() = runAppTest(pickedFiles = listOf(archive)) {
        val before = libraryContents()
        startImport()
        onAllNodesWithText(string(Res.string.import_conflicts_keep_both)).onFirst().performClick()
        onNodeWithText(string(Res.string.import_conflicts_replace)).performClick()
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        onNode(hasText(string(Res.string.cancel)) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        onAllNodesWithText(string(Res.string.import_conflicts_replace)).onFirst().performClick()
        onNodeWithText(string(Res.string.import_conflicts_keep_both)).performClick()
        onNodeWithText(string(Res.string.import_review_name_taken_counts, 0, 1)).assertExists()
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        // Library writes land on IO threads, so only the end state of a second, unquestioned import can show that the
        // first Import wrote nothing: a write before the answer would have replaced the demo song or numbered the new one.
        waitForLibrary { songFileNames().size == before.size + 2 }
        assertEquals(
            before + mapOf(
                NEW_SONG to resourceText("songs/$NEW_SONG"),
                NUMBERED_COLLISION to resourceText("songs/$COLLISION"),
            ),
            libraryContents(),
        )
    }

    @Test
    fun `a count in brackets stays in one piece at a large text size`() = runAppTest(
        pickedFiles = listOf(archive),
        appearance = TestAppearance(language = AppLanguage.GREEK, textScale = 2f),
    ) {
        startImport()
        val counts = string(Res.string.import_review_name_taken_counts, 0, 1)
        val layout = textLayout(hasText(counts))
        assertFalse((0 until layout.lineCount).any { counts[layout.getLineStart(it)] == ')' }, "A line of \"$counts\" starts with its bracket.")
    }

    @Test
    fun `a taken name's title gets the row's width, with its choice under it, in every language`() = APP_LANGUAGES.forEach { language ->
        listOf(1f, 1.3f).forEach { textScale ->
            runAppTest(pickedFiles = listOf(archive), appearance = TestAppearance(language = language, textScale = textScale)) {
                val case = "${language.id} at $textScale"
                startImport()
                // The summary leads the list, which the row's search below scrolls away.
                listOf(string(Res.string.import_review_summary_counts, 2, 0), string(Res.string.import_review_name_taken_counts, 0, 1)).forEach { counts ->
                    val layout = textLayout(hasText(counts))
                    (0 until layout.lineCount).forEach { line ->
                        val text = counts.substring(layout.getLineStart(line), layout.getLineEnd(line))
                        assertFalse(text.all { it.isDigit() || it.isWhitespace() || it == '\u00A0' }, "$case: a count stands alone on a line of \"$counts\".")
                    }
                }
                if (textScale > 1f && language in LONG_TITLE_LANGUAGES) {
                    assertTrue(textLayout(hasText(string(Res.string.import_review_title))).isWhole, "$case: the review's title is cut short.")
                }
                // The row, its choice included, is the review's last, below the bottom of a phone at a large text size.
                onNode(hasScrollToIndexAction()).performScrollToNode(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
                waitForIdle()
                // The colliding song's headline is the only text of the review naming it; the identical song is another.
                val headline = onNode(hasText(RISING_SUN_TITLE, substring = true), useUnmergedTree = true).fetchSemanticsNode()
                assertFalse(headline.textLayout.breaksAWord, "$case: \"${headline.textLayout.layoutInput.text}\" breaks a word.")
                // The row's choice is the only one: a group of one taken name has none for all of them.
                val choice = onAllNodes(hasText(string(Res.string.import_conflicts_keep_both)) and hasClickAction()).fetchSemanticsNodes().single()
                assertTrue(choice.boundsInRoot.top >= headline.boundsInRoot.bottom, "$case: the choice (${choice.boundsInRoot}) is beside the title (${headline.boundsInRoot}).")
            }
        }
    }

    @Test
    fun `a group's Select all fits beside its heading, in every language`() = APP_LANGUAGES.forEach { language ->
        listOf(1f, 1.3f).forEach { textScale ->
            runAppTest(pickedFiles = listOf(newSongsArchive), appearance = TestAppearance(language = language, textScale = textScale)) {
                val case = "${language.id} at $textScale"
                startImport()
                val heading = pluralString(Res.plurals.import_review_songs, 2)
                onNode(hasScrollToIndexAction()).performScrollToNode(hasText(heading))
                waitForIdle()
                // Every box starts ticked, so the button first reads Deselect all; once pressed, Select all.
                listOf(Res.string.deselect_all, Res.string.select_all).forEach { label ->
                    val text = string(label)
                    // The row measures both forms of the button to pick its layout; only the one shown is placed.
                    val button = onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().single { it.layoutInfo.isPlaced }
                    assertEquals(1, button.textLayout.lineCount, "$case: \"$text\" is broken onto ${button.textLayout.lineCount} lines.")
                    assertTrue(button.textLayout.isWhole, "$case: \"$text\" is cut short.")
                    val title = onNode(hasText(heading), useUnmergedTree = true).fetchSemanticsNode()
                    assertTrue(title.textLayout.isWhole, "$case: \"$heading\" is cut short beside \"$text\".")
                    val isApart = title.boundsInRoot.right <= button.boundsInRoot.left || button.boundsInRoot.right <= title.boundsInRoot.left
                    assertTrue(isApart, "$case: \"$heading\" runs under \"$text\".")
                    if (label == Res.string.deselect_all) {
                        onNode(hasText(text) and hasClickAction()).performClick()
                        waitForIdle()
                    }
                }
            }
        }
    }

    @Test
    fun `the tags sheet names the songs its tags go onto in full, in every language`() = APP_LANGUAGES.forEach { language ->
        runAppTest(pickedFiles = listOf(newSongsArchive), appearance = TestAppearance(language = language)) {
            startImport()
            val row = string(Res.string.import_review_tags)
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText(row))
            onNode(hasText(row) and hasClickAction()).performClick()
            waitForIdle()
            val subtitle = pluralString(Res.plurals.import_review_songs, 2)
            val node = onNode(hasText(subtitle) and hasAnyAncestor(isDialog()), useUnmergedTree = true).fetchSemanticsNode()
            assertTrue(node.textLayout.isWhole, "${language.id}: \"$subtitle\" is cut short.")
        }
    }

    @Test
    fun `a tag picked in the review is shown on its tile and written onto every song imported`() = runAppTest(pickedFiles = listOf(newSongsArchive)) {
        val before = songFileNames()
        startImport()
        val row = string(Res.string.import_review_tags)
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText(row))
        onNode(hasText(row) and hasClickAction()).performClick()
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).onLast().performTextInput("Sing")
        onNode(hasText("Singalong") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        onAllNodes(hasContentDescription(string(Res.string.close)) and hasAnyAncestor(isDialog())).onLast().performClick()
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodesWithText("Singalong", substring = true).fetchSemanticsNodes().isNotEmpty(), "The tag picked is not on the tile.")
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        waitForLibrary { (songFileNames() - before).size == 2 }
        val imported = (songFileNames() - before).map { File(songsFolder, it).readText() }
        assertTrue(imported.all { "{tag: Singalong}" in it }, imported.joinToString("\n---\n"))
    }

    /** Picks [archive] from the Songs screen's New menu, and waits for its review. */
    @Test
    fun `the review warns that setlists are switched off and says when a search matches no file`() = runAppTest(
        pickedFiles = listOf(setlistArchive),
        extraPreferences = mapOf("areSetlistsEnabled" to JsonPrimitive(false)),
    ) {
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) {
            onAllNodesWithText(string(Res.string.import_warning_setlists_off)).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(onAllNodesWithText(NEW_SONG_TITLE, substring = true).fetchSemanticsNodes().isNotEmpty(), "The new song is not listed.")
        onNode(hasSetTextAction()).performTextInput(NO_MATCH)
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) { onAllNodesWithText(string(Res.string.import_files_empty)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodesWithText(NEW_SONG_TITLE, substring = true).fetchSemanticsNodes().isEmpty(), "A song the search leaves out is still listed.")
    }

    @Test
    fun `a batch joining after Replace for all starts its taken names on Keep both and a song given twice says so`() = runAppTest(
        songs = listOf(LONG_ROAD),
        pickedFiles = listOf(twoCollisionsArchive),
    ) {
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) {
            onAllNodesWithText(string(Res.string.import_review_name_taken_counts, 0, 2)).fetchSemanticsNodes().isNotEmpty()
        }
        // The group's own choice, above its rows.
        onAllNodesWithText(string(Res.string.import_conflicts_keep_both)).onFirst().performClick()
        onNodeWithText(string(Res.string.import_conflicts_replace)).performClick()
        onNodeWithText(string(Res.string.import_review_name_taken_counts, 2, 0)).assertExists()
        // As a file dropped on the window or opened with the app while the review is on screen.
        runOnIdle {
            val road = rewritten(resourceText("songs/$LONG_ROAD"))
            viewModel.importController.importFiles(listOf(ImportedFile(name = "more.zip", bytes = zipOf("road.cho" to road))))
        }
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) {
            onAllNodesWithText(string(Res.string.import_review_name_taken_counts, 2, 1)).fetchSemanticsNodes().isNotEmpty()
        }
        val repeated = pluralString(Res.plurals.import_review_repeated, 2)
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText(repeated, substring = true))
        onNodeWithText(repeated, substring = true).assertExists()
    }

    private fun AppTestScope.startImport() {
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        // In the menu's popup: the demo library is two songs, so the list under it ends in a hint with the same button.
        onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()
        waitUntil(timeoutMillis = REVIEW_TIMEOUT_MILLIS) {
            onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Every song file of the library with its text. */
    private fun AppTestScope.libraryContents() = songFileNames().associateWith { File(songsFolder, it).readText() }

    private val archive
        get() = ImportedFile(
            name = "songs.zip",
            bytes = zipOf(
                "new.cho" to resourceText("songs/$NEW_SONG"),
                "identical.cho" to demoSongText(HOME_ON_THE_RANGE),
                "colliding.cho" to resourceText("songs/$COLLISION"),
            ),
        )

    /** Both demo songs rewritten under their own names, and a song no library has, given twice. */
    private val twoCollisionsArchive
        get() = ImportedFile(
            name = "songs.zip",
            bytes = zipOf(
                "colliding.cho" to resourceText("songs/$COLLISION"),
                "range.cho" to rewritten(demoSongText(HOME_ON_THE_RANGE)),
                "new.cho" to resourceText("songs/$NEW_SONG"),
                "new_again.cho" to resourceText("songs/$NEW_SONG"),
            ),
        )

    private fun rewritten(text: String) = "$text\n{comment: Rewritten}\n"

    /** A song no library has and a setlist, which a library with its setlists switched off is warned about. */
    private val setlistArchive
        get() = ImportedFile(
            name = "evening.zip",
            bytes = zipOf(
                "new.cho" to resourceText("songs/$NEW_SONG"),
                "two_songs.setlist.json" to resourceText("setlists/campfire_tests-two_songs.setlist.json"),
            ),
        )

    /** Two songs no library has, so that their group has a Select all. */
    private val newSongsArchive
        get() = ImportedFile(
            name = "songs.zip",
            bytes = zipOf(
                "new.cho" to resourceText("songs/$NEW_SONG"),
                "long_road.cho" to resourceText("songs/campfire_tests-the_long_road_north.cho"),
            ),
        )

    /** A score of [parts] parts, of which a song keeps 32. */
    private fun score(parts: Int) = ImportedFile(
        name = "chorale.musicxml",
        bytes = buildString {
            append("<score-partwise><work><work-title>$SCORE_TITLE</work-title></work><part-list>")
            repeat(parts) { append("<score-part id=\"P$it\"><part-name>Part $it</part-name></score-part>") }
            append("</part-list>")
            repeat(parts) {
                append("<part id=\"P$it\"><measure number=\"1\"><attributes><divisions>1</divisions></attributes>")
                append("<note><pitch><step>C</step><octave>5</octave></pitch><duration>4</duration><type>whole</type></note></measure></part>")
            }
            append("</score-partwise>")
        }.encodeToByteArray(),
    )

    private fun zipOf(vararg entries: Pair<String, String>) = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.encodeToByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()
}

/** A song no library has; the import names it after its header. */
private const val NEW_SONG = "campfire_tests-a_new_song.cho"

/** A song whose header names it after a demo song it does not match. */
private const val COLLISION = "house_of_the_rising_sun_rewritten.cho"
private val NUMBERED_COLLISION = File(HOUSE_OF_THE_RISING_SUN).nameWithoutExtension + "_2.cho"
private const val LONG_ROAD = "campfire_tests-the_long_road_north.cho"
private const val SCORE_TITLE = "Forty Part Chorale"
private const val NO_MATCH = "Nothing is named like this"
private const val NEW_SONG_TITLE = "A New Song"
private const val REVIEW_TIMEOUT_MILLIS = 10_000L

/** The languages whose title for the review was cut short at a large text size, shortened since. */
private val LONG_TITLE_LANGUAGES = setOf(AppLanguage.SPANISH, AppLanguage.HUNGARIAN, AppLanguage.ITALIAN)
