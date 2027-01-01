/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.drawing_eraser
import com.pandulapeter.campfire.presentation.resources.drawing_nothing_here
import com.pandulapeter.campfire.presentation.resources.drawing_not_kept
import com.pandulapeter.campfire.presentation.resources.drawing_pen
import com.pandulapeter.campfire.presentation.resources.drawing_remove_all
import com.pandulapeter.campfire.presentation.resources.error_operation_failed
import com.pandulapeter.campfire.presentation.resources.export_song_saved
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_text_size_increase
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.handleKeyEvent
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.openAppLink
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive

/** Drawing on a song: written into its file above the line drawn on as the drawing ends, and shown on the page from then on. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal class SongDrawingTest {

    @Test
    fun `a stroke over a line is written above it by Save, and is still on the page once the song is read again`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val before = songFile().readText()
        val line = firstLine()
        startDrawing()
        assertEquals(line, firstLine(), "The page moved as drawing started.")
        drawOver(line)
        assertTrue(redIn(line) > 0, "The stroke is not on the page while drawing.")
        assertEquals(before, songFile().readText(), "The song was written before drawing ended.")
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        val written = songFile().readText().lines()
        assertTrue(FIRST_WORDS in written[written.indexOfFirst { MARK in it } + 1].replace(CHORD, ""), "The stroke is not above the line drawn on.")
        assertEquals(before, written.filterNot { MARK in it }.joinToString("\n"))
        restart()
        waitUntil(timeoutMillis = WAIT_MILLIS) { redIn(line) > 0 }
    }

    @Test
    fun `a link opened while drawing saves the strokes and leaves the song without asking`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        runOnIdle { viewModel.openAppLink(link = "campfire://songs", clipboard = { error("No link here pastes.") }) }
        waitForLibrary { MARK in songFile().readText() }
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.navigator.backStack.lastOrNull() == CampfireDestination.Songs }
        assertNull(viewModel.dialogHost.visibleDialog.value)
    }

    @Test
    fun `a stroke undone or erased leaves the file as it was, and a step back ends the drawing with what is left`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val before = songFile().readText()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        assertTrue(redIn(line) > 0)
        tap(hasContentDescription(string(Res.string.song_editor_undo)))
        assertEquals(0, redIn(line))
        drawOver(line)
        pickEraser()
        drawOver(line)
        assertEquals(0, redIn(line))
        pressBack()
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.songs_actions))).assertExists()
        assertEquals(before, songFile().readText())
    }

    @Test
    fun `strokes the file already has are shown while drawing and can be erased`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val before = songFile().readText()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        closeDrawing()
        startDrawing()
        assertTrue(redIn(line) > 0, "The strokes went as drawing started again.")
        pickEraser()
        drawOver(line)
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { songFile().readText() == before }
    }

    @Test
    fun `a pen draws beside the hand resting on the page - which draws nothing itself from then on`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val line = firstLine()
        startDrawing()
        val palm = Offset(300f, 460f)
        fun pen(x: Float, isPressed: Boolean = true) = ComposeScenePointer(PointerId(2), Offset(line.left + x, line.bottom - 8f), pressed = isPressed, type = PointerType.Stylus)
        fun hand(x: Float, isPressed: Boolean = true) = ComposeScenePointer(PointerId(1), palm + Offset(x, 0f), pressed = isPressed, type = PointerType.Touch)
        sendPointers(PointerEventType.Press, hand(0f))
        sendPointers(PointerEventType.Press, hand(3f), pen(10f))
        (2..11).forEach { sendPointers(PointerEventType.Move, hand(3f * it), pen(10f * it)) }
        sendPointers(PointerEventType.Release, hand(36f), pen(110f, isPressed = false))
        sendPointers(PointerEventType.Release, hand(36f, isPressed = false))
        assertTrue(redIn(line) > 0, "The pen drew nothing.")
        // The hand set down again before the pen is.
        sendPointers(PointerEventType.Press, hand(0f))
        sendPointers(PointerEventType.Move, hand(-60f))
        sendPointers(PointerEventType.Release, hand(-60f, isPressed = false))
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        assertEquals(1, songFile().readLines().count { MARK in it })
    }

    @Test
    fun `a second finger gives the stroke up`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val line = firstLine()
        startDrawing()
        onRoot().performTouchInput {
            down(0, Offset(line.left + 10f, line.bottom - 8f))
            moveTo(0, Offset(line.left + 60f, line.bottom - 8f))
            down(1, Offset(line.left + 10f, line.bottom + 90f))
            moveTo(0, Offset(line.left + 110f, line.bottom - 8f))
            up(0)
            up(1)
        }
        assertEquals(0, redIn(line))
        onNode(hasContentDescription(string(Res.string.song_editor_undo))).assertIsNotEnabled()
    }

    @Test
    fun `a wavering stroke held still is straightened and its end follows the finger - as one step to undo`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val line = firstLine()
        val y = line.bottom - 8f
        startDrawing()
        fun draw(isHeld: Boolean) {
            onRoot().performTouchInput {
                down(Offset(line.left + 10f, y))
                (1..10).forEach { moveTo(Offset(line.left + 10f + 8f * it, y + if (it % 2 == 0) 0f else 6f)) }
            }
            if (isHeld) mainClock.advanceTimeBy(600)
            onRoot().performTouchInput {
                moveTo(Offset(line.left + 120f, y + 3f))
                up()
            }
            waitForIdle()
        }
        draw(isHeld = true)
        tap(hasContentDescription(string(Res.string.song_editor_undo)))
        assertEquals(0, redIn(line), "The straight stroke took more than one step to undo.")
        draw(isHeld = false)
        draw(isHeld = true)
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        val (wavering, straight) = songFile().readLines().filter { MARK in it }.map { mark -> mark.substringAfter("path=\"").substringBefore('"').split(' ').map { it.toInt() } }
        assertTrue(wavering.size > 4, "The stroke not held was straightened: $wavering")
        assertEquals(4, straight.size, "The stroke held is not a straight line: $straight")
        assertEquals(0, straight[3], "The straight stroke is not level: $straight")
        val width = { path: List<Int> -> path.drop(2).chunked(2).sumOf { it.first() } }
        assertEquals(width(wavering), width(straight), "The end of the straight stroke did not follow the finger.")
    }

    @Test
    fun `with a mouse and a keyboard the wheel still moves the page - Ctrl and Z take a stroke back and the other buttons draw nothing`() = runAppTest(
        window = TestWindow(width = 520.dp, height = 480.dp),
        songLayout = SongLayout.CONTINUOUS,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to LONG_SONG.encodeToByteArray()),
    ) {
        openSong()
        startDrawing()
        val line = firstLine()
        fun drag(button: MouseButton) = onRoot().performMouseInput {
            moveTo(Offset(line.left + 10f, line.bottom - 8f))
            press(button)
            moveTo(Offset(line.left + 60f, line.bottom - 8f))
            moveTo(Offset(line.left + 110f, line.bottom - 8f))
            release(button)
        }
        drag(MouseButton.Secondary)
        assertEquals(0, redIn(line))
        drag(MouseButton.Primary)
        assertTrue(redIn(line) > 0)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertEquals(0, redIn(line))
        onRoot().performMouseInput { scroll(300f) }
        waitForIdle()
        assertTrue(firstLine().top < line.top, "The page did not scroll while drawing.")
    }

    @Test
    fun `a page of nothing but comments says so instead of drawing`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to COMMENTS.encodeToByteArray())) {
        openSong()
        startDrawing()
        onNode(hasContentDescription(string(Res.string.save))).assertExists()
        onRoot().performTouchInput { swipe(start = Offset(60f, 200f), end = Offset(200f, 220f), durationMillis = 200) }
        waitForIdle()
        onNode(hasText(string(Res.string.drawing_nothing_here))).assertExists()
        assertFalse(MARK in songFile().readText())
        pressBack()
        assertEquals(COMMENTS, songFile().readText())
        onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
    }

    @Test
    fun `strokes over a tab and a grid are written above where each starts and are on them once the song is read again`() =
        runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to TABS.encodeToByteArray())) {
            openSong()
            waitForIdle()
            fun placeOf(description: String) = onAllNodes(hasContentDescription(description, substring = true)).fetchSemanticsNodes().first().boundsInRoot
            val tab = placeOf("e|---0---|")
            val grid = placeOf("C, ")
            startDrawing()
            listOf(tab, grid).forEach {
                drawOver(it)
                assertTrue(redIn(it) > 0, "The stroke is not on the page while drawing.")
            }
            tap(hasContentDescription(string(Res.string.save)))
            waitForLibrary { MARK in songFile().readText() }
            val written = songFile().readText().lines()
            assertEquals(listOf("{sot}", "{sog}"), written.indices.filter { MARK in written[it] }.map { written[it + 1] })
            assertEquals(TABS, written.filterNot { MARK in it }.joinToString("\n"))
            restart()
            waitUntil(timeoutMillis = WAIT_MILLIS) { redIn(tab) > 0 && redIn(grid) > 0 }
        }

    @Test
    fun `strokes on a tab for one instrument are not on the one for another that takes its place`() =
        runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to INSTRUMENT_TABS.encodeToByteArray())) {
            openSong()
            waitForIdle()
            fun placeOf(description: String) = onAllNodes(hasContentDescription(description, substring = true)).fetchSemanticsNodes().firstOrNull()?.boundsInRoot
            val guitar = checkNotNull(placeOf("e|---0---|"))
            startDrawing()
            drawOver(guitar)
            tap(hasContentDescription(string(Res.string.save)))
            waitForLibrary { MARK in songFile().readText() }
            runOnIdle { viewModel.preferencesController.setInstrument(UserPreferences.Instrument.UKULELE) }
            waitUntil(timeoutMillis = WAIT_MILLIS) { placeOf("A|---5---|") != null }
            assertEquals(0, redHeight())
            runOnIdle { viewModel.preferencesController.setInstrument(UserPreferences.Instrument.GUITAR) }
            waitUntil(timeoutMillis = WAIT_MILLIS) { placeOf("e|---0---|")?.let { redIn(it) > 0 } == true }
        }

    @Test
    fun `a stroke is drawn whole past the edge of a chorus’s card`() = runAppTest(
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.replace("_of_verse", "_of_chorus").encodeToByteArray()),
    ) {
        openSong()
        val words = onAllNodes(hasText("In New Orleans", substring = true)).fetchSemanticsNodes().first().boundsInRoot
        val far = Rect(left = words.left, top = words.bottom + 60f * density.density, right = words.left + 40f, bottom = words.bottom + 90f * density.density)
        startDrawing()
        onRoot().performTouchInput { swipe(start = Offset(words.left + 20f, words.top), end = Offset(words.left + 20f, far.bottom), durationMillis = 200) }
        assertTrue(redIn(far) > 0, "The stroke is cut while drawing.")
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        waitUntil(timeoutMillis = WAIT_MILLIS) { redIn(far) > 0 }
    }

    @Test
    fun `a stroke drawn from a line over the picture under it is seen on the picture - which a long press still opens`() = runAppTest(
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.replace("{end_of_verse}", "{end_of_verse}\n{image: src=$PICTURE}").encodeToByteArray(), "files/$PICTURE" to picture()),
    ) {
        openSong()
        val picture = hasContentDescription(string(Res.string.song_image))
        val bounds = onNode(picture).fetchSemanticsNode().boundsInRoot
        val words = firstLine()
        startDrawing()
        onRoot().performTouchInput { swipe(start = Offset(words.left + 20f, words.top), end = Offset(words.left + 20f, bounds.center.y), durationMillis = 200) }
        // The picture has its place before it is loaded, and is drawn only after.
        waitUntil("The stroke is hidden by the picture while drawing.", timeoutMillis = WAIT_MILLIS) { redRowsOverPicture() > bounds.height / 3 }
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        closeDrawing()
        assertTrue(redRowsOverPicture() > bounds.height / 3, "The stroke is hidden by the picture on the page.")
        onNode(picture).performTouchInput { longClick() }
        waitForIdle()
        onNode(picture and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun `a stroke of one line is seen over a picture among the words of the next, on a chorus’s card too`() = runAppTest(
        libraryFiles = mapOf(
            "songs/$HOUSE_OF_THE_RISING_SUN" to SONG.replace("_of_verse", "_of_chorus")
                .replace("[Am]There", "$MARK tool=\"pen\" color=\"red\" at=\"3\" path=\"0 0 0 200\"}\n[Am]There")
                .replace("In New", "<img src=\"$PICTURE\" width=\"80\" height=\"80\"/> In New").encodeToByteArray(),
            "files/$PICTURE" to picture(),
        ),
    ) {
        openSong()
        waitUntil(timeoutMillis = WAIT_MILLIS) { redRowsOverPicture() > 5 }
    }

    @Test
    fun `a stroke on the second page is written on a line of that page`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to LONG_SONG.encodeToByteArray())) {
        openSong()
        startDrawing()
        tap(hasContentDescription(string(Res.string.song_details_next_page)) and hasClickAction())
        onRoot().performTouchInput { swipe(start = Offset(20f, 110f), end = Offset(150f, 110f), durationMillis = 200) }
        waitForIdle()
        val shown = onAllNodes(hasContentDescription("Line ", substring = true)).fetchSemanticsNodes().filter { it.boundsInRoot.width > 0 && it.boundsInRoot.left >= 0 }.flatMap { node -> node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        val lines = songFile().readLines()
        val drawnOn = lines[lines.indexOfFirst { MARK in it } + 1]
        assertTrue(shown.any { drawnOn.replace(CHORD, "") in it }, "$drawnOn is not among $shown")
    }

    @Test
    fun `while a song of a setlist is drawn on the controls around it rest and no step leaves it`() = runAppTest(
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf(
            "songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray(),
            "songs/other.cho" to "{title: Another song}\n\n[C]Other words\n".encodeToByteArray(),
            "setlists/both.setlist.json" to """{"title": "Both", "songs": [{"file": "$HOUSE_OF_THE_RISING_SUN", "transposition": 0}, {"file": "other.cho", "transposition": 0}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        openSong()
        val next = hasContentDescription(string(Res.string.song_details_next_song)) and hasClickAction()
        val nextButton = onAllNodes(next).onLast().fetchSemanticsNode().boundsInRoot.center
        val line = firstLine()
        startDrawing()
        assertTrue(onAllNodes(next).fetchSemanticsNodes().isEmpty(), "The setlist's next song can be stepped to while drawing.")
        drawOver(line)
        onRoot().performTouchInput { click(nextButton) }
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionRight) } }
        repeat(3) { onRoot().performKeyInput { pressKey(Key.DirectionDown) } }
        waitForIdle()
        assertTrue(redIn(line) > 0, "The page left the song drawn on.")
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
        closeDrawing()
        assertFalse(MARK in File(songsFolder, "other.cho").readText())
        onAllNodes(next).onLast().performTouchInput { click() }
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasContentDescription("Other words", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a sideways swipe leaves neither the song of a setlist drawn on nor its strokes, by the page or by the column`() = PageTurn.entries.forEach { pageTurn ->
        runAppTest(
            platform = ImpersonatedPlatform.WINDOWS,
            pageTurn = pageTurn,
            libraryFiles = mapOf(
                "songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray(),
                "songs/other.cho" to "{title: Another song}\n\n[C]Other words\n".encodeToByteArray(),
                "setlists/both.setlist.json" to """{"title": "Both", "songs": [{"file": "$HOUSE_OF_THE_RISING_SUN", "transposition": 0}, {"file": "other.cho", "transposition": 0}]}""".encodeToByteArray(),
            ),
        ) {
            tap(hasText(string(Res.string.setlists)) and hasClickAction())
            openSong()
            startDrawing()
            drawOver(firstLine())
            onRoot().performMouseInput {
                moveTo(center)
                repeat(20) { scroll(5f, ScrollWheel.Horizontal) }
            }
            assertTrue(redIn(firstLine()) > 0, "The page left the song drawn on, turned by $pageTurn.")
            assertEquals(SONG, songFile().readText(), "The strokes were saved unasked.")
            onNode(hasContentDescription(string(Res.string.save))).assertExists()
        }
    }

    @Test
    fun `Save says so and draws on - and what is drawn after it is what a step back asks about and Discard gives up`() = runAppTest(
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray()),
    ) {
        openSong()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }
        waitForLibrary { MARK in songFile().readText() }
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.export_song_saved))).fetchSemanticsNodes().isNotEmpty() }
        val saved = songFile().readText()
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.save))).assertIsNotEnabled()
        onNode(hasContentDescription(string(Res.string.song_editor_undo))).assertIsEnabled()
        assertTrue(redIn(line) > 0, "The stroke went as it was saved.")
        tap(hasContentDescription(string(Res.string.song_editor_undo)))
        assertEquals(0, redIn(line))
        onNode(hasContentDescription(string(Res.string.save))).assertIsEnabled()
        pressBack()
        waitForIdle()
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction())
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
        waitForLibrary { songFile().readText() == saved }
        assertTrue(redIn(line) > 0, "Discard gave up the stroke that was saved.")
        // Or the first save's message would pass for the second's.
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.export_song_saved))).fetchSemanticsNodes().isEmpty() }
        startDrawing()
        drawOver(Rect(left = line.left, top = line.top + 60f, right = line.right, bottom = line.bottom + 60f))
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { songFile().readLines().count { MARK in it } == 2 }
        closeDrawing()
    }

    @Test
    fun `Escape asks about strokes not saved and discarding them leaves the song open and its file as it was`() = runAppTest(
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray()),
    ) {
        fun pressEscape() = runOnIdle { viewModel.handleKeyEvent(KeyEvent(key = Key.Escape, type = KeyEventType.KeyDown), onExit = {}) }
        openSong()
        val line = firstLine()
        startDrawing()
        pressEscape()
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
        assertEquals(line, firstLine(), "Escape left the song rather than the drawing.")
        startDrawing()
        drawOver(line)
        // The app put in the background meanwhile, which writes what a killed process would lose.
        runBlocking { viewModel.settleSynchronizationBeforeExit() }
        assertTrue(MARK in songFile().readText())
        pressEscape()
        waitForIdle()
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction())
        waitForLibrary { songFile().readText() == SONG }
        assertEquals(0, redIn(line))
        startDrawing()
        drawOver(line)
        pressEscape()
        waitForIdle()
        tap(hasText(string(Res.string.save)) and hasClickAction())
        waitForLibrary { MARK in songFile().readText() }
        assertEquals(line, firstLine())
    }

    @Test
    fun `no key plays the song or changes how it is played while it is drawn on`() = runAppTest(
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray()),
    ) {
        val overrides = viewModel.overrides
        val tempos = overrides.tempos.value
        val transpositions = overrides.transpositions.value
        fun isClickPlaying() = viewModel.metronomeController.metronomePlayback.value is MetronomePlayback.Playing
        openSong()
        startDrawing()
        // Each key by itself, since the tuner opening would stop a click.
        listOf(KeyShortcut.METRONOME, KeyShortcut.PLAY).forEach {
            pressShortcut(it)
            assertFalse(isClickPlaying(), "$it plays.")
        }
        listOf(KeyShortcut.TAP_TEMPO, KeyShortcut.TAP_TEMPO, KeyShortcut.TRANSPOSE_UP, KeyShortcut.TUNER).forEach(::pressShortcut)
        assertEquals(tempos, overrides.tempos.value)
        assertEquals(transpositions, overrides.transpositions.value)
        assertNull(viewModel.dialogHost.visibleDialog.value)
        tap(hasContentDescription(string(Res.string.close)))
        waitForIdle()
        pressShortcut(KeyShortcut.METRONOME)
        waitUntil(timeoutMillis = WAIT_MILLIS) { isClickPlaying() }
        pressShortcut(KeyShortcut.TRANSPOSE_UP)
        waitUntil(timeoutMillis = WAIT_MILLIS) { overrides.transpositions.value != transpositions }
        pressShortcut(KeyShortcut.TUNER)
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.dialogHost.visibleDialog.value is DialogType.Tuner }
    }

    @Test
    fun `a bar of a grid highlighted inside its box is seen`() = runAppTest(
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to TABS.replace("{sog}", "$MARK tool=\"highlighter\" color=\"yellow\" bar=\"0\" path=\"-50 0 100 0\"}\n{sog}").encodeToByteArray()),
    ) {
        openSong()
        waitForIdle()
        val map = captureWindow().toPixelMap()
        val highlighted = (0 until map.height).sumOf { y -> (0 until map.width).count { x -> map[x, y].let { it.red > 0.9f && it.green > 0.75f && it.red - it.blue > 0.2f } } }
        assertTrue(highlighted > 50, "Only $highlighted pixels are highlighted.")
    }

    @Test
    fun `the visual editor shows what is drawn as long as the drawings are switched on`() = runAppTest(
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.replace("In New", "$MARK tool=\"pen\" color=\"red\" at=\"3\" path=\"0 100 0 200\"}\nIn New").encodeToByteArray()),
    ) {
        openEditor()
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        scrollPastSongHeading()
        assertTrue(redHeight() > 0, "The visual editor does not show the stroke.")
        runOnIdle { viewModel.preferencesController.setDrawingsEnabled(false) }
        waitUntil(timeoutMillis = WAIT_MILLIS) { redHeight() == 0 }
    }

    @Test
    fun `every stroke is removed at once from a phone’s bar - and brought back by an undo and taken by a redo`() = runAppTest(
        window = TestWindow(width = 360.dp, height = 640.dp),
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray()),
    ) {
        openSong()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        tap(hasContentDescription(string(Res.string.drawing_pen)))
        tap(hasText(string(Res.string.drawing_remove_all)))
        assertEquals(0, redIn(line))
        tap(hasContentDescription(string(Res.string.song_editor_undo)))
        assertTrue(redIn(line) > 0, "The undo brought nothing back.")
        tap(hasContentDescription(string(Res.string.song_editor_redo)))
        assertEquals(0, redIn(line))
        assertTrue(onNode(hasContentDescription(string(Res.string.save))).fetchSemanticsNode().boundsInRoot.right <= 360f * density.density)
    }

    @Test
    fun `a stroke grows with the text while the song is open`() = runAppTest(
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.replace("In New", "$MARK tool=\"pen\" color=\"red\" at=\"3\" path=\"0 100 0 200\"}\nIn New").encodeToByteArray()),
    ) {
        openSong()
        firstLine()
        val before = redHeight()
        assertTrue(before > 0, "The stroke is not on the page.")
        tap(hasContentDescription(string(Res.string.songs_actions)))
        repeat(5) { tap(hasContentDescription(string(Res.string.song_details_text_size_increase))) }
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = WAIT_MILLIS) { redHeight() > before * 1.2f }
    }

    @Test
    fun `strokes that could not be written are written once drawing goes on and ends again`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        // Windows has no folder that refuses a write, but refuses to replace a file somebody holds open.
        val heldOpen = songFile().inputStream()
        songsFolder.setWritable(false)
        try {
            tap(hasContentDescription(string(Res.string.save)))
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.error_operation_failed))).fetchSemanticsNodes().isNotEmpty() }
            // The failure is said before the strokes are kept beside the file, and Save waits for that.
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.save)) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasText(string(Res.string.export_song_saved))).assertDoesNotExist()
            pressBack()
            waitForIdle()
            tap(hasText(string(Res.string.save)) and hasClickAction())
            waitForIdle()
            onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
        } finally {
            songsFolder.setWritable(true)
            heldOpen.close()
        }
        assertFalse(MARK in songFile().readText())
        startDrawing()
        assertTrue(redIn(line) > 0, "The strokes went with the failed write.")
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() }
    }

    @Test
    fun `closing the app while drawing writes what is drawn`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        startDrawing()
        drawOver(firstLine())
        runBlocking { viewModel.settleSynchronizationBeforeExit() }
        assertTrue(MARK in songFile().readText(), "The process would have ended without the stroke.")
    }

    @Test
    fun `read only mode arriving from another device writes what was drawn before it and ends the drawing`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        startDrawing()
        drawOver(firstLine())
        runOnIdle { viewModel.preferencesController.setPerformanceModeEnabled(true) }
        waitForLibrary { MARK in songFile().readText() }
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
    }

    @Test
    fun `a song deleted elsewhere while it is drawn on says that the drawing is not kept`() = assertDrawingNotKept(songFileNames = emptySet()) { it.delete() }

    @Test
    fun `a song renamed elsewhere while it is drawn on says so too and keeps its new file as it came`() =
        assertDrawingNotKept(songFileNames = setOf("renamed.cho")) { it.renameTo(File(it.parentFile, "renamed.cho")) }

    /** Draws on the first song of a setlist and on the same song opened from the library, [change]d on disk as a sync run would have it. */
    private fun assertDrawingNotKept(songFileNames: Set<String>, change: (File) -> Unit) = listOf(false, true).forEach { isInSetlist ->
        runAppTest(
            libraryFiles = mapOf(
                "songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray(),
                "songs/other.cho" to "{title: Another song}\n\n[C]Other words\n".encodeToByteArray(),
                "setlists/both.setlist.json" to """{"title": "Both", "songs": [{"file": "$HOUSE_OF_THE_RISING_SUN", "transposition": 0}, {"file": "other.cho", "transposition": 0}]}""".encodeToByteArray(),
            ),
        ) {
            val others = songFileNames() - HOUSE_OF_THE_RISING_SUN
            if (isInSetlist) tap(hasText(string(Res.string.setlists)) and hasClickAction())
            openSong()
            startDrawing()
            drawOver(firstLine())
            change(songFile())
            runOnIdle { viewModel.libraryState.refresh() }
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.drawing_not_kept))).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
            assertEquals(others + songFileNames, songFileNames())
            songFileNames.forEach { assertEquals(SONG, File(songsFolder, it).readText()) }
        }
    }

    @Test
    fun `read only mode offers no drawing`() = runAppTest(extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true))) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        onNode(hasText(string(Res.string.song_details_draw))).assertDoesNotExist()
    }

    @Test
    fun `with the drawings switched off none is offered`() = runAppTest(extraPreferences = mapOf("areDrawingsEnabled" to JsonPrimitive(false))) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        onNode(hasText(string(Res.string.song_details_draw))).assertDoesNotExist()
    }

    private fun AppTestScope.songFile() = File(songsFolder, HOUSE_OF_THE_RISING_SUN)

    private fun AppTestScope.startDrawing() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasAnyAncestor(isPopup()))
        waitForIdle()
    }

    /** Right after a Save, with nothing left to save, which is not asked about. */
    private fun AppTestScope.closeDrawing() {
        // The file has the strokes a moment before the app counts them as saved, which its message says.
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.export_song_saved))).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        tap(hasContentDescription(string(Res.string.close)))
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.save))).assertDoesNotExist()
    }

    /** From the menu a phone's bar holds the tools in, opened by the one drawn with. */
    private fun AppTestScope.pickEraser() {
        tap(hasContentDescription(string(Res.string.drawing_pen)))
        tap(hasText(string(Res.string.drawing_eraser)))
        waitForIdle()
    }

    private fun AppTestScope.firstLine(): Rect {
        waitForIdle()
        return onAllNodes(hasContentDescription("There", substring = true)).fetchSemanticsNodes().first().boundsInRoot
    }

    private fun AppTestScope.drawOver(line: Rect) {
        val y = line.bottom - 8f
        onRoot().performTouchInput { swipe(start = Offset(line.left + 10f, y), end = Offset(line.left + 110f, y), durationMillis = 200) }
        waitForIdle()
    }

    /** How many pixels of [line] are as red as the pen. */
    private fun AppTestScope.redIn(line: Rect): Int {
        waitForIdle()
        val map = captureWindow().toPixelMap()
        return (line.left.toInt() until line.right.toInt()).sumOf { x -> (line.top.toInt() until line.bottom.toInt()).count { y -> map[x, y].isRed } }
    }

    /** How many rows of the window hold a pixel as red as the pen. */
    private fun AppTestScope.redHeight(): Int {
        waitForIdle()
        val map = captureWindow().toPixelMap()
        return (0 until map.height).count { y -> (0 until map.width).any { x -> map[x, y].isRed } }
    }

    /** How many rows of the window hold a pixel as red as the pen between two as green as the [picture]. */
    private fun AppTestScope.redRowsOverPicture(): Int {
        waitForIdle()
        val map = captureWindow().toPixelMap()
        return (0 until map.height).count { y ->
            val green = (0 until map.width).filter { x -> map[x, y].isPicture }
            green.isNotEmpty() && (green.first()..green.last()).any { x -> map[x, y].isRed }
        }
    }

    /** A picture of nothing but one green, as no other pixel of the app is. */
    private fun picture(): ByteArray {
        val image = BufferedImage(PICTURE_PIXELS, PICTURE_PIXELS, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until PICTURE_PIXELS) for (x in 0 until PICTURE_PIXELS) image.setRGB(x, y, 0x00C800)
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    private val Color.isPicture get() = green - maxOf(red, blue) > 0.6f

    /** A thin stroke lying between two rows of pixels is paler on each and still counts; the chords' brown never does. */
    private val Color.isRed get() = red - maxOf(green, blue) > 0.42f
}

