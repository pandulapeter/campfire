/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Comment
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockCommentsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}", // 0
        "", // 1
        "{start_of_verse}", // 2
        "[G]First", // 3
        "  {ci: Softly}", // 4
        "Second", // 5
        "{end_of_verse}", // 6
    )

    private fun commentOf(text: String) = ChordProSongBlocks.blocksOf(text).flatMap { it.contents }.filterIsInstance<Comment>().single()

    @Test
    fun `a comment written keeps its directive and indent`() {
        val written = ChordProBlockComments.withCommentWritten(song, commentOf(song), "Loudly\nnow {really}")!!
        assertEquals(song.replace("  {ci: Softly}", "  {ci: Loudly now really}"), written)
        assertEquals("Loudly now really", commentOf(written).text)
    }

    @Test
    fun `a comment written with no words is refused`() {
        assertNull(ChordProBlockComments.withCommentWritten(song, commentOf(song), "  "))
    }

    @Test
    fun `a line that is no comment is neither written nor removed`() {
        val notComment = Comment("Softly", CommentStyle.ITALIC, line = 3, lastLine = 3)
        assertNull(ChordProBlockComments.withCommentWritten(song, notComment, "Words"))
        assertNull(ChordProBlockComments.withCommentRemoved(song, notComment))
    }

    @Test
    fun `a comment removed takes only its line`() {
        assertEquals(song.replace("  {ci: Softly}\n", ""), ChordProBlockComments.withCommentRemoved(song, commentOf(song)))
    }

    @Test
    fun `a comment added goes right after the line named`() {
        val plain = song.replace("  {ci: Softly}\n", "")
        val added = ChordProBlockComments.withCommentAdded(plain, block = 0, after = 0, words = "Slowly")!!
        assertEquals(plain.replace("[G]First\n", "[G]First\n{comment: Slowly}\n"), added.text)
        assertEquals(listOf(4), added.lines)
        assertEquals("Slowly", commentOf(added.text).text)
    }

    @Test
    fun `a comment added after the last block ends the song as its tail`() {
        val plain = song.replace("  {ci: Softly}\n", "")
        val added = ChordProBlockComments.withCommentAfterBlock(plain, block = 0, words = "Fade out", style = CommentStyle.BOX)!!
        assertEquals(plain + "\n{comment_box: Fade out}\n", added.text)
        assertEquals(listOf(7), added.lines)
        assertEquals("Fade out", ChordProSongBlocks.blocksOf(added.text).single().contents.filterIsInstance<Comment>().single().text)
    }

    @Test
    fun `a comment added after a block stands before the next one and with no block after the header`() {
        val two = song + "\n{start_of_chorus}\nThird\n{end_of_chorus}\n"
        val added = ChordProBlockComments.withCommentAfterBlock(two, block = 0, words = "Slowly")!!
        assertEquals(two.replace("{end_of_verse}\n\n", "{end_of_verse}\n\n{comment: Slowly}\n\n"), added.text)
        assertEquals(ChordProSongBlocks.blocksOf(added.text)[1].leadLine, added.lines.single())
        assertEquals(text("{title: Song}", "", "{comment: Slowly}"), ChordProBlockComments.withCommentAfterBlock(text("{title: Song}"), block = null, words = "Slowly")?.text)
        assertNull(ChordProBlockComments.withCommentAfterBlock(two, block = 2, words = "Slowly"))
    }

    @Test
    fun `a comment added over the song’s first block opens the song`() {
        val added = ChordProBlockComments.withCommentAfterBlock(song, block = null, words = "Slowly")!!
        val block = ChordProSongBlocks.blocksOf(song).first()
        val written = song.lines().toMutableList().apply { addAll(block.leadLine, listOf("{comment: Slowly}", "")) }
        assertEquals(written.joinToString("\n"), added.text)
        assertEquals("{comment: Slowly}", added.text.lines()[added.lines.single()])
        assertEquals(added.lines.single(), ChordProSongBlocks.blocksOf(added.text).first().leadLine)
    }

    @Test
    fun `a comment moved walks past one item at a time out of its section and into the next`() {
        val two = song + "\n{start_of_chorus}\n[C]Third\n{end_of_chorus}\n"
        val up = ChordProBlockComments.withCommentMoved(two, commentOf(two), isUp = true)!!
        assertEquals(two.replace("[G]First\n  {ci: Softly}\n", "  {ci: Softly}\n[G]First\n"), up.text)
        assertEquals(listOf(3), up.lines)
        val down = ChordProBlockComments.withCommentMoved(two, commentOf(two), isUp = false)!!
        assertEquals(two.replace("  {ci: Softly}\nSecond\n", "Second\n  {ci: Softly}\n"), down.text)
        val out = ChordProBlockComments.withCommentMoved(down.text, commentOf(down.text), isUp = false)!!
        assertEquals(two.replace("  {ci: Softly}\n", "").replace("{end_of_verse}\n\n", "{end_of_verse}\n\n  {ci: Softly}\n\n"), out.text)
        assertEquals(1, ChordProSongBlocks.blocksOf(out.text)[1].contents.filterIsInstance<Comment>().size)
        val into = ChordProBlockComments.withCommentMoved(out.text, commentOf(out.text), isUp = false)!!
        assertEquals(two.replace("  {ci: Softly}\n", "").replace("{start_of_chorus}\n", "{start_of_chorus}\n  {ci: Softly}\n"), into.text)
        assertEquals(out.text, ChordProBlockComments.withCommentMoved(into.text, commentOf(into.text), isUp = true)?.text)
        val first = ChordProBlockComments.withCommentMoved(up.text, commentOf(up.text), isUp = true)!!
        assertNull(ChordProBlockComments.withCommentMoved(first.text, commentOf(first.text), isUp = true))
    }

    @Test
    fun `a comment added to a section with no line yet goes right after its start line`() {
        val empty = text("{title: Song}", "", "{start_of_verse}", "{end_of_verse}")
        val added = ChordProBlockComments.withCommentAdded(empty, block = 0, after = -1, words = "Slowly")!!
        assertEquals(text("{title: Song}", "", "{start_of_verse}", "{comment: Slowly}", "{end_of_verse}"), added.text)
        assertEquals(listOf(3), added.lines)
    }

    @Test
    fun `a comment is added to no line that is not there`() {
        assertNull(ChordProBlockComments.withCommentAdded(song, block = 0, after = 5, words = "Slowly"))
        assertNull(ChordProBlockComments.withCommentAdded(song, block = 3, after = 0, words = "Slowly"))
    }

    @Test
    fun `a comment for some players is read with its selector which its words keep and its removal takes`() {
        val text = "{start_of_verse}\n[C]Words\n{comment-guitar: Capo 2}\n{ci-ukulele!: Strum}\n{end_of_verse}"
        val comments = ChordProSongBlocks.blocksOf(text).single().contents.filterIsInstance<SongBlockContent.Comment>()
        assertEquals(listOf("Capo 2" to "guitar", "Strum" to "ukulele!"), comments.map { it.text to it.selector })
        assertEquals(CommentStyle.ITALIC, comments[1].style)
        assertEquals("{comment-guitar: Capo 3}", ChordProBlockComments.withCommentWritten(text, comments[0], "Capo 3")?.lines()?.get(2))
        assertEquals("{ci-ukulele!: Strum}", ChordProBlockComments.withCommentRemoved(text, comments[0])?.lines()?.get(2))
    }

    @Test
    fun `a comment styled changes only its directive’s name and a short one stays short`() {
        val boxed = ChordProBlockComments.withCommentStyled(song, commentOf(song), CommentStyle.BOX)!!
        assertEquals(song.replace("  {ci: Softly}", "  {cb: Softly}"), boxed)
        assertEquals(CommentStyle.BOX, commentOf(boxed).style)
        val plain = ChordProBlockComments.withCommentStyled(boxed, commentOf(boxed), CommentStyle.PLAIN)!!
        assertEquals(CommentStyle.PLAIN, commentOf(plain).style)
        assertEquals("Softly", commentOf(plain).text)
    }

    @Test
    fun `a highlight or a comment for some players styled keeps its words and selector`() {
        val text = "{start_of_verse}\n[C]Words\n{highlight: Loud}\n{comment-guitar: Capo 2}\n{end_of_verse}"
        val comments = ChordProSongBlocks.blocksOf(text).single().contents.filterIsInstance<SongBlockContent.Comment>()
        assertEquals("{comment_italic: Loud}", ChordProBlockComments.withCommentStyled(text, comments[0], CommentStyle.ITALIC)?.lines()?.get(2))
        assertEquals("{comment_box-guitar: Capo 2}", ChordProBlockComments.withCommentStyled(text, comments[1], CommentStyle.BOX)?.lines()?.get(3))
        assertNull(ChordProBlockComments.withCommentStyled(text, Comment("Words", CommentStyle.PLAIN, line = 1, lastLine = 1), CommentStyle.BOX))
    }

    @Test
    fun `a comment added in a style is written in its directive`() {
        val added = ChordProBlockComments.withCommentAdded(song, block = 0, after = 0, words = "Slowly", style = CommentStyle.BOX)!!
        assertEquals("{comment_box: Slowly}", added.text.lines()[added.lines.single()])
    }
}
