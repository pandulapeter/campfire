/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cover_art_address_mode
import com.pandulapeter.campfire.presentation.resources.setlists_search
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.offlineFakes
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.seedsOf
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.testing.HardName
import org.jetbrains.compose.resources.StringResource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_reset
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_reset
import kotlin.test.assertTrue

/**
 * Every field outside the song editor (each search, and each field of each form and dialog the screen tour opens) holds
 * exactly what was typed: letters and words of the app's languages coming faster than frames are drawn, at the end, in
 * the middle, and over a selection, letters waiting for their accent and words a phone's keyboard still composes, Backspace, and Undo
 * with its Redo, held against the text as a plain string, and still there once the screen is put back from its saved state. A field of
 * digits holds what the same digits typed one by one, each settled, leave in it.
 *
 * A caret moved, or a word a keyboard takes up, changes nothing, least of all a year, a tempo, or a duration of the file's that nobody
 * could type there.
 *
 * A field opened on a text longer than anybody may type there loses nothing of it, and takes no more than was taken out.
 *
 * What is lost where a second edit comes before the next frame, a Backspace putting back the very text and caret last drawn (which
 * Compose does not report), is known and not typed here (`eraseSome`).
 */
internal class FormTypingTest {

    @Test
    fun `every field outside the editor holds what is typed into it on a desktop`() = assertHoldsTyping(ImpersonatedPlatform.WINDOWS, TestWindow.DESKTOP)

    @Test
    fun `every field outside the editor holds what is typed into it on a phone`() = assertHoldsTyping(ImpersonatedPlatform.ANDROID, TestWindow.PHONE)

    private fun assertHoldsTyping(platform: ImpersonatedPlatform, window: TestWindow) = seedsOf(SEEDS).forEach { seed ->
        runAppTest(window = window, platform = platform, setlists = listOf(DATED_SETLIST), extraFakes = listOf(offlineFakes)) {
            val isDesktop = platform == ImpersonatedPlatform.WINDOWS
            val typist = Typist(this, Random(seed), isDesktop)
            // Every other place, the rest being the other platform's, and the other way round with the next seed.
            val places = fieldPlaces().filterIndexed { index, place -> place.isTypedOnBoth || (index + seed) % 2 == 0L == isDesktop }
            val typedInto = places.flatMap { place ->
                goTo(place)
                val fields = onAllNodes(place.fields)
                // Digits not made a whole number yet become one as the field is left, so only what they come to at once is compared.
                val texts = mutableSetOf<Int>()
                val held = fields.fetchSemanticsNodes().indices.associateWith { index ->
                    val label = "${place.name}, field $index, seed $seed"
                    fields[index].performSemanticsAction(SemanticsActions.RequestFocus)
                    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { inputMethod.options != null && fields.fetchSemanticsNodes()[index].config[SemanticsProperties.Focused] }
                    if (inputMethod.options?.keyboardType != KeyboardType.Number) texts += index
                    typist.typeInto(label, place.isFull)
                }.filterKeys { it in texts }
                fun shown() = held.keys.associateWith { fields.fetchSemanticsNodes().getOrNull(it)?.text() }
                assertEquals(held, shown(), "${place.name}, seed $seed: a field changed as another was typed into")
                recreate()
                assertEquals(held, shown(), "${place.name}, seed $seed: a field put back from its saved state")
                fields.fetchSemanticsNodes().map { place.name }
            }
            assertTrue(typedInto.size >= FEWEST_FIELDS, "Only ${typedInto.size} fields were typed into: ${typedInto.groupingBy { it }.eachCount()}")
        }
    }

    /** What the field holds, which for a duration is less than it shows. */
    private fun SemanticsNode.text() = config[SemanticsProperties.InputText].text

    /** A place with fields, which [open] brings up once the [stop] is open, each past its limit already where it [isFull]. One [isTypedOnBoth] is on every platform with every seed. */
    private class FieldPlace(val stop: ScreenTourStop, val name: String = stop.name.orEmpty(), val isFull: Boolean = false, val isTypedOnBoth: Boolean = isFull, val open: AppTestScope.() -> Unit = {}) {

