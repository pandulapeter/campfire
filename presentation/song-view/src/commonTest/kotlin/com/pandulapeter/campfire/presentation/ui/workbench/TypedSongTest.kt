/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.songView.CHORD_STAND_IN
import com.pandulapeter.campfire.presentation.ui.songView.withChordStandIns
import com.pandulapeter.campfire.presentation.ui.visual.LinePlace
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What is typed into a line of the Visual pane and what the song's text then holds say the same. */
class TypedSongTest {

    @Test
    fun `words typed or pasted after a chord made where another stands go between the two`() {
        val typed = TypedSong("[G]Paper boat\n", line = 0, caret = 0)
        typed.type("[Am]Blue ")
        assertEquals("[Am]Blue [G]Paper boat\n", typed.text)
        assertMatches(typed)
        val pasted = TypedSong("[G]Paper boat\n", line = 0, caret = 0)
        pasted.insert("[Am]Blue ")
        assertEquals("[Am]Blue [G]Paper boat\n", pasted.text)
        assertMatches(pasted)
    }

    @Test
    fun `a chorded line pasted over a paragraph’s only line takes its place`() {
        val song = TypedSong("Hello\n", line = 0, caret = 0)
        song.select(0, 5)
        song.insert("[C]Amazing [F]grace")
        assertEquals("[C]Amazing [F]grace\n", song.text)
        assertTrue(song.isTyping)
        song.undo()
        assertEquals("Hello\n", song.text)
    }

    @Test
    fun `a bracket typed over a whole line takes its place and then makes the chord`() {
        val song = TypedSong("Hello\n", line = 0, caret = 0)
        song.select(0, 5)
        song.type("[")
        assertEquals("&#91;\n", song.text)
        song.type("Am]my")
        assertEquals("[Am]my\n", song.text)
    }

    @Test
    fun `a line left with nothing but spaces leaves the text until a word is typed`() {
        val song = TypedSong("{start_of_verse}\nOne\nTwo\n{end_of_verse}\n", line = 2, caret = 0)
        song.select(0, 3)
        song.type(" ")
        assertEquals("{start_of_verse}\nOne\n{end_of_verse}\n", song.text)
        song.type("my")
        assertEquals("{start_of_verse}\nOne\n my\n{end_of_verse}\n", song.text)
    }

    @Test
    fun `brackets filled in and left are the chord typed with its brackets and what is typed next goes on beside it`() = repeat(SONGS) { seed ->
        val random = Random(seed)
        val line = listOf("Oh boat", "[G]Paper boat", "Oh [C][G]my boat", "a", "[G][C]").random(random)
        val areChordsInline = random.nextBoolean()
        // With no words and the chords over them, a caret has no side of one: words go after the last.
        val isBefore = random.nextInt(3) == 0 && (areChordsInline || line != "[G][C]")
        val (filled, typed) = List(2) { TypedSong("$line\n", line = 0, caret = 0, areChordsInline = areChordsInline) }
        val caret = random.nextInt(filled.words.length + 1)
        listOf(filled, typed).forEach { it.moveCaret(caret) }
        // The words before the chord are typed first where the caret is to leave the brackets on that side.
        if (isBefore) typed.type("my ")
        typed.type("[Am]")
        filled.type("[]")
        filled.draw()
        filled.moveCaret(filled.heldCaret - 1)
        "Am".forEach { letter ->
            filled.type(letter.toString())
            filled.moveCaret(filled.heldCaret)
        }
        val about = "seed $seed: $line at $caret, before $isBefore, inline $areChordsInline"
        filled.moveCaret(filled.heldCaret + if (isBefore) -3 else 1)
        filled.type("my ")
        if (!isBefore) typed.type("my ")
        assertEquals(typed.text, filled.text, about)
        assertMatches(filled, about)
    }

