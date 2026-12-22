/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.convert.ChordSheetLyrics
import com.pandulapeter.campfire.data.formats.document.XmlElement
import com.pandulapeter.campfire.data.formats.document.parseXml
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings

/**
 * Reads one song of OpenLyrics (https://docs.openlyrics.org), the XML that OpenLP and other worship projection programs
 * exchange songs in. Its `<lyrics>` hold a `<verse>` or an `<instrument>` per section, named by a letter and a number
 * (`v1`, `c`), each of one or more `<lines>` where text, `<chord>`, `<br/>`, `<comment>`, and formatting `<tag>`s mix.
 *
 * A song in several languages repeats a verse's name under another `lang` or `translit`. The language of the first
 * section is the song, and every other one follows it whole, its sections labelled with it, so that the song reads
 * through without a translation between its verses and no words are left out.
 *
 * `<verseOrder>` decides the order of the song's own language. ChordPro can recall only the latest chorus, so any other
 * section sung again is a comment naming it, never written out twice. A section the order leaves out comes after it.
 */
internal object OpenLyricsSong {

    /** Whether [text] is an OpenLyrics song, told without parsing it: an OpenSong song has the same root. */
    fun isSong(text: String) = OpenSongSet.isSong(text) && NAMESPACE in text.take(OpenSongSet.HEAD_LENGTH)

    /** The song as ChordPro, or null where [text] cannot be read; [fallbackTitle] titles one without a title. */
    fun read(text: String, fallbackTitle: String): String? {
        val root = try {
            parseXml(text, keepsTextRuns = true)
        } catch (_: IllegalArgumentException) {
            return null
        } catch (_: IllegalStateException) {
            return null
        }
        val documentLanguage = root.language ?: DEFAULT_LANGUAGE
        val versions = (root.child("lyrics") ?: return null).children
            .filter { it.localName == "verse" || it.localName == "instrument" }
            .map { Section(it, Version(it.language ?: documentLanguage, it.attribute("translit"))) }
            .filter { it.body.isNotEmpty() }
            .groupBy { it.version }
        val version = versions.keys.firstOrNull() ?: Version(documentLanguage, null)
        val properties = root.child("properties")
        fun value(name: String) = properties?.child(name)?.text?.trim()?.takeIf { it.isNotEmpty() }
        fun values(list: String, name: String) = properties?.child(list)?.children.orEmpty().filter { it.localName == name && it.text.isNotBlank() }
        // Titles and themes are translated as verses are, and only those in the song's own language name it.
        fun ownValues(list: String, name: String) = values(list, name).let { all ->
            all.filter { Version(it.language ?: documentLanguage, it.attribute("translit")) == version }.ifEmpty { all }.map { it.text }
        }
        val order = value("verseOrder")?.lowercase()?.split(WHITESPACE)?.take(MAX_ORDER_LENGTH).orEmpty()
        val body = versions.entries.flatMapIndexed { index, (other, sections) ->
            if (index == 0) ordered(sections, order) else sections.map { it.written(suffix = " ($other)") }
        }
        val authors = values("authors", "author").groupBy({ it.attribute("type") }, { it.text })
        val song = ForeignSongHeader.songText(body.joinToString("\n\n")) {
            directive("title", ownValues("titles", "title").firstOrNull() ?: fallbackTitle)
            directive("subtitle", value("variant"))
            (authors[null] ?: (authors["words"].orEmpty() + authors["music"].orEmpty()).distinct()).forEach { directive("artist", it) }
            authors["words"].orEmpty().forEach { directive("lyricist", it) }
            authors["music"].orEmpty().forEach { directive("composer", it) }
            authors["arrangement"].orEmpty().forEach { directive("arranger", it) }
            directive("key", value("key")?.let(OpenLyricsChords::respelled))
            val tempo = properties?.child("tempo")?.takeIf { it.attribute("type") != "text" }?.text?.trim()?.toIntOrNull()
            directive("tempo", tempo?.takeIf { it in MetronomeSettings.TEMPO_RANGE }?.toString())
            directive("time", value("timeSignature")?.takeIf { ChordProTime.parse(it) != null })
            directive("copyright", value("copyright"))
            tags(ownValues("themes", "theme"))
        }
        // The transposition is the song's own, from the chords as written to the ones to be shown, so the chords and the
        // key are moved for good, as the app does when it writes a transposition into a file.
        return ChordProTransposer.transposeText(
            text = ChordProNotation.convertText(song, from = ChordNotation.STANDARD, to = ChordNotation.STANDARD),
            semitones = value("transposition")?.toIntOrNull()?.takeIf { it in TRANSPOSITION_RANGE } ?: 0,
        )
    }

    /** [sections] in the order [order] names them, see the class. A name stands for its lettered parts (`v1` for `v1a` and `v1b`) too. */
    private fun ordered(sections: List<Section>, order: List<String>): List<String> {
        val byName = sections.groupBy { it.name }
        val unwritten = LinkedHashMap(byName)
        var latestChorus: Section? = null
        val written = mutableListOf<String>()
        order.forEach { name ->
            (listOf(name) + ('a'..'z').map { name + it }).forEach { part ->
                val first = unwritten.remove(part)
                if (first != null) {
                    first.forEach { written += it.written() }
                    first.lastOrNull { it.isChorus }?.let { latestChorus = it }
                } else {
                    byName[part]?.forEach { written += if (it === latestChorus) "{chorus}" else "{comment: ${it.label}}" }
                }
            }
        }
        return written + unwritten.values.flatten().map { it.written() }
    }

