/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldState
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The editor's field, written by the Visual pane and typed into on Text, holds exactly what a reference model of the
 * same edits holds, byte for byte, after every step of random runs of edits: the model applies each edit to a plain
 * string and works the draft and the field out from scratch every time ([referenceDraftOf], [referenceFieldOf]), as the
 * pane worked them out before anything was kept across edits, so whatever the field keeps to spare reading the song
 * again can never write a file that differs from what was typed. The edits are typing (runs of letters in one line, as
 * a typist makes them, single characters anywhere, ChordPro's syntax and accidental signs among them, and a chord, a
 * grid's bar, or a tab's word retyped a letter at a time as a name the notations read apart), Enter,
 * Backspace, a paste of several lines, a line moved, the Text pane's typing between, and the field's Undo and Redo, in
 * songs naming built-in styles by id (the song's and sections'), holding styles, grids, tabs, a tune, and continued
 * lines, in every notation.
 */
@OptIn(ExperimentalFoundationApi::class)
class EditorBackingFieldReferenceTest {

    @Test
    fun `random Visual and Text edits leave the field as the reference model in the standard notation`() = runAll(UserPreferences.Notation.STANDARD)

    @Test
    fun `random Visual and Text edits leave the field as the reference model in the German notation`() = runAll(UserPreferences.Notation.GERMAN)

    @Test
    fun `random Visual and Text edits leave the field as the reference model in the Latin notation`() = runAll(UserPreferences.Notation.LATIN)

    @Test
    fun `random Visual and Text edits leave the field as the reference model under a numbering`() = runAll(UserPreferences.Notation.NASHVILLE)

    private fun runAll(notation: UserPreferences.Notation) = SONGS.forEachIndexed { index, song ->
        repeat(SEEDS) { seed -> run(song, notation, seed = index * 1_000 + seed) }
    }

    private fun run(song: String, notation: UserPreferences.Notation, seed: Int) {
        val random = Random(seed)
        val reference = testSongRenderer()
        val initial = reference.editorTextOf(song, notation)
        val state = TextFieldState(initial)
        val field = EditorBackingField(state, testSongRenderer(), notation, BUILT_INS)
        var model = initial
        var draft = field.draftTextOf(state.text.toString())
        var line = random.nextInt(lineCountOf(draft))
        // A word being retyped a letter at a time, one edit a step, in the Visual pane's draft or the Text pane's field.
        val retyping = ArrayDeque<Edit>()
        var isRetypingVisual = false
        fun referenceDraftOf(text: String) = SongBackingText.openedTextOf(reference.fileTextOf(text, notation), BUILT_INS)
        fun referenceFieldOf(changed: String, before: String): String {
            val copies = SongBackingText.builtInCopiesOf(reference.fileTextOf(before, notation), BUILT_INS)
            return reference.editorTextOf(SongBackingText.savedTextOf(changed, BUILT_INS, copies), notation)
        }
        repeat(STEPS) { step ->
            val context = { "seed $seed, step $step, notation $notation, song:\n$song\nfield:\n${state.text}" }
            val roll = random.nextInt(100)
            when {
                retyping.isNotEmpty() -> {
                    val edit = retyping.removeFirst()
                    if (isRetypingVisual) {
                        val changed = edit.appliedTo(draft) ?: draft.also { retyping.clear() }
                        field.write(changed, merge = null)
                        model = referenceFieldOf(changed, before = model)
                    } else {
                        val text = state.text.toString()
                        if (edit.appliedTo(text) == null) {
                            retyping.clear()
                        } else {
                            state.edit { replace(edit.start, edit.end, edit.typed) }
                            model = model.replaceRange(edit.start, edit.end, edit.typed)
                        }
                    }
                }
                // A chord, a grid's bar, or a tab's word retyped as a name each notation reads its own way.
                roll < 12 -> {
                    isRetypingVisual = random.nextBoolean()
                    val text = if (isRetypingVisual) draft else state.text.toString()
                    val lines = text.split('\n')
                    val at = line.coerceAtMost(lines.size - 1)
                    val lineStart = lines.take(at).sumOf { it.length + 1 }
                    wordsOf(text, lineStart, lineStart + lines[at].length).randomOrNull(random)?.let { word ->
                        retyping += retypingOf(word, RETYPED[random.nextInt(RETYPED.size)])
                    }
                }
                // The Visual pane: an edit of the draft, written into the field.
                roll < 70 -> {
                    if (random.nextInt(4) == 0) line = random.nextInt(lineCountOf(draft))
                    val changed = visualEdit(draft, line, random, roll)
                    // A run of edits naming one merge is one step of the history, each taking the one before back first.
                    field.write(changed, merge = if (random.nextInt(5) == 0) "run" else null)
                    model = referenceFieldOf(changed, before = model)
                }
                // The Text pane: the field typed into where it stands.
                roll < 90 -> {
                    val text = state.text.toString()
                    val start = random.nextInt(text.length + 1)
                    val end = (start + if (random.nextInt(3) == 0) random.nextInt(4) else 0).coerceAtMost(text.length)
                    val typed = if (end > start && random.nextBoolean()) "" else TYPED[random.nextInt(TYPED.length)].toString()
                    state.edit { replace(start, end, typed) }
                    model = model.replaceRange(start, end, typed)
                }
                // The bar's Undo and Redo, the field's own history: the model takes what the field went back to.
                else -> {
                    if (random.nextBoolean()) state.undoState.undo() else state.undoState.redo()
                    model = state.text.toString()
                }
            }
            assertEquals(model, state.text.toString(), "The field differs from the model at ${context()}")
            draft = field.draftTextOf(state.text.toString())
            assertEquals(referenceDraftOf(state.text.toString()), draft, "The draft differs from the model's at ${context()}")
            assertEquals(reference.fileTextOf(model, notation), field.standardTextOf(state.text.toString()), "The file differs at ${context()}")
            line = line.coerceAtMost(lineCountOf(draft) - 1)
        }
    }