    @Test
    fun `brackets filled in and selected are taken as the words they are`() = listOf(true, false).forEach { areChordsInline ->
        listOf(6..11 to "Paper newboat\n", 0..15 to "new\n").forEach { (selected, replaced) ->
            val (taken, typedOver) = List(2) { TypedSong("Paper boat\n", line = 0, caret = 6, areChordsInline = areChordsInline) }
            listOf(taken, typedOver).forEach { song ->
                song.type("[]")
                song.moveCaret(7)
                song.type("Am7")
                song.moveCaret(selected.first, selected.last)
            }
            taken.backspace()
            assertEquals(replaced.replace("new", ""), taken.text.ifEmpty { "\n" })
            typedOver.type("new")
            assertEquals(replaced, typedOver.text)
            assertMatches(typedOver)
        }
    }

    private fun stroke(at: Int, more: String = "") = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"$at\"$more path=\"0 0 9 9\"}"

    private fun down(lines: Int, at: Int = 0) = stroke(at, " down=\"$lines\" drop=\"900\"")

    @Test
    fun `a stroke over several lines ends on the same line whatever is typed on its own before one is added`() {
        val lines = "One two\nThree\nFive\nSeven\n{end_of_verse}\n"
        val retyped = TypedSong("{start_of_verse}\n${down(2)}\n$lines", line = 2, caret = 0)
        retyped.type("Oh ")
        retyped.select(10)
        retyped.type("\nNew")
        assertEquals("{start_of_verse}\n${down(3, at = 3)}\nOh One two\nNew\n" + lines.substringAfter('\n'), retyped.text)
        val beside = TypedSong("{start_of_verse}\n${down(2)}\n${stroke(4)}\n$lines", line = 3, caret = 3)
        beside.type("s")
        beside.select(8)
        beside.type("\nNew")
        assertEquals("{start_of_verse}\n${down(3)}\n${stroke(5)}\nOnes two\nNew\n" + lines.substringAfter('\n'), beside.text)
    }

    @Test
    fun `a stroke over several lines ends on the same line once its own is split and joined or the next is joined to it`() {
        val text = "{start_of_verse}\n${down(2)}\nOne two\n${stroke(1)}\nThree\nFive\nSeven\n{end_of_verse}\n"
        val split = TypedSong(text, line = 2, caret = 4)
        split.type("\n")
        assertEquals(text.replace(down(2), down(3)).replace("One two", "One \ntwo"), split.text)
        split.backspace()
        assertEquals(text, split.text)
        val joined = TypedSong(text, line = 4, caret = 0)
        joined.backspace()
        assertEquals("{start_of_verse}\n${down(1)}\n${stroke(8)}\nOne twoThree\nFive\nSeven\n{end_of_verse}\n", joined.text)
    }

    @Test
    fun `words taken and typed again after a chord stay after it`() {
        val song = TypedSong("Oh boat\n", line = 0, caret = 3)
        song.type("[Am]n")
        song.backspace()
        song.type("my ")
        assertEquals("Oh [Am]my boat\n", song.text)
        assertMatches(song)
    }

    @Test
    fun `a syllable typed again keeps its chord and one taken before a chord stays before it`() {
        val syllable = TypedSong("Oh [Am]boat\n", line = 0, caret = 7)
        repeat(4) { syllable.backspace() }
        syllable.type("ship")
        assertEquals("Oh [Am]ship\n", syllable.text)
        val before = TypedSong("[G]my [Am]boat\n", line = 0, caret = 3)
        repeat(3) { before.backspace() }
        before.type("our ")
        assertEquals("[G]our [Am]boat\n", before.text)
    }

    @Test
    fun `a space typed between two lines joined goes before the chord of the second`() {
        val song = TypedSong("on the river[C]\n[G]Paper\n", line = 1, caret = 0, areChordsInline = true)
        // Past the chord first, then into the line above.
        song.backspace()
        song.backspace()
        song.type(" ")
        assertEquals("on the river[C] [G]Paper\n", song.text)
    }

    @Test
    fun `Enter before the chord at the end of a line takes the chord to the next line`() {
        val song = TypedSong("on the river [G]\n", line = 0, caret = 13, areChordsInline = true)
        song.select(13)
        song.type("\n")
        assertEquals("on the river \n[G]\n", song.text)
        val after = TypedSong("on the river [G]\n", line = 0, caret = 13, areChordsInline = true)
        after.type("\nAnd")
        assertEquals("on the river [G]\nAnd\n", after.text)
    }