        /** Those of a dialog alone: under it is the screen's own, which is another place. */
        val fields = if (stop.dialog == null) hasSetTextAction() else hasSetTextAction() and hasAnyAncestor(isDialog())
    }

    private fun AppTestScope.fieldPlaces(): List<FieldPlace> {
        val song = viewModel.libraryState.allSongs.value.first()
        fun search(label: StringResource): AppTestScope.() -> Unit = { tap(hasContentDescription(string(label)) and hasClickAction()) }
        val stops = screenTourStops(song, viewModel.libraryState.setlists.value.first())
        return stops.filterNot { it.dialog == null && (it.stack.last() is CampfireDestination.SongEditor || it.stack.last() in SEARCHED) || it.dialog is DialogType.SongAttachments || it.dialog in OVER_FIELDS }.map { FieldPlace(it) } +
            SEARCHED.map { (screen, label) -> FieldPlace(ScreenTourStop(listOf(screen)), open = search(label)) } +
            stops.map { it.dialog }.filterIsInstance<DialogType.SongAttachments>().map {
                FieldPlace(ScreenTourStop(listOf(CampfireDestination.Songs), it.copy(attachments = listOf(ChordProAttachment("files/recording.mp3", "Recording")))))
            } +
            stops.filter { it.dialog is DialogType.CoverArtSearch }.map { stop ->
                FieldPlace(stop, name = "cover address", open = { tap(hasText(string(Res.string.cover_art_address_mode)) and hasClickAction()) })
            } +
            stops.map { it.dialog }.filterIsInstance<DialogType.EditSetlist>().map {
                val dialog = DialogType.EditSetlist(it.setlist.copy(title = OVER_LONG_TEXT, description = OVER_LONG_TEXT))
                FieldPlace(ScreenTourStop(listOf(CampfireDestination.Setlists), dialog), name = "over-long details", isFull = true)
            } +
            stops.mapNotNull { stop ->
                when (val dialog = stop.dialog) {
                    is DialogType.SongMetadata -> dialog.copy(values = REFUSED_VALUES)
                    is DialogType.SongPlaying -> dialog.copy(values = REFUSED_VALUES)
                    else -> null
                }?.let { FieldPlace(ScreenTourStop(stop.stack, it), name = "${stop.name}, refused values", isTypedOnBoth = true) }
            } +
            FieldPlace(ScreenTourStop(listOf(CampfireDestination.Songs)), name = "import review", open = {
                runOnIdle { viewModel.importController.importFiles(screenTourImport.map { (name, text) -> ImportedFile(name = name, bytes = text.encodeToByteArray()) }) }
                waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.navigator.backStack.last() == CampfireDestination.ImportReport }
                waitForIdle()
            })
    }

    private fun AppTestScope.goTo(place: FieldPlace) {
        runOnIdle {
            viewModel.dialogHost.setVisibleDialog(null)
            viewModel.navigator.updateBackStack {
                val home = first()
                clear()
                add(home)
                addAll(place.stop.stack.filter { it != home })
            }
        }
        waitForIdle()
        runOnIdle { viewModel.dialogHost.setVisibleDialog(place.stop.dialog) }
        waitForIdle()
        (place.open)()
        waitForIdle()
    }

    /** Types at [random] into the field that has the focus of [app], with a keyboard or as a phone's keyboard does, and keeps what it is to hold. */
    private inner class Typist(private val app: AppTestScope, private val random: Random, private val isDesktop: Boolean) {
        private var text = ""
        private var caret = TextRange.Zero

        /** The text and the caret as of the last frame. */
        private var drawn = "" to TextRange.Zero

        /** How long the text may get, which only a field that is full comes to. */
        private var limit = Int.MAX_VALUE
        private val trail = mutableListOf<String>()

        /** Answers what the field called [label] holds at the end, having compared it after every run of typing. */
        fun typeInto(label: String, isFull: Boolean): String {
            moveCaret(label)
            val options = checkNotNull(app.inputMethod.options)
            if (options.keyboardType == KeyboardType.Number) return typeDigits(label)
            text = shown()
            limit = if (isFull) text.length else Int.MAX_VALUE
            draw()
            trail.clear()
            // No field that is not full is cut before this.
            val longest = maxOf(SHORTEST_LIMIT, text.length + LONGEST_WORD)
            repeat(RUNS) {
                placeCaret()
                repeat(random.nextInt(1, 5)) {
                    if (isFull || text.length - caret.length + LONGEST_WORD <= longest) typeSome(options.capitalization == KeyboardCapitalization.Characters) else eraseSome()
                    if (random.nextInt(3) == 0) eraseSome()
                }
                draw()
                assertEquals(text, shown(), "$label after $trail")
                if (isDesktop && random.nextInt(3) == 0) undoAndRedo(label)
            }
            return text
        }

        private fun shown() = app.onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().text()

        /** To the end, to the start, and a letter on, by the keyboard's arrow, or with the text taken up by a phone's keyboard. */
        private fun moveCaret(label: String) {
            val stored = shown()
            listOf(stored.length, 0).forEach {
                app.onNode(hasSetTextAction() and isFocused()).performTextInputSelection(TextRange(it))
                app.waitForIdle()
            }
            if (isDesktop) {
                app.pressKeyAtOnce(Key.DirectionRight)
            } else {
                app.runOnUiThread { app.inputMethod.compose(0, stored.length) }
                app.waitForIdle()
                app.runOnUiThread { app.inputMethod.finishComposing() }
            }
            app.waitForIdle()
            assertEquals(stored, shown(), "$label with only its caret moved")
        }

        private fun placeCaret() {
            val (from, to) = List(2) { boundaries().random(random) }.sorted()
            caret = if (random.nextInt(3) == 0) TextRange(from, to) else TextRange(if (random.nextInt(2) == 0) text.length else to)
            app.onNode(hasSetTextAction() and isFocused()).performTextInputSelection(caret)
            draw()
            trail += "caret at $caret"
        }

        /** Where a caret can stand: beside no mark of a letter before it, nor inside a pair of code units. */
        private fun boundaries() = (0..text.length).filter { it == 0 || it == text.length || text[it].isLetterOrDigit() && text[it - 1].isLetterOrDigit() || text[it] == ' ' }

        private fun typeSome(isInCapitals: Boolean) {
            val word = WORDS.random(random).let { if (isInCapitals) it.uppercase() else it }.take(LONGEST_WORD)
            when {
                // A field at its limit ends the composition of what it refuses, after which a keyboard starts anew.
                !hasRoomFor(word) -> {
                    app.runOnUiThread { app.inputMethod.type(committed = word) }
                    insert(word)
                    trail += "$word past the limit"
                }
                !isDesktop && !caret.collapsed && random.nextInt(2) == 0 -> {
                    // What is selected typed again and a letter more, which is taken back: the text drawn, with another caret.
                    val again = text.substring(caret.min, caret.max)
                    app.runOnUiThread {
                        app.inputMethod.type(committed = again + "x")
                        app.inputMethod.deleteBackwards()
                    }
                    insert(again)
                    trail += "$again again"
                }
                random.nextInt(4) == 0 -> {
                    val (accent, letter) = DEAD_KEYS.random(random).let { if (isInCapitals) it.first to it.second.uppercase() else it }
                    app.runOnUiThread { app.inputMethod.type(composing = accent) }
                    if (random.nextInt(4) == 0) app.waitForIdle()
                    app.runOnUiThread { app.inputMethod.type(committed = letter) }
                    insert(letter)
                    trail += "$accent then $letter"
                }
                isDesktop -> {
                    word.forEach { character ->
                        app.typeCharacter(character)
                        insert("$character")
                        drawNowAndThen()
                    }
                    trail += "keys $word"
                }
                else -> {
                    // A phone's keyboard composes the word as it grows, and commits it with a space or as it is.
                    word.indices.drop(1).forEach { length ->
                        app.runOnUiThread { app.inputMethod.type(composing = word.take(length)) }
                        if (random.nextInt(4) == 0) {
                            app.waitForIdle()
                            drawn = text.replaceRange(caret.min, caret.max, word.take(length)) to TextRange(caret.min + length)
                        }
                    }
                    app.runOnUiThread { app.inputMethod.type(committed = word) }
                    insert(word)
                    trail += "composed $word"
                }
            }
            drawNowAndThen()
        }

        private fun hasRoomFor(typed: String) = typed.length <= limit - (text.length - caret.length)

        private fun insert(typed: String) {
            val isWhole = hasRoomFor(typed)
            val kept = if (isWhole) typed else typed.take(Graphemes.clusterStart(typed, limit - (text.length - caret.length)))
            text = text.replaceRange(caret.min, caret.max, kept)
            caret = TextRange(caret.min + kept.length)
            // Until the next frame a Backspace would take back what was refused.
            if (!isWhole) draw()
        }

        private fun eraseSome() {
            val before = text.getOrNull(caret.min - 1)
            // A Backspace takes a letter with its marks or a mark alone, by the platform.
            if (caret.collapsed && (before == null || !before.isLetterOrDigit() || text.getOrNull(caret.min)?.isLetterOrDigit() == false && text[caret.min] != ' ')) return
            if (!caret.collapsed && !isDesktop) return
            val from = if (caret.collapsed) caret.min - 1 else caret.min
            val left = text.removeRange(from, caret.max)
            // Compose's key handling reads a Backspace against the text last drawn, and a field given a TextFieldValue never reports an
            // edit that takes it back to the one last drawn.
            if (isDesktop || left to TextRange(from) == drawn) draw()
            if (isDesktop) app.pressKeyAtOnce(Key.Backspace) else app.runOnUiThread { app.inputMethod.deleteBackwards() }
            text = left
            caret = TextRange(from)
            trail += "Backspace"
            drawNowAndThen()
        }

        private fun undoAndRedo(label: String) {
            val times = random.nextInt(1, 4)
            val before = shown()
            // Fewer steps may be left than are taken back, so what counts is that as many redos bring the text back.
            var undone = 0
            repeat(times) {
                val text = shown()
                undo()
                app.waitForIdle()
                if (shown() != text) undone++
            }
            // Each drawn before the next, since a field given a TextFieldValue never reports an edit that takes it back to the text last drawn.
            repeat(undone) {
                redo()
                app.waitForIdle()
            }
            assertEquals(before, shown(), "$label after $trail, then $undone undone and redone")
        }

        /** Compose's fields hear the keys of the computer the test runs on, whatever it impersonates. */
        private fun undo() = app.pressKeyAtOnce(Key.Z, isCtrlPressed = !IS_MAC, isMetaPressed = IS_MAC)

        private fun redo() = app.pressKeyAtOnce(Key.Z, isCtrlPressed = !IS_MAC, isMetaPressed = IS_MAC, isShiftPressed = true)

        /** A frame between two letters, sometimes. */
        private fun drawNowAndThen() {
            if (random.nextInt(4) == 0) draw()
        }

        private fun draw() {
            app.waitForIdle()
            drawn = text to caret
        }

        /**
         * Digits typed from the same start with a frame between any two and with none. In a stepper they are mixed with Backspace and
         * the arrows, Escape then puts back the number it was focused at, and Reset over whatever is typed the one it resets to.
         */
        private fun typeDigits(label: String): String {
            val start = shown()
            val field = app.onNode(hasSetTextAction() and isFocused())
            val name = field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            if (name == null) return typeKeys(label, start, List(random.nextInt(1, 4)) { DIGITS.random(random) })
            fun keys() = List(random.nextInt(1, 6)) { if (random.nextInt(3) == 0) STEPPER_KEYS.random(random) else DIGITS.random(random) }
            val keys = keys()
            typeKeys(label, start, keys)
            app.pressKeyAtOnce(Key.Escape)
            app.waitForIdle()
            val stepper = app.onNode(hasSetTextAction() and hasContentDescription(name.single()))
            assertEquals(start, stepper.fetchSemanticsNode().text(), "$label with $keys typed and Escape")

            fun focusChanged() = stepper.performSemanticsAction(SemanticsActions.RequestFocus).also {
                app.waitForIdle()
                app.pressKeyAtOnce(if (random.nextBoolean()) Key.DirectionUp else Key.DirectionDown)
                app.waitForIdle()
            }
            focusChanged()
            val reset = hasClickAction() and RESET_LABELS.map { hasContentDescription(app.string(it)) }.reduce { any, one -> any or one }
            if (app.onAllNodes(reset).fetchSemanticsNodes().isEmpty()) return shown()
            fun resetAfter(keys: List<Key>): String {
                val press = checkNotNull(app.onAllNodes(reset).onFirst().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
                keys.forEach(::press)
                app.runOnUiThread { press() }
                app.waitForIdle()
                return stepper.fetchSemanticsNode().text()
            }
            val default = resetAfter(emptyList())
            focusChanged()
            val typed = keys()
            assertEquals(default, resetAfter(typed), "$label with $typed typed and Reset")
            return default
        }

        private fun press(key: Key) {
            val digit = DIGITS.indexOf(key)
            when {
                digit < 0 -> app.pressKeyAtOnce(key)
                isDesktop -> app.typeCharacter(digit.digitToChar())
                else -> app.runOnUiThread { app.inputMethod.type(committed = "$digit") }
            }
        }

        private fun typeKeys(label: String, start: String, keys: List<Key>): String {
            fun type(settle: () -> Unit): String {
                app.onNode(hasSetTextAction() and isFocused()).performTextReplacement(start)
                app.waitForIdle()
                app.onNode(hasSetTextAction() and isFocused()).performTextInputSelection(TextRange(0, shown().length))
                app.waitForIdle()
                keys.forEach { key ->
                    press(key)
                    settle()
                }
                app.waitForIdle()
                return shown()
            }
            val fast = type(settle = {})
            assertEquals(type(settle = app::waitForIdle), fast, "$label with $keys typed at once")
            return fast
        }
    }

    private companion object {
        val IS_MAC = System.getProperty("os.name").startsWith("Mac")
        const val SEEDS = "campfire.typingSequences"
        const val RUNS = 1
        const val SHORTEST_LIMIT = 16
        const val LONGEST_WORD = 8

        val DIGITS = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
        val STEPPER_KEYS = listOf(Key.Backspace, Key.DirectionUp, Key.DirectionDown)
        val RESET_LABELS = listOf(Res.string.song_details_tempo_reset, Res.string.tuner_reference_pitch_reset)

        /** Fewer would be a field no longer found rather than one gone. */
        const val FEWEST_FIELDS = 15

        val SEARCHED = mapOf(CampfireDestination.Songs to Res.string.songs_search, CampfireDestination.Setlists to Res.string.setlists_search)

        /** Dialogs asking something over a screen whose fields are typed into on their own. */
        val OVER_FIELDS = listOf(DialogType.UnsavedChanges, DialogType.RevertChanges, DialogType.UseWholePage)

        /** What a file may say that its fields would not take. */
        val REFUSED_VALUES = mapOf(Field.YEAR to "c. 1969", Field.TEMPO to "c. 120", Field.DURATION to "about 4:28", Field.KEY to "H or so")

        /** Longer than a setlist's title and description may be typed. */
        val OVER_LONG_TEXT = (1..70).joinToString(" ") { "word$it" }

        /** Words of the app's languages, with letters composed and decomposed, from the left and from the right. */
        val WORDS = listOf(
            HardName.HUNGARIAN, HardName.HUNGARIAN_DECOMPOSED, HardName.ROMANIAN, HardName.SLOVAK, HardName.POLISH, HardName.FRENCH, HardName.CYRILLIC,
            HardName.CYRILLIC_DECOMPOSED, HardName.GREEK, HardName.HEBREW, HardName.HEBREW_POINTED, HardName.ARABIC, HardName.PERSIAN,
        ).flatMap { it.text.split(' ') } + listOf("a", "Song", "of")

        /** An accent waiting for its letter, and what the two make. */
        val DEAD_KEYS = listOf("´" to "é", "\"" to "ő", "^" to "ô", "~" to "ñ", "ˇ" to "š", "`" to "à", "΄" to "ώ")
    }
}
