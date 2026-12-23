/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions
import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.chordpro.edit.ChordProLinks
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.runMarks
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems

/**
 * Writes a [ChordProSong] back as canonical ChordPro. The editor works on raw text, so the user's own formatting does
 * not have to survive this; `parse(serialize(parse(x))) == parse(x)` does.
 */
object ChordProSerializer {

    fun serialize(song: ChordProSong): String {
        val chunks = mutableListOf<String>()
        serializeMetadata(song.metadata).takeIf { it.isNotEmpty() }?.let { chunks += it.joinToString("\n") }
        val writer = Writer(song.metadata)
        // A change the song opens with was read after something that ended the header, an empty section that left no
        // block of its own; written straight after the header, it would be read as part of it.
        if (song.blocks.firstOrNull().let { it is ChordProBlock.Timing || it is ChordProBlock.Transpose }) {
            chunks += "{start_of_verse}\n{end_of_verse}"
        }
        var index = 0
        while (index < song.blocks.size) {
            val block = song.blocks[index]
            val sectionStart = sectionStart(song.blocks, index)
            if (sectionStart != null) {
                // A section a comment, a break or a recall cut in two goes back into the one environment it was read
                // from, with what cut it inside: written as two, it would come back as two sections. So do the
                // comments it opens and ends with, which would otherwise come back as standing between sections.
                val end = sectionEnd(song.blocks, sectionStart)
                chunks += serializeSection(song.blocks.subList(index, end), writer)
                index = end
            } else {
                chunks += serializeBlock(block, writer)
                index++
            }
        }
        return chunks.joinToString("\n\n")
    }

    /**
     * The index of the section that the block at [index] starts, which is either that section or the first of the
     * comments it opens with, or null for a block that starts none.
     */
    private fun sectionStart(blocks: List<ChordProBlock>, index: Int): Int? {
        var start = index
        while ((blocks.getOrNull(start) as? ChordProBlock.Comment)?.placement == CommentPlacement.START_OF_SECTION) start++
        return start.takeIf { blocks.getOrNull(it) is ChordProBlock.Section }
    }

    /**
     * The index after the last continuation of the section at [start], and after the comments it ends with; whatever
     * else follows its last piece is not its own.
     */
    private fun sectionEnd(blocks: List<ChordProBlock>, start: Int): Int {
        var end = start + 1
        for (index in start + 1 until blocks.size) {
            val block = blocks[index]
            if (block !is ChordProBlock.Section) continue
            if (!block.isContinuation) break
            end = index + 1
        }
        while ((blocks.getOrNull(end) as? ChordProBlock.Comment)?.placement == CommentPlacement.IN_SECTION) end++
        return end
    }

    private fun serializeMetadata(metadata: ChordProMetadata) = buildList {
        metadata.title?.let { add("{title: $it}") }
        metadata.subtitle?.let { add("{subtitle: $it}") }
        metadata.artists.forEach { add("{artist: $it}") }
        metadata.composer?.let { add("{composer: $it}") }
        metadata.lyricist?.let { add("{lyricist: $it}") }
        metadata.arranger?.let { add("{arranger: $it}") }
        metadata.sortTitle?.let { add("{sorttitle: $it}") }
        metadata.sortArtist?.let { add("{sortartist: $it}") }
        metadata.copyright?.let { add("{copyright: $it}") }
        metadata.album?.let { add("{album: $it}") }
        metadata.coverArt?.let { add("{meta: ${ChordProMetaItems.COVER_NAME} $it}") }
        metadata.year?.let { add("{year: $it}") }
        metadata.key?.let { add("{key: $it}") }
        metadata.capo?.let { add("{capo: $it}") }
        metadata.tempo?.let { add("{tempo: $it}") }
        metadata.time?.let { add("{time: $it}") }
        metadata.duration?.let { add("{duration: $it}") }
        metadata.transpose.takeIf { it != 0 }?.let { add("{transpose: $it}") }
        metadata.tags.forEach { add("{${ChordProMetaItems.TAG_NAME}: $it}") }
        metadata.languages.forEach { add("{meta: ${ChordProMetaItems.LANGUAGE_NAME} $it}") }
        metadata.links.forEach { add("{meta: ${ChordProMetaItems.LINK_NAME} ${ChordProLinks.value(it)}}") }
        metadata.attachments.forEach { add(ChordProAttachments.directive(it)) }
        metadata.definitions.forEach { add(ChordProDefinitions.line(it.name, it.voicing, it.instrument)) }
        metadata.custom.forEach { (name, values) ->
            values.forEach { value -> add(if (value.isEmpty()) "{meta: $name}" else "{meta: $name $value}") }
        }
    }