    @Test
    fun `Enter before the spaces at the end of a line starts a new line after it`() {
        listOf(true, false).forEach { areChordsInline ->
            val song = TypedSong("[C]One \nTwo\n", line = 0, caret = 3, areChordsInline = areChordsInline)
            song.type("\n")
            song.type("And")
            assertEquals("[C]One \nAnd\nTwo\n", song.text)
        }
        val before = TypedSong("One [G]\n", line = 0, caret = 3)
        before.type("\n")
        assertEquals("One\n [G]\n", before.text)
    }

    @Test
    fun `Enter at the end of a line leaves its last chord there where the chords stand over the words`() {
        val song = TypedSong("[D]sister[F]\n", line = 0, caret = 6)
        song.type("\nAnd")
        assertEquals("[D]sister[F]\nAnd\n", song.text)
        val pasted = TypedSong("sister\n", line = 0, caret = 6)
        pasted.type("[F]")
        pasted.insert("hello\n")
        assertEquals("sister[F]hello\n", pasted.text)
    }

    @Test
    fun `one chorded line pasted with its line break keeps its chords`() {
        val song = TypedSong("{start_of_verse}\nOne\n{end_of_verse}\n", line = 1, caret = 0)
        song.insert("[Am]Hello [G]world\n")
        assertEquals("{start_of_verse}\n[Am]Hello [G]world\nOne\n{end_of_verse}\n", song.text)
        assertMatches(song)
        val new = TypedSong("{start_of_verse}\nOne\n{end_of_verse}\n", line = 1, caret = 3)
        new.insert("\n")
        new.insert("[Am]Hello [G]world\n")
        assertEquals("{start_of_verse}\nOne\n[Am]Hello [G]world\n{end_of_verse}\n", new.text)
    }

    @Test
    fun `a line pasted with its line break at the end of another leaves no blank line`() {
        val song = TypedSong("{start_of_verse}\nOne\nTwo\n{end_of_verse}\n", line = 1, caret = 3)
        song.insert(" [G]more\n")
        assertEquals("{start_of_verse}\nOne [G]more\nTwo\n{end_of_verse}\n", song.text)
        song.type("new")
        assertEquals("{start_of_verse}\nOne [G]more\nnew\nTwo\n{end_of_verse}\n", song.text)
    }

    @Test
    fun `a line drawn on is broken and joined again with the caret and its strokes on the same words`() {
        fun stroke(at: Int) = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"$at\" path=\"0 0\"}\n"
        val drawn = stroke(at = 0) + stroke(at = 6) + "Paper boat\n"
        val song = TypedSong(drawn, line = 2, caret = 6)
        song.type("\nBig ")
        assertEquals(stroke(at = 0) + "Paper \n" + stroke(at = 4) + "Big boat\n", song.text)
        assertMatches(song)
        repeat(4) {
            song.backspace()
            song.draw()
        }
        song.backspace()
        song.draw()
        assertEquals(drawn, song.text)
        song.type("my ")
        assertEquals(stroke(at = 0) + stroke(at = 9) + "Paper my boat\n", song.text)
    }

    @Test
    fun `chords pasted are read in the player’s notation however many lines hold them`() {
        val line = TypedSong("One\n", line = 0, caret = 0, notation = ChordNotation.GERMAN)
        line.insert("[B]Paper [H]boat ")
        assertEquals("[Bb]Paper [B]boat One\n", line.text)
        val lines = TypedSong("One\n", line = 0, caret = 0, notation = ChordNotation.GERMAN)
        lines.insert("[B]Paper\n[H]Boat")
        assertEquals("One\n[Bb]Paper\n[B]Boat\n", lines.text)
    }

    @Test
    fun `a chord typed is a step that gives its letters back and a line pasted is one step`() {
        val typed = TypedSong("[G]Paper boat\n", line = 0, caret = 6)
        typed.type("[Am]my ")
        listOf("[G]Paper [Am]boat\n", "[G]Paper &#91;Amboat\n", "[G]Paper boat\n").forEach { expected ->
            typed.undo()
            assertEquals(expected, typed.text)
        }
        val pasted = TypedSong("[G]Paper boat\n", line = 0, caret = 0)
        pasted.insert("[Am]Blue [C]sea ")
        pasted.undo()
        assertEquals("[G]Paper boat\n", pasted.text)
    }