    /** The draft with one Visual edit made in its [line], a typist's run of letters most of the time. */
    private fun visualEdit(draft: String, line: Int, random: Random, roll: Int): String {
        val lines = draft.split('\n').toMutableList()
        val text = lines[line]
        val at = if (random.nextInt(3) == 0) random.nextInt(text.length + 1) else text.length
        when {
            roll < 40 -> lines[line] = text.substring(0, at) + LETTERS[random.nextInt(LETTERS.length)] + text.substring(at)
            roll < 50 -> lines[line] = text.substring(0, at) + TYPED[random.nextInt(TYPED.length)] + text.substring(at)
            roll < 57 -> if (at > 0) lines[line] = text.removeRange(at - 1, at)
            roll < 62 -> lines[line] = text.substring(0, at) + "\n" + text.substring(at)
            roll < 66 -> lines[line] = text.substring(0, at) + PASTES[random.nextInt(PASTES.size)] + text.substring(at)
            else -> if (line + 1 < lines.size) {
                lines[line] = lines[line + 1]
                lines[line + 1] = text
            }
        }
        return lines.joinToString("\n")
    }

    private fun lineCountOf(text: String) = text.count { it == '\n' } + 1

    /** One letter typed or taken out: the text's range from [start] until [end] replaced with [typed]. */
    private data class Edit(val start: Int, val end: Int, val typed: String) {

        /** The [text] with the edit made, null where it no longer reaches that far. */
        fun appliedTo(text: String) = if (end <= text.length) text.replaceRange(start, end, typed) else null
    }

    /** The edits a typist makes retyping the [word] as [typed]: its letters taken out from its end, then the new ones typed. */
    private fun retypingOf(word: IntRange, typed: String) =
        (word.last downTo word.first).map { Edit(it, it + 1, "") } + typed.mapIndexed { index, char -> Edit(word.first + index, word.first + index, char.toString()) }