    /**
     * What the blocks of a song are written relative to, in the order [serialize] writes them.
     *
     * [wholeSongTranspose] is the `{transpose}` the song opens with, which a modulation is written back on top of: it is
     * read as the transposition of the rest of the song, not as an addition to the one before it. [tempo] and [time] are
     * the ones in force, starting from the header's, since a [ChordProBlock.Timing] is complete and only the value it
     * changes is written back: a `{tempo}` restating the one in force would be read as no change at all.
     */
    private class Writer(metadata: ChordProMetadata) {
        val wholeSongTranspose = metadata.transpose
        var tempo = metadata.tempo
        var time = metadata.time

        /** The chord colour in force, which a `{chordcolour}` is written for only where a line's chords change it. */
        var chordColor: Int? = null

        fun chordColor(line: ChordProLine): String? {
            val color = (line as? ChordProLine.Lyrics)?.chords?.firstOrNull { !it.isAnnotation }?.color
            if (line !is ChordProLine.Lyrics || line.chords.none { !it.isAnnotation } || color == chordColor) return null
            chordColor = color
            return color?.let { "{chordcolour: #${it.toString(16).padStart(6, '0')}}" } ?: "{chordcolour}"
        }

        /** The text colour in force, which a `{textcolour}` is written for only where a lyrics line changes it. */
        var textColor: Int? = null

        fun textColor(line: ChordProLine): String? {
            if (line !is ChordProLine.Lyrics || line.color == textColor) return null
            textColor = line.color
            return line.color?.let { "{textcolour: #${it.toString(16).padStart(6, '0')}}" } ?: "{textcolour}"
        }

        fun timing(block: ChordProBlock.Timing) = buildList {
            if (block.tempo != null && ChordProTempo.parse(block.tempo) != ChordProTempo.parse(tempo)) add("{tempo: ${block.tempo}}")
            if (block.time != null && ChordProTime.parse(block.time) != ChordProTime.parse(time)) add("{time: ${block.time}}")
            // A side the model leaves null is no value to write, and the block is a change only where one is written.
            if (isEmpty()) (block.time?.let { "{time: $it}" } ?: block.tempo?.let { "{tempo: $it}" })?.let(::add)
            tempo = block.tempo ?: tempo
            time = block.time ?: time
        }.joinToString("\n")
    }

    private fun serializeBlock(block: ChordProBlock, writer: Writer): String = when (block) {
        is ChordProBlock.Section -> serializeSection(listOf(block), writer)
        is ChordProBlock.Transpose -> "{transpose: ${writer.wholeSongTranspose + block.semitones}}"
        is ChordProBlock.Timing -> writer.timing(block)
        is ChordProBlock.ChorusRecall -> block.label?.let { "{chorus: $it}" } ?: "{chorus}"
        is ChordProBlock.Comment -> when (block.style) {
            CommentStyle.PLAIN -> "{comment: ${block.text}}"
            CommentStyle.ITALIC -> "{comment_italic: ${block.text}}"
            CommentStyle.BOX -> "{comment_box: ${block.text}}"
        }

        ChordProBlock.Break -> "{column_break}"
        is ChordProBlock.Image -> serializeImage(block)
        is ChordProBlock.ChordDiagram -> "{chord: [${block.name}]}"
    }