private const val SONG = "{title: House of the Rising Sun}\n{artist: Traditional American}\n\n{start_of_verse}\n[Am]There is a [C]house\nIn New Orleans\n{end_of_verse}\n"
private val LONG_SONG = "{title: House of the Rising Sun}\n\n" + List(12) { verse -> "{sov}\n" + (if (verse == 0) "[Am]There is a house\n" else "") + List(4) { "[C]Line ${verse * 4 + it + 100}\n" }.joinToString("") + "{eov}\n" }.joinToString("\n")
private const val TABS = "{title: House of the Rising Sun}\n\n{sot}\ne|---0---|\nB|---1---|\nG|---1---|\nD|---1---|\nA|---1---|\nE|---1---|\n{eot}\n\n{sog}\n| C | G |\n{eog}\n"
private const val INSTRUMENT_TABS = "{title: House of the Rising Sun}\n\n{start_of_tab-guitar}\ne|---0---|\nB|---1---|\nG|---1---|\nD|---1---|\nA|---1---|\nE|---1---|\n{end_of_tab-guitar}\n\n{start_of_tab-ukulele}\nA|---5---|\nE|---1---|\nC|---1---|\nG|---1---|\n{end_of_tab-ukulele}\n"
private val COMMENTS = "{title: House of the Rising Sun}\n\n" + List(60) { "{c: Remark ${it + 1}}\n" }.joinToString("") + "\n[C]Some words\n"
private const val PICTURE = "0123456789abcdef.png"
private const val PICTURE_PIXELS = 200
private const val MARK = "{x_campfire_mark:"
private const val FIRST_WORDS = "There is a house"
private val CHORD = Regex("\\[[^]]*]")
private const val WAIT_MILLIS = 10_000L