    @Test
    fun `a new line starting with a chord is written with it`() {
        val typed = TypedSong("One\n", line = 0, caret = 3)
        typed.type("\n[Am]Two [C]")
        assertEquals("One\n[Am]Two [C]\n", typed.text)
        assertMatches(typed)
        val pasted = TypedSong("One\n", line = 0, caret = 3)
        pasted.insert("\n")
        pasted.insert("  [Am]")
        assertEquals("One\n  [Am]\n", pasted.text)
    }

    @Test
    fun `whatever is typed pasted and taken the field and the text hold the same line`() {
        var changes = 0
        repeat(SONGS) { seed ->
            val random = Random(seed)
            val history = mutableListOf<String>()
            val areChordsInline = random.nextBoolean()
            val (before, after) = AROUND.random(random)
            val song = TypedSong(before + LINES.random(random) + "\n" + after, line = before.count { it == '\n' }, caret = 0, areChordsInline = areChordsInline)
            var cut: String? = null
            repeat(CHANGES) {
                if (!song.isTyping) return@repeat
                changes++
                // No caret stands within a letter and its marks.
                val places = (0..song.words.length).filter { it == song.words.length || Graphemes.clusterStart(song.words, it) == it }
                when (random.nextInt(17)) {
                    0, 1 -> places.random(random).let { start ->
                        // What was typed is drawn long before a hand selects any of it.
                        song.draw()
                        song.moveCaret(start, if (random.nextBoolean()) start else places.filter { it >= start }.random(random))
                    }
                    2, 3 -> if (places.size > 1) {
                        if (song.caret == 0) song.select(places.last())
                        history += "<"
                        song.backspace()
                    }
                    4 -> PASTES.random(random).let { pasted ->
                        history += "($pasted)@${song.caret}"
                        song.insert(pasted)
                    }
                    5 -> places.random(random).let { start ->
                        val end = places.filter { it >= start }.random(random)
                        history += "cut $start-$end"
                        song.draw()
                        song.moveCaret(start, end)
                        if (start != end) {
                            cut = song.words.substring(start, end).filterNot { it == CHORD_STAND_IN }
                            song.backspace()
                        }
                    }
                    6 -> cut?.let {
                        history += "pasted@${song.caret}"
                        song.insert(it)
                    }
                    7 -> song.heldCaret.let { caret ->
                        val count = song.words.take(caret).takeLastWhile { it != ' ' }.length
                        val word = CORRECTIONS.random(random)
                        history += "$count to $word@$caret"
                        song.select(caret)
                        song.correct(count, word)
                    }
                    8 -> {
                        history += "Enter@${song.caret}"
                        song.type("\n", isDrawn = true)
                    }
                    9 -> if (random.nextInt(4) == 0) SHEETS.random(random).let { pasted ->
                        history += "($pasted)@${song.caret}"
                        song.insert(pasted)
                    }
                    10 -> {
                        history += "left@${song.caret}"
                        song.leave()
                    }
                    11 -> places.random(random).let { place ->
                        history += "to $place"
                        song.moveCaret(place)
                    }
                    else -> TYPED.random(random).let { typed ->
                        history += "$typed@${song.caret}"
                        song.type(typed, isDrawn = random.nextBoolean())
                    }
                }
                val about = "seed $seed${if (areChordsInline) " inline" else ""}: $history"
                // Half a character is only ever one that was typed so.
                if (about == about.encodeToByteArray().decodeToString()) assertEquals(song.text, song.text.encodeToByteArray().decodeToString(), about)
                assertTrue(song.text.startsWith(before.trimEnd()) && song.text.endsWith(after.trimStart()), "$about changed the parts around it in ${song.text}")
                // An accent typed after a chord and taken again leaves the chord where the text has it from the next frame on.
                if (areChordsInline || history.any { it.startsWith("\u0301") }) song.draw()
                assertMatches(song, about)
                if (random.nextInt(3) == 0) song.draw()
                assertMatches(song, about)
            }
        }
        assertTrue(changes > SONGS * CHANGES / 2, "Only $changes changes are typed before the field is gone")
    }

