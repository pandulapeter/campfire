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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetLimits
import com.pandulapeter.campfire.chordpro.convert.ChordSheetSectionLabels
import com.pandulapeter.campfire.chordpro.convert.ChordSheetStructure
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song
import kotlinx.coroutines.yield
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The songs of a JSON document written by an app this has no reader of its own for: any object, at any depth, that holds both
 * a title and a chord sheet, or a chord sheet alone in a list of such songs. A chord sheet is a multi-line text with the
 * structure of one ([ChordSheetStructure]), or one of at least four lines under a key named `lyrics`: a notes app writes every
 * note as a `title` and a `content`, and none of them is a song. JustChords' export, known by its name, holds nothing but
 * songs, so there whatever a song's own key ([JUST_CHORDS_KEY]) holds is its text, and one with none is reported. What else
 * such an object holds that a header can carry - the artist, the key, the capo, the tempo, the time signature, the copyright,
 * the tags - is written into it. The content's first lines are never taken for a title or an artist the object names
 * differently, and stay in the song then; the object's spelling of its title is the one written.
 *
 * Bounded twice: the document is at most [ImportLimits.MAX_TEXT_FILE_SIZE], and the walk stops after [MAX_NODES] values
 * or [MAX_DEPTH] levels with what it has found, JSON inside a string included; past the values, the document is reported as
 * too large beside the songs. No setlists: what a set is in another
 * app's document is a matter of its format.
 */
internal object JsonSongs {

    /** The songs of [text], the document [fileName] holds, as ChordPro files under names unique within the batch, empty where there are none. */
    suspend fun read(text: String, fileName: String): List<ImportedFile> {
        if (text.length > ImportLimits.MAX_TEXT_FILE_SIZE) return emptyList()
        val root = ShallowJson.parse(text) ?: return emptyList()
        val walk = Walk(isJustChords = LibraryFiles.FOREIGN_JSON_EXTENSIONS.any { fileName.endsWith(it, ignoreCase = true) })
        walk.visit(root, depth = 0, nesting = 0)
        return if (walk.isCutShort) walk.files + ImportedFile.unread(fileName, ImportedFile.UnreadReason.TOO_LARGE) else walk.files
    }

    private class Walk(private val isJustChords: Boolean) {
        val files = mutableListOf<ImportedFile>()
        private val usedNames = BatchNames()
        private var nodes = 0
        val isCutShort get() = nodes > MAX_NODES

        suspend fun visit(element: JsonElement, depth: Int, nesting: Int, isAmongSongs: Boolean = false) {
            if (++nodes > MAX_NODES || depth > MAX_DEPTH) return
            when (element) {
                is JsonArray -> {
                    val isOfSongs = element.any { it is JsonObject && it.title() != null && it.content() != null }
                    element.forEach { visit(it, depth + 1, nesting, isAmongSongs = isOfSongs) }
                }
                // An object that is a song is not looked inside: its versions or its history would be read twice.
                is JsonObject -> {
                    val song = song(element, isAmongSongs)
                    if (song == null) {
                        element.values.forEach { visit(it, depth + 1, nesting) }
                    } else {
                        files += song
                        // A backup of hundreds of songs takes seconds in a browser, whose page has only the one thread.
                        yield()
                    }
                }
                is JsonPrimitive -> {
                    // SongbookPro and others write some nested values as JSON inside a string.
                    val content = element.takeIf { it.isString }?.content?.trimStart() ?: return
                    if (nesting < MAX_NESTING && (content.startsWith("{") || content.startsWith("["))) {
                        ShallowJson.parse(content)?.let { visit(it, depth + 1, nesting + 1) }
                    }
                }
            }
        }

        private fun song(song: JsonObject, isAmongSongs: Boolean): ImportedFile? {
            val title = song.title()
            // With no title, only its place says that it is a song: it may be a section of one, or hold the songs itself.
            if (title == null && !isAmongSongs && !(isJustChords && JUST_CHORDS_KEY in song)) return null
            val content = song.content()?.let(::withSections) ?: return if (isJustChords && JUST_CHORDS_KEY in song) unread(title) else null
            if (ChordSheetLimits.isTooLong(content)) return unread(title, ImportedFile.UnreadReason.TOO_LARGE)
            val read = ChordSheet.ofPlainText(content)
            val guessed = ChordSheetConverter.convert(read, String::normalizedToNfc).firstOrNull() ?: return unread(title)
            val guessedHeader = ChordProParser.parseMetadata(guessed)
            val guessedTitle = guessedHeader.title
            val ownTitle = title?.let { ForeignSongHeader.headerValue(it.normalizedToNfc()) }
            val ownArtist = song.firstText(ARTIST_KEYS)?.let { ForeignSongHeader.headerValue(it.normalizedToNfc()) }
            val converted = when {
                ownTitle == null || guessedTitle == null || ChordProParser.parseMetadata(content).title != null -> guessed
                // The guess only took the title line the content repeats, and perhaps its credit; its `{title}` is
                // always the first line, dropped so that the object's own spelling of the title is the one written, and so
                // is the credit where the object names the same artist.
                guessedTitle.equals(ownTitle, ignoreCase = true) -> guessed.substringAfter('\n').let { credited ->
                    when {
                        ownArtist == null || guessedHeader.artist == null -> credited
                        guessedHeader.artist.equals(ownArtist, ignoreCase = true) -> credited.lines().filterNot { it.startsWith("{artist: ") }.joinToString("\n")
                        else -> withoutTitleLine(content) ?: credited
                    }
                }
                else -> ChordSheetConverter.convert(read, String::normalizedToNfc, guessesTitle = false).firstOrNull() ?: return unread(title)
            }
            val text = ForeignSongHeader.songText(converted) {
                directive("title", title, "t")
                directive("artist", song.firstText(ARTIST_KEYS))
                directive("key", song.text("key"))
                directive("capo", song.firstInt(listOf("capo"))?.takeIf { it > 0 && it in Song.CAPO_RANGE }?.toString())
                directive("tempo", song.firstInt(listOf("tempo", "bpm"))?.takeIf { it in MetronomeSettings.TEMPO_RANGE }?.toString())
                directive("time", song.firstText(listOf("time", "timeSignature"))?.takeIf { ChordProTime.parse(it) != null })
                directive("copyright", song.text("copyright"))
                tags(listOf("tags", "folders").flatMap { song.textList(it) })
            }
            return ImportedFile(name = nameOf(title ?: guessedTitle), bytes = text.encodeToByteArray())
        }

