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

import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetLimits
import com.pandulapeter.campfire.chordpro.convert.ChordSheetSectionLabels
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song
import kotlin.time.Duration

/**
 * Reads one song as OnSong writes it, an `.onsong` file or the text its library keeps: a header up to the first blank
 * line, of `Label: value` lines or of a bare title line and a bare artist line with labelled ones after them, then a body
 * of sections (see [OnSongBody]), chords in brackets or on rows over the lyrics, and the ChordPro directives OnSong accepts as
 * they are, which may be the whole song.
 *
 * OnSong keeps a song's key and chords as they sound, and shows them moved down by its capo
 * (https://onsongapp.com/docs/features/capo/), where a Campfire file's are the shapes its capo raises: both are moved
 * down by the capo. A ChordPro `{capo}` is the text's own statement about its chords, so it is left as written.
 */
internal object OnSongFile {

    /**
     * What OnSong's library says about a song beside its text, which only fills in what the text leaves out.
     *
     * @param isCapoOff Whether the song's capo is switched off, OnSong then showing its number over the chords as written.
     */
    class Details(
        val title: String?,
        val artist: String?,
        val key: String?,
        val capo: Int?,
        val isCapoOff: Boolean,
        val tempo: Int?,
        val time: String?,
        val duration: Duration?,
        val copyright: String?,
        val keywords: String?,
    )

    /**
     * A song read.
     *
     * @param soundingKey The key it sounds in, where it names one.
     * @param capo The capo in its file.
     * @param tempo The tempo in its file.
     * @param areShapesMoved Whether its chords are the shapes [capo] raises to what OnSong plays.
     */
    class Read(val text: String, val soundingKey: String?, val capo: Int, val tempo: Int?, val areShapesMoved: Boolean)

    /**
     * The song as ChordPro, or the songs of a set OnSong exported into a single file, parted by `{new_song}`;
     * [fallbackTitle], the file's name, titles one whose header names no title.
     */
    fun read(text: String, fallbackTitle: String): String =
        songsOf(text).joinToString("\n{new_song}\n") { read(it, fallbackTitle, details = null).text }

    fun read(text: String, fallbackTitle: String, details: Details?): Read {
        ChordSheetLimits.requireReadable(text)
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').lines().dropWhile { it.isBlank() }
        val labelled = mutableMapOf<String, String>()
        val bare = mutableListOf<String>()
        val directives = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val sectionLines = mutableListOf<String>()
        val lastUnlabelled = lines.asSequence().takeWhile { it.isNotBlank() }.indexOfLast { !it.isLabelled() && !OWN_LABEL.matches(it.trim()) }
        var bodyStart = lines.size
        for ((index, line) in lines.withIndex()) {
            if (line.isBlank()) {
                bodyStart = index + 1
                break
            }
            if (DIRECTIVE.matches(line.trim())) {
                directives += line.replace(BRACKETED_KEY, "{key: $1}")
                continue
            }
            val label = LABELLED_LINE.matchEntire(line.trim())?.takeIf { it.groupValues[1].lowercase() in LABELS }
            if (label != null) {
                val name = label.groupValues[1].lowercase()
                if (labelled[name].isNullOrEmpty()) labelled[name] = label.groupValues[2].trim()
                continue
            }
            // A label of the player's own is one of the header's while only labels follow it: a lyric or a heading may hold a colon too.
            // A section's name among them (`Intro: G D`) says how the song goes, and its chords are the song's to move.
            if (labelled.isNotEmpty() && index > lastUnlabelled) {
                if (line.isSection()) sectionLines += line else remarks += line
                continue
            }
            // A file with no header starts with its first chord row, unless that row is the one word the song is
            // called by: a song called "Am" is exported as Am.onsong. One right under the title is the song's too where
            // words follow it, but for an artist the library names so: a band may be called "D-A-D". Without a blank line after it, the header ends where a third bare line
            // would be, or a bare line after a labelled one, since the bare ones come first.
            val isNamed = when {
                bare.isEmpty() -> index > 0 || line.trim().equals(fallbackTitle, ignoreCase = true)
                else -> line.isSameAs(details?.artist) || !lines.getOrElse(index + 1) { "" }.isSung()
            }
            val isChordRow = !isNamed && ChordSheetConverter.isChordLine(line)
            if (isChordRow || bare.size == 2 || labelled.isNotEmpty() || directives.isNotEmpty()) {
                bodyStart = index
                break
            }
            bare += line.trim()
        }
        // The library names the song whatever its text starts with, so bare lines that are neither its title nor its
        // artist, with no label to say they are a header, are the first lines of the song, their chords over the same words.
        val isHeader = details == null || labelled.isNotEmpty() || bare.getOrNull(0).isSameAs(details.title) || bare.getOrNull(1).isSameAs(details.artist)
        // A label left empty says nothing, so the library may, and a key may be written as the chord it is.
        val header = labelled.filterValues { it.isNotEmpty() }.mapValues { (name, value) -> if (name == "key") value.removeSurrounding("[", "]").trim() else value }
        val bodyLines = if (isHeader) sectionLines + listOfNotNull("".takeIf { sectionLines.isNotEmpty() }) + lines.drop(bodyStart) else lines.filterIndexed { index, line -> index >= bodyStart || !DIRECTIVE.matches(line.trim()) }
        val body = ForeignSongBody.chordProOf(if (directives.isEmpty()) OnSongBody.cleaned(bodyLines) else directives + "" + OnSongBody.cleaned(bodyLines))
        val metadata = ChordProParser.parseMetadata(body)
        val capo = metadata.capo ?: (header["capo"]?.toIntOrNull() ?: details?.capo)?.takeIf { it > 0 && it in Song.CAPO_RANGE } ?: 0
        val tempo = header["tempo"]?.toIntOrNull()?.takeIf { it in MetronomeSettings.TEMPO_RANGE } ?: details?.tempo
        val isCapoOff = metadata.capo == null && details?.isCapoOff == true
        val comments = remarks.mapNotNull(ForeignSongHeader::headerValue) + listOfNotNull("Capo $capo".takeIf { isCapoOff && capo > 0 })
        val written = ForeignSongHeader.songText(comments.joinToString("") { "{comment: $it}\n" } + body) {
            directive("title", header["title"] ?: bare.getOrNull(0)?.takeIf { isHeader } ?: details?.title ?: fallbackTitle, "t")
            directive("artist", header["artist"] ?: bare.getOrNull(1)?.takeIf { isHeader } ?: details?.artist)
            directive("key", header["key"] ?: details?.key)
            directive("capo", capo.takeIf { it > 0 && !isCapoOff }?.toString())
            directive("tempo", tempo?.toString())
            directive("time", header["time"]?.takeIf { ChordProTime.parse(it) != null } ?: details?.time)
            directive("duration", (header["duration"]?.let(ChordProDuration::parse) ?: details?.duration)?.let(ChordProDuration::format))
            directive("copyright", header["copyright"] ?: header["footer"] ?: details?.copyright)
            tags((listOfNotNull(header["keywords"], header["topic"]).ifEmpty { listOfNotNull(details?.keywords) }).flatMap { it.split(',', ';') })
        }
        val shift = if (metadata.capo != null || isCapoOff) 0 else -capo
        return Read(
            // Tab frets are counted from the capo, so they stay.
            text = if (shift == 0) written else ChordProTransposer.transposeText(written, semitones = shift, capo = shift),
            soundingKey = metadata.key ?: header["key"] ?: details?.key,
            capo = if (isCapoOff) 0 else capo,
            tempo = metadata.tempo?.toIntOrNull() ?: tempo,
            areShapesMoved = metadata.capo == null,
        )
    }

