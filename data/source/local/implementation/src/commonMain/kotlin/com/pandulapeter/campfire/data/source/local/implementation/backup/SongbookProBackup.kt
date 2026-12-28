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
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistSongDocument
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads a SongbookPro library - its `.sbpbackup` backup or the `.sbp` it shares a set as - into the files an import of
 * Campfire's own would have brought: one ChordPro song per song and one setlist per set. Both are zip archives that hold
 * the whole library as one JSON document, `dataFile.txt`, behind a line naming its version; everything else in them
 * (`settings.hive`, `dataFile.hash`) is SongbookPro's own bookkeeping.
 *
 * Nothing about the format is published, so every value is read the way it has been seen written - numbers and
 * booleans as often as strings of them - and one that cannot be read is left out rather than failing the song. A song's
 * own text is already ChordPro; what SongbookPro keeps beside it (the title, the artist, the key, the capo, the tempo,
 * the time signature, the duration, the copyright, a link, the folders it is filed in) is written into its header,
 * except where the text declares the same thing itself. What has no place in a file - a transposition, which Campfire
 * keeps per device, the zoom, the drawings - is not carried over. A set that plays a song at another capo does move its
 * shapes, see [setlistSong].
 */
internal object SongbookProBackup {

    /** The entry that holds the library, which may be much larger than any one song file. */
    const val DATA_FILE_NAME = "dataFile.txt"

    /** What SongbookPro keeps beside [DATA_FILE_NAME] for itself, which is what marks an archive as its own. */
    private val BOOKKEEPING_FILE_NAMES = setOf("dataFile.hash", "settings.hive")

    /** What an archive's entries turned out to be. */
    sealed interface Result {

        /** Not SongbookPro's: the entries are imported as the files they are. */
        data object NotABackup : Result

        /** SongbookPro's, translated into the files of a Campfire library. */
        data class Library(val files: List<ImportedFile>) : Result

        /**
         * SongbookPro's by its shape, but its document could not be read - a format version this does not know, or a
         * truncated backup - so it is reported as one file that was left out rather than imported as text.
         */
        data object Unreadable : Result
    }

    /**
     * What [entries] are. Entries are the archive's, by their names without paths, and include those that were left
     * unread (empty), since SongbookPro's bookkeeping is never read and is still what tells its backup apart from a
     * user's own archive that happens to hold a `dataFile.txt`: without it, or the version line SongbookPro starts its
     * document with, a document that cannot be read is an ordinary file.
     */
    fun read(entries: List<ImportedFile>): Result {
        val data = entries.singleOrNull { it.name.equals(DATA_FILE_NAME, ignoreCase = true) } ?: return Result.NotABackup
        val text = data.bytes.decodeLibraryText()
        val library = parse(text)
        val songs = library?.array("songs")
        if (library == null || songs == null) {
            val isSongbookPros = entries.any { it.name in BOOKKEEPING_FILE_NAMES } || text.startsWithVersionLine()
            return if (isSongbookPros) Result.Unreadable else Result.NotABackup
        }
        return Result.Library(files(library = library, songs = songs))
    }