        /** The one line the object calls itself by, cut where it is longer than a title can be: no song is left out for that. */
        private fun JsonObject.title(): String? {
            val title = firstText(TITLE_KEYS)?.takeIf { '\n' !in it } ?: return null
            if (title.length <= MAX_TITLE_LENGTH) return title
            var end = Graphemes.clusterEnd(title, 0)
            while (Graphemes.clusterEnd(title, end) <= MAX_TITLE_LENGTH) end = Graphemes.clusterEnd(title, end)
            return title.take(end).trim()
        }

        private fun unread(title: String?, reason: ImportedFile.UnreadReason = ImportedFile.UnreadReason.COULD_NOT_READ) = ImportedFile.unread(nameOf(title), reason)

        private fun nameOf(title: String?) = ForeignSongHeader.uniqueName(base = title.orEmpty(), extension = LibraryFiles.SONG_EXTENSION, usedNames = usedNames)

        /**
         * [content] converted without its first line, the title it repeats, and with no credit guessed from the line under
         * it, which is a line of the song where the object names another artist. Null where the title was not that line's
         * but a label's further down.
         */
        private fun withoutTitleLine(content: String): String? {
            val rest = content.lines().dropWhile(String::isBlank).drop(1).joinToString("\n")
            return ChordSheetConverter.convert(ChordSheet.ofPlainText(rest), String::normalizedToNfc, guessesTitle = false).firstOrNull()
                ?.takeIf { ChordProParser.parseMetadata(it).title == null }
        }

        /**
         * [content] with the bracketed headings of a text that sets its chords inline (`[Chorus]` over `[G]Down by`) made
         * sections: the converter leaves such a text as it is, taking it for ChordPro, where a heading would be a chord. It is
         * ChordPro but for them, so every other line of it stays as written, and so does a text that opens a section itself.
         */
        private fun withSections(content: String): String {
            val lines = content.lines()
            val hasHeading = lines.any { it.trimStart().startsWith('[') && ChordSheetSectionLabels.headingOf(it, startsParagraph = true) != null }
            return if (hasHeading && ChordSheetConverter.isChordPro(content) && lines.none(SECTION_DIRECTIVE::containsMatchIn)) ForeignSongBody.withSections(content) else content
        }

        /** The first multi-line text that is a chord sheet, under the keys a song's text is usually kept under first. */
        private fun JsonObject.content(): String? {
            val candidates = CONTENT_KEYS.mapNotNull { key -> entries.firstOrNull { it.key.equals(key, ignoreCase = true) } } +
                entries.filter { entry -> CONTENT_KEYS.none { it.equals(entry.key, ignoreCase = true) } }
            return candidates.firstNotNullOfOrNull { (key, value) ->
                val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { '\n' in it } ?: return@firstNotNullOfOrNull null
                text.takeIf {
                    ChordSheetStructure.hasSongStructure(it) ||
                        key.equals(LYRICS_KEY, ignoreCase = true) && it.lines().count(String::isNotBlank) >= MIN_LYRICS_LINES
                }
            } ?: if (isJustChords) text(JUST_CHORDS_KEY) else null
        }
    }

    /** A value as text, numbers included, under [key] in any letter case. */
    private fun JsonObject.text(key: String) = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
        ?.let { it as? JsonPrimitive }?.takeIf { it !is JsonNull }?.content?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.firstText(keys: List<String>) = keys.firstNotNullOfOrNull { text(it) }

    /** A whole number, written as a number or as the text of one. */
    private fun JsonObject.firstInt(keys: List<String>) = firstText(keys)?.toDoubleOrNull()?.takeIf { it % 1.0 == 0.0 }?.toInt()

    /** Names as an array of them or as one text. */
    private fun JsonObject.textList(key: String): List<String> {
        val value = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value ?: return emptyList()
        return when (value) {
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.takeIf { member -> member !is JsonNull }?.content?.trim()?.takeIf(String::isNotEmpty) }
            is JsonPrimitive -> listOfNotNull(text(key))
            else -> emptyList()
        }
    }

    /** The start of a section or an environment, long or short (`{start_of_chorus}`, `{soc}`). */
    private val SECTION_DIRECTIVE = Regex("""^\s*\{\s*(?:start_of_|so[a-z]\b)""", RegexOption.IGNORE_CASE)

    private val CONTENT_KEYS = listOf("content", "lyrics", "text", "body", "chordpro", "chords", "sheet")
    private val TITLE_KEYS = listOf("title", "name", "song", "songTitle", "songName")
    private val ARTIST_KEYS = listOf("artist", "author", "composer", "byline")
    private const val LYRICS_KEY = "lyrics"
    private const val JUST_CHORDS_KEY = "rawData"
    private const val MIN_LYRICS_LINES = 4
    private const val MAX_TITLE_LENGTH = 200
    private const val MAX_DEPTH = 32
    private const val MAX_NODES = 200_000

    /** How many levels of JSON inside a string are parsed: SongbookPro writes two. */
    private const val MAX_NESTING = 2
}