    /**
     * Every attribute quoted, so that a flag's empty value stays an attribute. A picture drawn by its asset `id` gets the
     * definition it was read through written before it, since the model keeps no definition of its own.
     */
    private fun serializeImage(block: ChordProBlock.Image): String {
        fun quoted(value: String) = if ('"' in value) "'$value'" else "\"$value\""
        val attributes = block.attributes.entries.joinToString(" ") { (key, value) -> "$key=${quoted(value)}" }
        val image = "{image: $attributes}"
        val id = block.attributes["id"]
        return if (id != null && "src" !in block.attributes) "{image: id=${quoted(id)} src=${quoted(block.src)}}\n$image" else image
    }

    /** A section and its continuations, with the blocks that stood between them, as [sectionEnd] collects them. */
    private fun serializeSection(pieces: List<ChordProBlock>, writer: Writer): String {
        val section = pieces.first { it is ChordProBlock.Section } as ChordProBlock.Section
        // A paragraph has no environment of its own, so a label it carries came from the tablature or grid inside
        // it and has to go back onto that, where its lines do not carry it themselves; see `SectionBuilder.openLineMode`.
        // Where the lines of its first environment carry another label, the paragraph's came from an environment opened
        // again before any line of its own, so that empty environment is written to give it back.
        // A directive heading a paragraph, or standing first in an environment, is the section's.
        val over = section.sungOver?.takeUnless { it.isImplicit }?.let { "{x_campfire_over: label=\"${it.name}\"" + (it.times?.let { times -> " times=\"$times\"" } ?: "") + "}\n" }.orEmpty()
        val sungOver = over + section.sungOver?.styleName?.let { "{x_campfire_style: $it}\n" }.orEmpty()
        if (section.type == SectionType.Paragraph) {
            val first = section.lines.firstOrNull { it is ChordProLine.Tab || it is ChordProLine.Grid }
            if (section.label == null || first == null || first.environmentLabel == section.label) return sungOver + serializeLines(pieces, writer, section.label)
            val name = if (first is ChordProLine.Grid) "grid" else "tab"
            return "{start_of_$name: ${section.label}}\n" + serializeLines(pieces, writer)
        }
        val name = environmentName(section.type)
        val body = serializeLines(pieces, writer, sectionEnvironment = name)
        // A delegated environment that is the section says who it is for on its lines, which the start writes back.
        val selected = section.lines.filterIsInstance<ChordProLine.Verbatim>().firstOrNull()?.selector?.let { "$name-$it" } ?: name
        val header = section.label?.let { "{start_of_$selected: $it}" } ?: "{start_of_$selected}"
        val strokes = section.lines.firstOrNull()?.takeIf { it is ChordProLine.Verbatim && it.environment == name }?.let(::strokesOf).orEmpty()
        return strokes + if (body.isEmpty()) "$header\n$sungOver{end_of_$name}" else "$header\n$sungOver$body\n{end_of_$name}"
    }