    @Test
    fun `the caret goes back where a change was made as it is undone and after it as it is done again`() = repeat(SONGS) { seed ->
        val random = Random(seed)
        // Few letters, so that most of what is typed doubles its neighbour.
        val line = listOf("aab", "[G]ab[C]ba", "a[C][G]ba a", "[Am]abba").random(random)
        val song = TypedSong("$line\n", line = 0, caret = 0, areChordsInline = random.nextBoolean())
        song.select(random.nextInt(song.words.length + 1))
        val before = song.heldCaret
        val isTaking = song.caret > 0 && random.nextBoolean()
        if (isTaking) song.backspace() else song.type(listOf("a", "b", "ab", "aa", "ba").random(random))
        song.draw()
        if (song.text == "$line\n") return@repeat
        val after = song.heldCaret
        val about = "seed $seed: $line at $before, then ${song.text}"
        song.undo()
        assertEquals("$line\n", song.text, about)
        assertEquals(before, song.heldCaret, about)
        song.redo()
        assertEquals(after, song.heldCaret, about)
    }

    /** Asserts that the field holds the words and chords of its line as the text writes it. */
    private fun assertMatches(song: TypedSong, about: String = "") {
        if (!song.isTyping) return
        song.settle()
        assertEquals(if (song.areChordsInline) song.lyrics.withChordStandIns() else song.lyrics.text, song.words, about)
        val written = song.written ?: ChordProLine.Lyrics(text = "", chords = emptyList())
        if (song.written == null && song.words.isBlank()) return
        assertEquals(written.text, song.lyrics.text, about)
        assertEquals(written.chords.map { it.position to it.name }, song.lyrics.chords.map { it.position to it.name }, "$about in ${song.text}")
    }

    @Test
    fun `a note written for a line gone from the song goes after its part`() {
        var text = "{start_of_verse}\nA\n{end_of_verse}\n"
        val edits = LaneEdits(readingOf = ::BackingDraftReading, onDraftChanged = { _, change -> text = change(text) }, isInert = { false }, keepsStyles = true)
        edits.noteAdded(LinePlace(block = 2, at = 4), words = "Softly", style = CommentStyle.PLAIN, selector = null)
        assertEquals("{start_of_verse}\nA\n{end_of_verse}\n\n{comment: Softly}\n", text)
    }

    private companion object {
        const val SONGS = 300
        const val CHANGES = 30

        /** Of one line, as a line's field takes them. */
        val HARD = (HardName.entries.map { it.text } + HardText.entries.map { it.text })
            .filter { text -> text.isNotEmpty() && text.length < 50 && text.none { it in "\r\n\u0085\u2028\u2029" } }
        val CORRECTIONS = listOf("the", "boats", "a", "it’s")
        val LINES = listOf("[G]Paper boat", "Oh boat", "Oh [C][G]my <b>pa[D]per</b> boat & sea", "[Am]", "a")
        val TYPED = listOf("[Am]", "[C]my ", "o", " ", "[softly]", "[", "]", "Am]", "[G", "&amp;", "<b>", "- ", "word", "\u0301") + HARD
        val SHEETS = listOf("Two\nThree\n\nFour", "[Verse 2]\nTwo\n\n[Chorus]\nThree", "G    C\nTwo three", "{start_of_chorus}\n[G]Two\n{end_of_chorus}\n")

        /** What stands before and after a part typed into: at the song's start, middle, and end, sections and paragraphs around it. */
        val AROUND = listOf("", "{start_of_intro}\nFirst\n{end_of_intro}\n\n", "First\n\n").flatMap { before ->
            listOf("", "\n{start_of_chorus}\nLast\n{end_of_chorus}\n", "\nLast\n\nThe very last\n").map { before to it }
        }
        val PASTES = listOf("[Am]Blue [C]sea ", "[G]", "x[y]z", "[C]a[G", "F]b", "one [Dm7] two", "#") + HARD
    }
}