    /**
     * The songs of [text], which the export of a set into one file parts by a line of three dashes. A song may draw such a
     * line itself, so the lines part songs only where one of them has a header right under it, a title with a label below,
     * and even there not over a line that is no title: a section's name, or chords.
     */
    private fun songsOf(text: String): List<String> {
        val parts = mutableListOf(mutableListOf<String>())
        text.replace("\r\n", "\n").replace('\r', '\n').lineSequence().forEach { line -> if (line.trimEnd() == SONG_SEPARATOR) parts += mutableListOf<String>() else parts.last() += line }
        if (parts.drop(1).none(::hasHeader)) return listOf(text)
        val songs = mutableListOf(parts.first())
        parts.drop(1).forEach { part -> if (hasHeader(part) || !isInsideSong(part)) songs += part else songs.last() += listOf(SONG_SEPARATOR) + part }
        return songs.map { it.joinToString("\n") }.filter { it.isNotBlank() }.ifEmpty { listOf(text) }
    }

    private fun hasHeader(part: List<String>) =
        part.firstOrNull()?.isLabelled() == false && part.drop(1).takeWhile { it.isNotBlank() }.take(2).any { it.isLabelled() }

    /** Whether [part] starts with what no title is; a single chord's name may be one ("Am"). */
    private fun isInsideSong(part: List<String>): Boolean {
        val first = part.firstOrNull { it.isNotBlank() }?.trim() ?: return false
        return '[' in first || ChordSheetSectionLabels.headingOf(first, startsParagraph = false) != null || ' ' in first && ChordSheetConverter.isChordLine(first)
    }

    /** Whether this line may be the words under a chord row, or another row, and not the header's or a heading's. */
    private fun String.isSung(): Boolean {
        val line = trim()
        return line.isNotEmpty() && !line.endsWith(':') && !DIRECTIVE.matches(line) && !line.isLabelled()
    }

    /** Whether this line is a section's name with something after its colon. */
    private fun String.isSection() = ChordSheetSectionLabels.headingOf(substringBefore(':') + ":", startsParagraph = true) != null

    private fun String.isLabelled() = LABELLED_LINE.matchEntire(trim())?.let { it.groupValues[1].lowercase() in LABELS } == true

    private fun String?.isSameAs(other: String?) = this != null && other != null && LibraryFiles.identityKey(trim()) == LibraryFiles.identityKey(other.trim())

    /** The labels OnSong's header may hold, in lower case; what a song has no place for is left out. */
    private val LABELS = setOf(
        "title", "artist", "author", "key", "transposedkey", "in", "transpose", "capo", "tempo", "time", "duration", "book", "number", "flow",
        "midi", "midi-index", "keywords", "topic", "copyright", "footer", "ccli", "restrictions", "pitch", "subdivision", "beat", "tuning", "scene",
        "original key", "originalkey", "original capo",
    )

    private const val SONG_SEPARATOR = "---"

    private val LABELLED_LINE = Regex("""([A-Za-z- ]+):\s*(.*)""")

    /** A label that is none of [LABELS], with something after it that holds no chord. */
    private val OWN_LABEL = Regex("""\p{L}[\p{L}\p{N} '’/-]{0,30}:\s*[^\s\[][^\[]*""")

    private val BRACKETED_KEY = Regex("""\{\s*key\s*:\s*\[([^\[\]{}]+)]\s*\}""", RegexOption.IGNORE_CASE)

    private val DIRECTIVE = Regex("""\{[^{}]*\}""")
}