    /**
     * The lines of a section, with each run of tablature or grid lines wrapped in the environment that says how it
     * is written. They are runs rather than sections of their own, so a solo written as a line of chords over a tab
     * comes back out as one section with a `{start_of_tab}` in the middle of it.
     *
     * The lines of every piece are walked together with the blocks between the pieces, in the order the file had them.
     * A block is written inside a tab or grid environment that the next line after it is still in, which is where the
     * parser found it: a Campfire 3 `{comment: Verse 2}` written outside the tab it stood in would come back as a heading.
     * A comment says itself whether it was in one ([ChordProBlock.Comment.isInTabOrGrid]), and one that was is written
     * inside the environment of the lines around it, opening it early where it came before the first of them.
     */
    private fun serializeLines(
        pieces: List<ChordProBlock>,
        writer: Writer,
        environmentLabel: String? = null,
        sectionEnvironment: String? = null,
    ) = buildList {
        fun lineEnvironmentName(line: ChordProLine, openEnvironment: String?) = lineEnvironmentName(line, openEnvironment, sectionEnvironment)
        val items: List<Any> = pieces.flatMap { piece -> if (piece is ChordProBlock.Section) piece.lines else listOf(piece) }
        var openEnvironment: String? = null
        var openEnvironmentLabel: String? = null
        var openEnvironmentSelector: String? = null
        var openGridEnvironment: Int? = null
        var openVerbatimBlock: Int? = null
        var label = environmentLabel
        // Whether the environment that is open was opened for a comment and has had no line yet, which is then the
        // line that started it rather than one that starts another.
        var isEnvironmentAwaitingLine = false
        fun startEnvironment(line: ChordProLine, environment: String?) {
            environment?.let { environmentName ->
                val environmentLabel = line.environmentLabel ?: label
                val selector = (line as? ChordProLine.Tab)?.selector ?: (line as? ChordProLine.Verbatim)?.selector
                val name = selector?.let { "$environmentName-$it" } ?: environmentName
                add(strokesOf(line) + (environmentLabel?.let { "{start_of_$name: $it}" } ?: "{start_of_$name}"))
                if ((line as? ChordProLine.Grid)?.isHidden == true) add("{x_campfire_hidden}")
                if ((line as? ChordProLine.Tab)?.isPlayed == false) add("{x_campfire_tab: play=\"false\"}")
                (line as? ChordProLine.Tab)?.style?.let { add("{x_campfire_style: $it}") }
                openEnvironmentLabel = environmentLabel
                openEnvironmentSelector = selector
                openGridEnvironment = (line as? ChordProLine.Grid)?.environment
                openVerbatimBlock = (line as? ChordProLine.Verbatim)?.block
                label = null
            }
            openEnvironment = environment
        }
        items.forEachIndexed { index, item ->
            if (item is ChordProBlock) {
                val nextLine = items.subList(index + 1, items.size).firstOrNull { it is ChordProLine } as ChordProLine?
                // A tab stays open across the block only where the tab line after it is still in the same environment.
                val keepsEnvironmentOpen = when {
                    item is ChordProBlock.Comment -> item.isInTabOrGrid
                    openEnvironment == "tab" -> (nextLine as? ChordProLine.Tab)?.continuesEnvironment == true
                    else -> nextLine?.let { lineEnvironmentName(it, openEnvironment) } == openEnvironment
                }
                if (openEnvironment != null && !keepsEnvironmentOpen) {
                    add("{end_of_$openEnvironment}")
                    openEnvironment = null
                }
                if (openEnvironment == null && item is ChordProBlock.Comment && item.isInTabOrGrid) {
                    val environmentLine = items.subList(index + 1, items.size).firstOrNull { it is ChordProLine.Tab || it is ChordProLine.Grid } as ChordProLine?
                    environmentLine?.let { startEnvironment(it, lineEnvironmentName(it, openEnvironment = null)) }
                    isEnvironmentAwaitingLine = true
                }
                add(serializeBlock(item, writer))
                return@forEachIndexed
            }
            val line = item as ChordProLine
            // A paragraph's blank line outside every environment would have ended it, so one there stood in the
            // environment of the line after it, which opened before it.
            if (line == ChordProLine.Blank && openEnvironment == null && sectionEnvironment == null) {
                val environmentLine = items.subList(index + 1, items.size).firstOrNull { it is ChordProLine.Tab || it is ChordProLine.Grid } as ChordProLine?
                environmentLine?.let { startEnvironment(it, lineEnvironmentName(it, openEnvironment = null)) }
                isEnvironmentAwaitingLine = true
            }
            val environment = lineEnvironmentName(line, openEnvironment)
            // A tab line that starts an environment of its own is written in one, even straight after another, and so
            // is a grid line of another environment than the one before it.
            val startsTab = line is ChordProLine.Tab && !line.continuesEnvironment && openEnvironment == "tab" && !isEnvironmentAwaitingLine
            val startsGrid = line is ChordProLine.Grid && openEnvironment == "grid" && (line.label != openEnvironmentLabel || line.environment != openGridEnvironment)
            val startsVerbatim = line is ChordProLine.Verbatim && environment != null && environment == openEnvironment && (line.selector != openEnvironmentSelector || line.block != openVerbatimBlock)
            if (line != ChordProLine.Blank) isEnvironmentAwaitingLine = false
            if (environment != openEnvironment || startsTab || startsGrid || startsVerbatim) {
                openEnvironment?.let { add("{end_of_$it}") }
                startEnvironment(line, environment)
            }
            writer.chordColor(line)?.let(::add)
            writer.textColor(line)?.let(::add)
            add(serializeLine(line))
        }
        openEnvironment?.let { add("{end_of_$it}") }
    }.joinToString("\n")

