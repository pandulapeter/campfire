/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.presentation.ui.songView.SongLyrics
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.svg.SvgSource

/**
 * How much of a song [SongLyrics] lays out. The screen fits every section into its columns at once, and measures every
 * chorded line on the main thread, which is right for a song, whose few hundred lines fit a few pages, and fatal for a
 * file that is not one: a songbook concatenated into one `.cho`, or a log file dropped into the folder. One of 60 000
 * lines froze a desktop for seconds and took gigabytes; on a phone it is the app being killed. The limits are several
 * times the longest real song (a long tab file is under 1 000 lines and 60 kB), so no song is ever cut.
 *
 * It is also the one bound on the song details screen's promise that every line is reachable by stepping: past it the
 * notice stands in for the rest.
 */
internal object LayoutBudget {

    const val MAX_LINES = 3_000
    const val MAX_CHARACTERS = 200_000

    /** What a picture among the words counts as besides its drawing: a tag says little, and each is measured and drawn apart. */
    private const val PICTURE_CHARACTERS = 50

    /**
     * The longest run of characters with no space in it that is laid out. Breaking one takes time out of all proportion to
     * its length, on the main thread: one of 200 000 holds it for over a minute. No word, address, or tab line comes near.
     */
    const val MAX_UNBROKEN_CHARACTERS = 10_000

    /**
     * The sections that fit the budget, and whether anything was left out. It stops at the end of the last section that fits, so
     * that what is shown ends where the song pauses; only a first section that does not fit on its own - a file with no blank
     * line in it, which the parser takes for one paragraph - is cut inside, at a line, and left out too where not even its first
     * line fits, since its heading alone would stand for nothing.
     */
    fun fit(sections: List<RenderSection>): Pair<List<RenderSection>, Boolean> {
        var lines = 0
        var characters = 0L
        sections.forEachIndexed { index, section ->
            val sectionLines = (section as? RenderSection.Lines)?.lines?.size ?: 1
            val sectionCharacters = when (section) {
                is RenderSection.Lines -> section.lines.sumOf { it.characterCount() }
                is RenderSection.Comment -> section.text.length.toLong()
                is RenderSection.KeyChange -> section.key.length.toLong()
                is RenderSection.Timing -> section.time.length.toLong() + (section.tempo?.length ?: 0)
                is RenderSection.Image -> section.image.svg.drawnLength()
                is RenderSection.Chords, is RenderSection.BackingOffer -> 0L
            }
            if (lines + sectionLines > MAX_LINES || characters + sectionCharacters > MAX_CHARACTERS || section.hasUnbrokenRun()) {
                return if (index == 0 && section is RenderSection.Lines) listOfNotNull(section.cut()) to true else sections.subList(0, index) to true
            }
            lines += sectionLines
            characters += sectionCharacters
        }
        return sections to false
    }

    /**
     * Whether the whole of [song] fits the budget, which the Visual pane asks: it draws a song whole or not at all, as a
     * song cut short could not be edited past the cut. Past it the page's thousands of parts hold every frame up.
     */
    fun fits(song: ChordProSong): Boolean {
        var lines = 0
        var characters = 0L
        return song.blocks.all { block ->
            when (block) {
                is ChordProBlock.Section -> {
                    lines += block.lines.size
                    characters += block.lines.sumOf { it.characterCount() }
                    block.lines.none { it.hasUnbrokenRun() }
                }
                is ChordProBlock.Comment -> {
                    lines++
                    characters += block.text.length
                    !block.text.isUnbrokenTooLong()
                }
                else -> {
                    lines++
                    if (block is ChordProBlock.Image) characters += block.svg.drawnLength()
                    true
                }
            } && lines <= MAX_LINES && characters <= MAX_CHARACTERS
        }
    }

    /** The lines of [this] that fit the budget on their own, with the comments between them, or null where all that fits is blank. */
    private fun RenderSection.Lines.cut(): RenderSection.Lines? {
        var lines = 0
        var characters = 0L
        val keptParts = mutableListOf<SectionPart>()
        for (part in parts) {
            when (part) {
                is RenderSection.Comment -> {
                    characters += part.text.length
                    if (characters > MAX_CHARACTERS || part.text.isUnbrokenTooLong()) break
                    keptParts += part
                }
                is RenderSection.KeyChange -> {
                    characters += part.key.length
                    if (characters > MAX_CHARACTERS) break
                    keptParts += part
                }
                is SectionPart.Lines -> {
                    val keptLines = part.lines.takeWhile { line ->
                        lines++
                        characters += line.characterCount()
                        lines <= MAX_LINES && characters <= MAX_CHARACTERS && !line.hasUnbrokenRun()
                    }
                    if (keptLines.isNotEmpty()) keptParts += SectionPart.Lines(keptLines, part.tuneOffset)
                    if (keptLines.size < part.lines.size) break
                }
            }
        }
        return copy(parts = keptParts).takeUnless { keptParts.all { part -> part is SectionPart.Lines && part.lines.all { it is ChordProLine.Blank } } }
    }

    private fun RenderSection.hasUnbrokenRun() = when (this) {
        is RenderSection.Lines -> parts.any { part ->
            when (part) {
                is RenderSection.Comment -> part.text.isUnbrokenTooLong()
                is SectionPart.Lines -> part.lines.any { it.hasUnbrokenRun() }
                is RenderSection.KeyChange -> false
            }
        }
        is RenderSection.Comment -> text.isUnbrokenTooLong()
        is RenderSection.KeyChange, is RenderSection.Timing, is RenderSection.Chords, is RenderSection.Image, is RenderSection.BackingOffer -> false
    }

    private fun ChordProLine.hasUnbrokenRun() = when (this) {
        is ChordProLine.Lyrics -> text.isUnbrokenTooLong()
        is ChordProLine.Tab -> text.isUnbrokenTooLong()
        is ChordProLine.Verbatim -> text.isUnbrokenTooLong()
        is ChordProLine.Grid, ChordProLine.Blank -> false
    }

    private fun String.isUnbrokenTooLong(): Boolean {
        if (length <= MAX_UNBROKEN_CHARACTERS) return false
        var run = 0
        return any { character ->
            run = if (character.isWhitespace()) 0 else run + 1
            run > MAX_UNBROKEN_CHARACTERS
        }
    }

    /** What a drawing counts as wherever it is shown, as every place it is repeated at draws it again. */
    private fun SvgSource?.drawnLength(): Long = this?.picture?.textLength?.toLong() ?: 0L

    private fun ChordProLine.characterCount(): Long = when (this) {
        is ChordProLine.Lyrics -> text.length + chords.sumOf { it.name.length } + pictures.sumOf { PICTURE_CHARACTERS + it.svg.drawnLength() }
        is ChordProLine.Tab -> text.length.toLong()
        is ChordProLine.Verbatim -> text.length.toLong()
        is ChordProLine.Grid -> tokens.sumOf { token ->
            when (token) {
                is GridToken.Bar -> token.text.length
                is GridToken.Chord -> token.name.length
                GridToken.Beat -> 1
                is GridToken.Repeat -> token.text.length
                is GridToken.Strum -> token.text.length
                is GridToken.Text -> token.text.length
            }
        }.toLong()
        ChordProLine.Blank -> 0L
    }
}