    /**
     * The words of the line from [lineStart] until [lineEnd] of [text]: those outside brackets (a grid's bars and a tab's
     * words among them) and the inside of each bracket, which is what typing a chord is.
     */
    private fun wordsOf(text: String, lineStart: Int, lineEnd: Int): List<IntRange> {
        val words = mutableListOf<IntRange>()
        var wordStart = -1
        var depth = 0
        var open = -1
        for (index in lineStart..lineEnd) {
            val char = if (index < lineEnd) text[index] else ' '
            val isWord = depth == 0 && !char.isWhitespace() && char != '[' && char != ']' && char != '|'
            if (isWord && wordStart < 0) wordStart = index
            if (!isWord && wordStart >= 0) {
                words += wordStart until index
                wordStart = -1
            }
            if (char == '[') {
                depth++
                open = index
            }
            if (char == ']' && depth > 0) {
                depth--
                if (index > open + 1) words += open + 1 until index
            }
        }
        return words
    }

    private companion object {
        const val SEEDS = 3
        const val STEPS = 160
        const val LETTERS = "abcdefghij klmnopqrstuvwxyz"
        const val TYPED = "aZ [ ]{}|\\#-/♯♭Hh\n:"
        val RETYPED = listOf("H", "B", "Hm7", "Do", "Sib", "F♯", "x2", "%", "NC")
        val PASTES = listOf("Two\nlines", "[Am]Chord and words", "\n\n", "{c: note}\nwords", "x\\")

        val FOLK = BackingStyle(
            name = "Folk",
            tracks = listOf(
                BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false), BackingStep.Rest)))),
                BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold)))),
            ),
        )
        val ROCK = FOLK.copy(name = "Rock", tracks = FOLK.tracks.take(1))
        val BUILT_INS = listOf("folk" to FOLK, "rock" to ROCK)

        val SONGS = listOf(
            // The demo's shape: a built-in named by the song's style line, a grid, verses of chords.
            """
            {title: House of the Rising Sun}
            {artist: Traditional}
            {key: Am}
            {tempo: 90}
            {x_campfire_style: folk}

            {start_of_grid: label="Intro"}
            | Am . . . | C . . . | D . . . | F . . . |
            {end_of_grid}

            {start_of_verse}
            There [Am]is a [C]house in [D]New Or[F]leans
            They [Am]call the [C]Rising [E]Sun
            And it's [Am]been the [C]ruin of [D]many a poor [F]boy
            And [Am]God, I [E]know I'm [Am]one
            {end_of_verse}

            {start_of_chorus}
            [Am]My mother was a [C]tailor
            {end_of_chorus}
            """.trimIndent() + "\n",
            // Built-ins named by two sections, and a block of the song's own named as a built-in's id.
            """
            {title: Sections}
            {x_campfire_start_of_style: label="rock"}
            {x_campfire_track: kick: x . x .}
            {x_campfire_end_of_style}

            {start_of_grid: label="A"}
            {x_campfire_style: folk}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_grid: label="B"}
            {x_campfire_style: rock}
            | D . . . |
            {end_of_grid}

            {x_campfire_over: A}
            Words over [G]A
            More words

            {x_campfire_over: B}
            {x_campfire_style: folk}
            Words over B
            """.trimIndent() + "\n",
            // A broken track line, an abc block with a line starting with a brace, a grid of one bar line, a tab, a
            // directive and a lyric line continued with a backslash, German and Latin chord names, and signs.
            """
            {title: Odd}
            {x_campfire_style: rock}
            {x_campfire_start_of_style: label="Mine"}
            {x_campfire_track: this is no track}
            {x_campfire_end_of_style}

            {start_of_abc}
            X:1
            {not a directive
            K:C
            CDEF|
            {end_of_abc}

            {start_of_grid}
            | G . . . |
            {end_of_grid}

            {start_of_tab}
            e|---0---|
            {end_of_tab}

            {comment: one \
            two}
            Continued [H]line \
            goes on [Do]here
            Sharp ♯ and flat ♭ [F#]words
            [Bb]Last line
            """.trimIndent() + "\n",
            // Windows and Unix line breaks mixed, as a file edited on two systems has them.
            "{title: Mixed}\r\n{x_campfire_style: folk}\r\n[G]Line one\nLine [C]two B\r\n\r\n{start_of_grid}\r\n| G . . . | C . . . |\n{end_of_grid}\r\n" +
                "{start_of_tab}\ne|---0---|\r\n{end_of_tab}\nLine three [D]here\r\n",
        )
    }
}