    /**
     * The environment a line has to be written inside, or null for the lines that need none, [sectionEnvironment] being
     * the one the section itself is. A blank line stays in the
     * [openEnvironment] it is found in: outside one, a blank line ends the paragraph it is in on the way back in, so
     * closing a tab around it would come back as two sections where there was one.
     */
    private fun lineEnvironmentName(line: ChordProLine, openEnvironment: String?, sectionEnvironment: String?) = when (line) {
        is ChordProLine.Tab -> "tab"
        is ChordProLine.Grid -> "grid"
        // A delegated environment written inside a verse is a run of it, and the section that is the environment has it already.
        is ChordProLine.Verbatim -> line.environment.takeIf { it != sectionEnvironment }
        ChordProLine.Blank -> openEnvironment
        else -> null
    }

    private val ChordProLine.environmentLabel
        get() = when (this) {
            is ChordProLine.Tab -> label
            is ChordProLine.Grid -> label
            is ChordProLine.Lyrics, is ChordProLine.Verbatim, ChordProLine.Blank -> null
        }

    private fun environmentName(type: SectionType) = when (type) {
        SectionType.Verse -> "verse"
        SectionType.Chorus -> "chorus"
        SectionType.Bridge -> "bridge"
        is SectionType.Custom -> type.name
        SectionType.Paragraph -> "verse"
    }

    /** The strokes drawn on the run [line] is the first of, which stand right above its start line. */
    private fun strokesOf(line: ChordProLine) = line.runMarks.joinToString("") { LyricMarkDirectives.lineOf(it) + "\n" }

    private fun serializeLine(line: ChordProLine) = when (line) {
        is ChordProLine.Lyrics -> line.marks.joinToString("") { LyricMarkDirectives.lineOf(it) + "\n" } + serializeLyrics(line)
        is ChordProLine.Tab -> line.text
        is ChordProLine.Verbatim -> line.text
        is ChordProLine.Grid -> line.tokens.joinToString(" ") { serializeGridToken(it) }
        ChordProLine.Blank -> ""
    }

    private fun serializeLyrics(line: ChordProLine.Lyrics) = buildString {
        var consumedUntil = 0
        line.chords.sortedBy { it.position }.forEach { chord ->
            val position = chord.position.coerceIn(consumedUntil, line.text.length)
            appendFormatted(line, consumedUntil, position)
            when {
                // A mark stands in the file as its bare text, over the blank the parser left of it in the text.
                chord.isMark -> append(chord.name)
                chord.isAnnotation -> append("[*${chord.name}]")
                else -> append("[${chord.name}]")
            }
            consumedUntil = if (chord.isMark) minOf(position + chord.name.length, line.text.length) else position
        }
        appendFormatted(line, consumedUntil, line.text.length)
    }

    /** The text from [start] to [end] with the tags of the formatting that opens or closes inside it, closing first. */
    private fun StringBuilder.appendFormatted(line: ChordProLine.Lyrics, start: Int, end: Int) {
        for (index in start..end) {
            line.formatting.filter { it.end == index && (index > start || start == 0) }.forEach { append("</${ChordProMarkup.tagOf(it.style)}>") }
            if (index == end) break
            line.formatting.filter { it.start == index }.forEach { range ->
                val color = range.color?.let { " foreground=\"#${it.toString(16).padStart(6, '0')}\"" }.orEmpty()
                append("<${ChordProMarkup.tagOf(range.style)}$color>")
            }
            append(line.text[index])
        }
    }

    private fun serializeGridToken(token: GridToken) = when (token) {
        is GridToken.Bar -> token.text
        is GridToken.Chord -> token.name
        GridToken.Beat -> "."
        is GridToken.Repeat -> token.text
        is GridToken.Strum -> token.text
        is GridToken.Text -> token.text
    }
}