    private fun files(library: JsonObject, songs: JsonArray): List<ImportedFile> {
        val folderNames = library.array("folders").orEmpty().mapNotNull { element ->
            val folder = element as? JsonObject ?: return@mapNotNull null
            if (folder.isDeleted) return@mapNotNull null
            val id = folder.int("Id") ?: return@mapNotNull null
            val name = folder.text("Name") ?: folder.text("name") ?: return@mapNotNull null
            id to name
        }.toMap()
        val songFiles = mutableMapOf<Int, SongFile>()
        val usedNames = BatchNames()
        val files = songs.filterIsInstance<JsonObject>().filterNot { it.isDeleted }.translatedOrUnread(
            nameOf = { song -> ForeignSongHeader.uniqueName(base = song.text("name") ?: "untitled", extension = LibraryFiles.SONG_EXTENSION, usedNames = usedNames) },
        ) { song ->
            // A song that is a PDF or a picture in SongbookPro keeps its file outside the backup, and has no text here.
            val content = song.text("content") ?: return@translatedOrUnread null
            val title = song.text("name")
            val declaresCapo = ChordProParser.parseMetadata(content).capo != null
            val file = ImportedFile(
                name = ForeignSongHeader.uniqueName(base = title ?: "untitled", extension = LibraryFiles.SONG_EXTENSION, usedNames = usedNames),
                bytes = songText(song = song, title = title, content = content, declaresCapo = declaresCapo, folderNames = folderNames).encodeToByteArray(),
            )
            song.int("Id")?.let { id -> songFiles[id] = SongFile(name = file.name, capo = song.capo ?: 0, declaresCapo = declaresCapo) }
            file
        }
        val sets = library.array("sets").orEmpty().withIndex().filterNot { (_, set) -> (set as? JsonObject)?.objectOf("details")?.isDeleted == true }
        val setlists = sets.translatedOrUnread(nameOf = { (index) -> "#${index + 1}${LibraryFiles.SETLIST_EXTENSION}" }) { (index, element) ->
            val set = element as? JsonObject ?: return@translatedOrUnread null
            val details = set.objectOf("details") ?: return@translatedOrUnread null
            val date = details.text("date")?.take(ISO_DATE_LENGTH)?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess }
            // SongbookPro names a set by its date as often as not, and a setlist needs a title for its file to be named by. One
            // with neither is numbered rather than named: the title is written into the file, and the data layer cannot say a
            // word in the language of whoever reads it.
            val title = details.text("name") ?: date ?: "#${details.int("Id") ?: (index + 1)}"
            val entries = set.array("contents").orEmpty()
                .mapNotNull { it as? JsonObject }
                .filter { !it.isDeleted && (it.int("ItemType") ?: SONG_ITEM_TYPE) == SONG_ITEM_TYPE }
                .sortedBy { it.int("Order") ?: Int.MAX_VALUE }
                .mapNotNull { entry -> entry.int("SongId")?.let(songFiles::get)?.let { song -> setlistSong(song, capo = entry.capo) } }
            ImportedFile(
                name = ForeignSongHeader.uniqueName(base = title, extension = LibraryFiles.SETLIST_EXTENSION, usedNames = usedNames),
                bytes = SetlistDocumentFormat.encode(SetlistDocument(title = title, date = date, songs = entries)).encodeToByteArray(),
            )
        }
        return files + setlists
    }

    /** Whether the text's first non-blank line is a bare version number (`1.0`, `2.0`) with more text after it. */
    private fun String.startsWithVersionLine(): Boolean {
        val text = trimStart()
        return VERSION_LINE.matches(text.substringBefore('\n').trim()) && text.substringAfter('\n', missingDelimiterValue = "").isNotBlank()
    }

    /** The document after its version line (`1.0`), or null where the text is not one. */
    private fun parse(text: String): JsonObject? {
        val trimmed = text.trimStart()
        val json = if (trimmed.startsWith("{")) trimmed else trimmed.substringAfter('\n', missingDelimiterValue = "")
        return parseObject(json)
    }

    private fun parseObject(text: String) = ShallowJson.parse(text) as? JsonObject

    private fun songText(song: JsonObject, title: String?, content: String, declaresCapo: Boolean, folderNames: Map<Int, String>): String {
        // SongbookPro keeps a song's chords and key as they sound and shows them moved down by its capo (a song in Am with a
        // capo on 2 reads "Am (Gm)" and is played in Gm shapes), where a Campfire file's chords and {key} are the shapes its
        // capo raises. A capo the text declares itself is the text's own statement about its chords, so it is left as written.
        val shift = if (declaresCapo) 0 else -(song.capo ?: 0)
        return ForeignSongHeader.songText(content.shapes(shift)) {
            directive("title", title, "t")
            directive("subtitle", song.text("subTitle"), "st", "su")
            directive("artist", song.text("author"))
            directive("key", song.int("key")?.let { (KEYS + MINOR_KEYS).getOrNull(it) }?.let { key -> keyShapes(key, shift) })
            directive("capo", song.capo?.takeIf { it > 0 }?.toString())
            directive("tempo", song.int("TempoInt")?.takeIf { it in MetronomeSettings.TEMPO_RANGE }?.toString())
            directive("time", song.text("timeSig")?.takeIf { ChordProTime.parse(it) != null })
            directive("duration", song.int("Duration")?.takeIf { it > 0 }?.let { ChordProDuration.format(it.seconds) })
            directive("copyright", song.text("Copyright"))
            link(song.text("Url"))
            // Folders are how a SongbookPro library is sorted, which is what tags are for here.
            val folders = song.textList("_folders").mapNotNull { folder -> folder.toIntOrNull()?.let(folderNames::get) ?: folder.takeIf { it.toIntOrNull() == null } }
            tags(folders + song.textList("_tags"))
        }
    }

    /**
     * [song] as a set plays it at [capo]. Only a capo other than the song's own, which is in its file, is an override. It
     * leaves what sounds as it is in SongbookPro, where Campfire's would raise it, so the file's shapes move by as much the
     * other way: a song in Am written as Gm above its capo of 2 is played as Em (three lower) at 5, and as Am (two higher)
     * at 0. Shapes a text's own `{capo}` left as written are not known to be lowered by it, so they stay.
     */
    private fun setlistSong(song: SongFile, capo: Int?): SetlistSongDocument {
        val playedAt = capo?.takeIf { it != song.capo } ?: return SetlistSongDocument(file = song.name)
        return SetlistSongDocument(file = song.name, transposition = if (song.declaresCapo) 0 else song.capo - playedAt, capo = playedAt)
    }

    /** The text moved by [shift]; tab frets are counted from the capo, so they stay. */
    private fun String.shapes(shift: Int) = if (shift == 0) this else ChordProTransposer.transposeText(this, semitones = shift, capo = shift)

    /** SongbookPro's sounding [key] moved by [shift] as the chords are, so the header names the key Campfire sounds. */
    private fun keyShapes(key: String, shift: Int) =
        if (shift == 0) key else ChordProParser.parse(ChordProTransposer.transposeText("{key: $key}", semitones = shift)).metadata.key ?: key

    private val JsonObject.capo get() = int("Capo")?.takeIf { it in Song.CAPO_RANGE }

    private val JsonObject.isDeleted get() = this["Deleted"].let { (it as? JsonPrimitive)?.content?.lowercase() in setOf("true", "1") }

    /** A value as text, the `None` Python writes for nothing included: SongbookPro has written both. */
    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }
        ?.content?.trim()?.takeIf { it.isNotEmpty() && it != "None" }

    private fun JsonObject.int(key: String) = text(key)?.toDoubleOrNull()?.takeIf { it % 1.0 == 0.0 }?.toInt()

    private fun JsonObject.array(key: String) = this[key] as? JsonArray

    /** An object, or the text of one: SongbookPro writes some of its nested values as JSON inside a string. */
    private fun JsonObject.objectOf(key: String) = (this[key] as? JsonObject) ?: text(key)?.let(::parseObject)

    /** A list of names or ids, as an array or as the text of one, its members plain values or objects with a name. */
    private fun JsonObject.textList(key: String): List<String> {
        val element: JsonElement = this[key] as? JsonArray
            ?: text(key)?.let(ShallowJson::parse)
            ?: return emptyList()
        return (element as? JsonArray).orEmpty().mapNotNull { member ->
            when (member) {
                is JsonObject -> member.text("Name") ?: member.text("name") ?: member.int("Id")?.toString()
                is JsonNull -> null
                is JsonPrimitive -> member.content.trim().takeIf { it.isNotEmpty() }
                else -> null
            }
        }
    }

    /** @param declaresCapo Whether the song's text names its capo itself, its chords then being written as that capo's shapes. */
    private class SongFile(val name: String, val capo: Int, val declaresCapo: Boolean)

    /** The keys in the order SongbookPro numbers them, from A, spelled the way the charts of those keys usually are. */
    private val KEYS = listOf("A", "Bb", "B", "C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab")

    /** The minor keys SongbookPro numbers after [KEYS], each the relative minor of the major key twelve places before it. */
    private val MINOR_KEYS = listOf("F#m", "Gm", "G#m", "Am", "Bbm", "Bm", "Cm", "C#m", "Dm", "D#m", "Em", "Fm")

    private val VERSION_LINE = Regex("""\d+(\.\d+)+""")

    private const val SONG_ITEM_TYPE = 1
    private const val ISO_DATE_LENGTH = 10
}