    /** A language of the song: the one its words are in, and the one whose spelling they are written out in, if another. */
    private data class Version(val language: String, val transliteration: String?) {
        override fun toString() = ForeignSongHeader.headerValue(listOfNotNull(language, transliteration).joinToString(", ")).orEmpty()
    }

    private class Section(element: XmlElement, val version: Version) {
        val name = element.attribute("name")?.trim()?.lowercase().orEmpty()
        val body = element.children.filter { it.localName == "lines" }.map(::linesOf).filter { it.isNotEmpty() }.joinToString("\n")
        private val kind = SECTION_NAME.matchEntire(name)?.let { match ->
            KINDS[match.groupValues[1].first()]?.let { (label, environment) ->
                val isOutro = element.localName == "instrument" && match.groupValues[1] == "o"
                val number = match.groupValues[2]
                (if (isOutro) "Outro" else label) + (if (number.isEmpty()) "" else " $number") to environment
            }
        }
        val label = kind?.first ?: ForeignSongHeader.headerValue(name) ?: "Verse"
        val isChorus = kind?.second == "chorus"

        fun written(suffix: String = "") = when (val environment = kind?.second) {
            null -> "{comment: $label$suffix}\n$body"
            else -> "{start_of_$environment: $label$suffix}\n$body\n{end_of_$environment}"
        }
    }

    /** One `<lines>`, under a comment saying who sings it and how many times where it does. */
    private fun linesOf(element: XmlElement): String {
        val text = LineWriter().apply { element.children.forEach(::write) }.text()
        if (text.isEmpty()) return ""
        val repeat = element.attribute("repeat")?.trim()?.toIntOrNull()?.takeIf { it > 1 }?.let { "${it}x" }
        val note = listOfNotNull(element.attribute("part")?.let(ForeignSongHeader::headerValue), repeat).joinToString(", ")
        return if (note.isEmpty()) text else "{comment: $note}\n$text"
    }

    /**
     * Writes the mixed content of a `<lines>`: the whitespace of the file is its layout, so only a `<br/>` ends a line,
     * or the end of the `<line>` each one had up to version 0.7.
     * A chord is set where its element starts, whether or not it wraps the words it is played over.
     */
    private class LineWriter {
        private val written = mutableListOf<String>()
        private val lyric = StringBuilder()
        private val chords = mutableListOf<Pair<Int, String>>()
        private val comments = mutableListOf<String>()

        fun write(node: XmlElement) {
            when (node.localName) {
                XmlElement.TEXT_RUN -> node.text.forEach { character ->
                    if (!character.isWhitespace()) lyric.append(character) else if (lyric.isNotEmpty() && !lyric.endsWith(' ')) lyric.append(' ')
                }
                "br" -> endLine()
                "line" -> {
                    node.children.forEach(::write)
                    endLine()
                }
                "comment" -> ForeignSongHeader.headerValue(node.text)?.let { comments += "{comment: $it}" }
                "chord" -> {
                    // Several chords over one syllable are nested, the innermost played first.
                    val nested = generateSequence(node) { chord ->
                        chord.children.singleOrNull { it.name != XmlElement.TEXT_RUN || it.text.isNotBlank() }?.takeIf { it.localName == "chord" }
                    }.toList()
                    nested.asReversed().forEach { chord -> OpenLyricsChords.nameOf(chord)?.let { chords += lyric.length to it } }
                    nested.last().children.forEach(::write)
                }
                // OpenLP has a formatting tag of its own for a line break.
                "tag" -> if (node.children.isEmpty() && node.attribute("name") == "br") endLine() else node.children.forEach(::write)
                else -> node.children.forEach(::write)
            }
        }

        fun text(): String {
            endLine()
            return written.joinToString("\n").trim('\n')
        }

        private fun endLine() {
            // Escaping keeps every character's place, so the chords can be set into the escaped words.
            val words = ChordSheetLyrics.escaped(lyric.toString())
            val line = if (words.isBlank()) {
                chords.joinToString(" ") { "[${it.second}]" }
            } else {
                buildString {
                    var end = 0
                    chords.forEach { (offset, name) ->
                        append(words, end, offset).append('[').append(name).append(']')
                        end = offset
                    }
                    append(words, end, words.length)
                }.trimEnd()
            }
            written += comments
            if (line.isNotEmpty() || (comments.isEmpty() && written.lastOrNull()?.isNotEmpty() == true)) written += line
            lyric.clear()
            chords.clear()
            comments.clear()
        }
    }

    private val XmlElement.language get() = attribute("lang")?.trim()?.lowercase()?.substringBefore('-')?.takeIf { it.isNotEmpty() }

    /** What the one-letter section names stand for, and the ChordPro environment each opens, if any. */
    private val KINDS = mapOf(
        'v' to ("Verse" to "verse"),
        'c' to ("Chorus" to "chorus"),
        'b' to ("Bridge" to "bridge"),
        'p' to ("Pre-chorus" to null),
        'i' to ("Intro" to null),
        's' to ("Solo" to null),
        'm' to ("Middle" to null),
        'e' to ("Ending" to null),
        'o' to ("Other" to null),
    )

    private val SECTION_NAME = Regex("""([a-z])(\d*[a-z]?)""")

    private val WHITESPACE = Regex("""\s+""")

    /** The language of a document naming none, by the specification. */
    private const val DEFAULT_LANGUAGE = "en"

    /** Far past any song's, and what keeps a hostile order from writing a small file's section names out without end. */
    private const val MAX_ORDER_LENGTH = 500

    private val TRANSPOSITION_RANGE = -11..11

    private const val NAMESPACE = "http://openlyrics.info/namespace/2009/song"
}
