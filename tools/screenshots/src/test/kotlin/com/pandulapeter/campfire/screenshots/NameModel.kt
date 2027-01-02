/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.playing.wrapTransposition

/**
 * What tells one text of a song from every other: [version] is in its lyrics and made once, null in a song just created.
 *
 * @param savedTempo The one Save to song wrote, null for any other.
 * @param key The major key its chords are in, and what the first of them is, in semitones over C.
 */
internal data class SongText(val title: String, val version: Int?, val savedTempo: Int? = null, val key: Int = 0) {

    fun written() = "{title: $title}\n${savedTempo?.let { "{tempo: $it}\n" }.orEmpty()}\n[${CHORDS[key]}]Version $version of these words\n${CADENCE.joinToString(" ") { "[${CHORDS[(key + it).mod(CHORDS.size)]}]" }}\n"

    fun transposed(semitones: Int) = copy(key = (key + semitones).mod(CHORDS.size))

    companion object {
        fun of(text: String) = SongText(
            title = TITLE.find(text)?.groupValues?.get(1).orEmpty(),
            version = VERSION.find(text)?.groupValues?.get(1)?.toInt(),
            savedTempo = TEMPO.find(text)?.groupValues?.get(1)?.toInt()?.takeIf { it >= LOWEST_SAVED_TEMPO },
            key = CHORD.find(text)?.let { chord -> CHORDS.indexOf(chord.groupValues[1]).takeIf { it >= 0 } ?: FLATS.indexOf(chord.groupValues[1]) } ?: 0,
        )

        /** Every tempo saved is this or higher, and every other lower. */
        const val LOWEST_SAVED_TEMPO = 150

        private val CHORDS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        private val FLATS = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

        /** Chords no key but the first one's holds, in semitones over it, for the app to find that key by. */
        private val CADENCE = listOf(5, 7, 0)
        private val CHORD = Regex("""\[([A-G][#b]?)\]""")
        private val TEMPO = Regex("""\{tempo: *(\d+)\}""")
        private val TITLE = Regex("""\{title: *([^}]*)\}""")
        private val VERSION = Regex("""Version (\d+) of these words""")
    }
}

/** How a song is played where it is opened, null and 0 for as its file says, and its number for a MIDI device, which no setlist has. */
internal data class Plays(val tempo: Int? = null, val capo: Int? = null, val transposition: Int = 0, val midi: Int? = null) {
    fun orElse(other: Plays) = Plays(tempo ?: other.tempo, capo ?: other.capo, transposition.takeIf { it != 0 } ?: other.transposition, midi ?: other.midi)
}

/** A song of the library, whatever its file is called: [fileName] is null until the name the app gave it is read back. */
internal class HeldSong(var fileName: String?, var text: SongText, var plays: Plays = Plays()) {
    /** What it was called before the rename under way. */
    var nameBefore: String? = null

    /** Whether it is being brought back, which leaves what is kept for its name as it is; a renamed song brings its own. */
    var isRestored = false

    /** Whether its tempo went into its file as it was being renamed, and with it any that is left behind for its new name. */
    var hasSavedTempo = false
}

/** A song in a setlist, or with no [song] the [name] of one that a sync run took out of the library. */
internal class HeldEntry(var song: HeldSong?, var name: String?, var plays: Plays)

/** A setlist, told by its [description]; one that is [isUnclear] holds whatever it is next seen to hold. */
internal class HeldSetlist(val description: String, var fileName: String?, val entries: MutableList<HeldEntry> = mutableListOf(), var isUnclear: Boolean = false) {
    fun entryOf(song: HeldSong) = entries.firstOrNull { it.song === song }
}

internal class HeldDeletion(val song: HeldSong, val name: String, val places: Map<HeldSetlist, Plays>, var isUnclear: Boolean = false)

/** The library as the app has it: the files by name, and what its lists, records, and preferences say. */
internal class SeenLibrary(
    val files: Map<String, SongText>,
    val listed: List<Pair<String, String>>,
    val setlistFiles: List<Setlist>,
    val setlists: List<Setlist>,
    val deleted: List<RecentlyDeleted>,
    val playsShown: (name: String, setlist: String?) -> Plays,
    val playsStored: (name: String) -> Plays,
    val storedNames: Set<String>,
)

/**
 * The library the user was promised, by what was asked for and confirmed: each song followed by who it is, so that a name
 * several songs have had in turn never makes one of them stand for another.
 */
internal class NameModel {
    val songs = mutableListOf<HeldSong>()
    val setlists = mutableListOf<HeldSetlist>()
    val deletions = mutableListOf<HeldDeletion>()
    val deletedSetlists = mutableListOf<HeldSetlist>()

    /** What the preferences still keep for the names of songs a sync run took: the next file of that name is played by it. */
    private val leftBehind = mutableMapOf<String, Plays>()

    /** By the names they went from, the last words of the songs that are gone. */
    private val lastTexts = mutableMapOf<String, SongText>()

    fun songOf(name: String) = songs.firstOrNull { it.fileName == name } ?: songs.firstOrNull { it.fileName == null && it.nameBefore == name }

    /** Whether no song has the file [name] any more. */
    fun isGone(name: String) = songOf(name) == null

    /** What the file [name], which is gone, held last: what an editor nothing was typed in is left as the only copy of. */
    fun lastTextOf(name: String) = lastTexts.getValue(name)

    /** Whether a song has a name by now that is yet to be read back. */
    val isAnyBeingRenamed get() = songs.any { it.fileName == null && it.nameBefore != null }

    /** Whether [name] is what a song was called until a rename whose outcome has not been read back yet, and no other has or had it since. */
    fun isBeingRenamed(name: String) = songs.any { it.fileName == null && it.nameBefore == name } && songs.none { it.fileName == name } && deletions.none { it.name == name }

    fun add(text: SongText, fileName: String? = null) = HeldSong(fileName, text).also {
        songs += it
        if (fileName != null) onNamed(it)
    }

    fun rename(song: HeldSong) {
        song.nameBefore = song.fileName
        song.fileName = null
        forgetPlacesNaming(song)
    }

    fun delete(song: HeldSong) {
        val places = setlists.filter { it.entryOf(song) != null }.associateWith { checkNotNull(it.entryOf(song)).plays }
        deletions.filter { it.places.keys.any(places::containsKey) }.forEach { it.isUnclear = true }
        deletions += HeldDeletion(song, name = checkNotNull(song.fileName), places = places)
        songs -= song
        lastTexts[checkNotNull(song.fileName)] = song.text
        setlists.forEach { setlist -> setlist.entries.removeAll { it.song === song } }
        deletedSetlists.filter { it.entryOf(song) != null }.forEach { it.isUnclear = true }
    }

    fun restore(deletion: HeldDeletion) {
        deletions -= deletion
        val song = deletion.song
        song.nameBefore = null
        song.fileName = null
        song.isRestored = true
        songs += song
        deletion.places.forEach { (setlist, plays) ->
            if (setlist in setlists && !deletion.isUnclear && setlist.entries.none { it.song?.fileName == deletion.name || it.name == deletion.name }) {
                setlist.entries += HeldEntry(song, name = null, plays = plays)
            } else {
                setlist.isUnclear = true
            }
        }
    }

    /** A setlist left with none of the songs it had takes no deleted one back, being another setlist by then. */
    fun untick(setlist: HeldSetlist, entry: HeldEntry) {
        setlist.entries -= entry
        deletions.filter { setlist in it.places }.forEach { it.isUnclear = true }
        // One pressed back already may find the setlist so.
        if (setlist.entries.any { it.song?.isRestored == true }) setlist.isUnclear = true
    }

    /** The file of [song] is gone and nothing that names it was told: a sync run's deletion. */
    fun take(song: HeldSong) {
        val name = checkNotNull(song.fileName)
        songs -= song
        lastTexts[name] = song.text
        (setlists + deletedSetlists).flatMap { it.entries }.filter { it.song === song }.forEach {
            it.song = null
            it.name = name
        }
        if (song.plays != Plays()) leftBehind[name] = song.plays
    }

    /** Every setlist's entry that transposes [song], each of which goes with its file's chords ([moveKey]). */
    fun entriesTransposing(song: HeldSong) = (setlists + deletedSetlists).mapNotNull { it.entryOf(song) }.filter { it.plays.transposition != 0 }

    /** The chords of [song]'s file moved by [semitones], taken off its own transposition and the one of [entries], so that it sounds there as it did. */
    fun moveKey(song: HeldSong, entries: List<HeldEntry>, semitones: Int) {
        fun Plays.moved() = copy(transposition = wrapTransposition(transposition - semitones))
        song.text = song.text.transposed(semitones)
        song.plays = song.plays.moved()
        entries.forEach { it.plays = it.plays.moved() }
    }

    /** The file of [setlist] is gone or has another name, which nothing that names it was told: a sync run's doing. */
    fun moveSetlist(setlist: HeldSetlist, fileName: String?) {
        setlist.fileName = fileName
        if (fileName == null) setlists -= setlist
        deletions.filter { setlist in it.places }.forEach { it.isUnclear = true }
    }

    fun deleteSetlist(setlist: HeldSetlist) {
        setlists -= setlist
        deletedSetlists += setlist
    }

    fun restoreSetlist(setlist: HeldSetlist) {
        deletedSetlists -= setlist
        setlists += setlist
        setlist.fileName = null
        deletions.filter { setlist in it.places }.forEach { it.isUnclear = true }
    }

    /** What a deleted setlist or a deletion's places name by a name that is another song's from here on is not followed. */
    private fun forgetPlacesNaming(song: HeldSong) {
        deletions.forEach { it.isUnclear = true }
        deletedSetlists.filter { it.entryOf(song) != null }.forEach { it.isUnclear = true }
    }

    /** The editor opened on the file [from] while it was being renamed shows that it is called [to]. */
    fun onRenameSeen(from: String, to: String) {
        songs.firstOrNull { it.fileName == null && it.nameBefore == from }?.let { name(it, to) }
    }

    /** The file [name] holds [text] when the editor is about to write over it: a song whose name was yet to be read back has this one. */
    fun onWrittenOver(name: String, text: SongText) {
        if (isGone(name)) songs.firstOrNull { it.fileName == null && it.text == text }?.let { name(it, name) }
    }

    private fun name(song: HeldSong, fileName: String) {
        song.fileName = fileName
        song.nameBefore = null
        onNamed(song)
        song.isRestored = false
        song.hasSavedTempo = false
    }

    /** [song] has its name: whatever still names a file that was called so names this one now. */
    private fun onNamed(song: HeldSong) {
        val name = song.fileName
        (setlists + deletedSetlists).forEach { setlist ->
            setlist.entries.filter { it.name == name }.forEach { entry ->
                if (setlist.entryOf(song) != null) setlist.isUnclear = true
                entry.song = song
                entry.name = null
            }
        }
        deletions.filter { it.name == name }.forEach { it.isUnclear = true }
        leftBehind.remove(name)?.let { if (song.hasSavedTempo) it.copy(tempo = null) else it }?.let { left ->
            song.plays = if (song.isRestored) left.orElse(song.plays) else song.plays.orElse(left)
        }
    }

    /** Reads back the names the app gave, and answers what is not as it was promised, null where everything is. */
    fun differenceFrom(seen: SeenLibrary): String? {
        nameSongs(seen)?.let { return it }
        songs.forEach { song ->
            val file = seen.files[song.fileName]
            if (file != song.text) return "${song.fileName} is to hold ${song.text}, and holds $file"
        }
        (seen.files.keys - songs.map { it.fileName }.toSet()).firstOrNull()?.let { return "nobody asked for the file $it, which holds ${seen.files[it]}" }
        if (seen.listed.sortedBy { it.first } != seen.files.map { it.key to it.value.title }.sortedBy { it.first }) {
            return "the songs list has ${seen.listed.sortedBy { it.first }} of the files ${seen.files}"
        }
        val deleted = seen.deleted.filterIsInstance<RecentlyDeleted.Song>().map { SongText.of(it.song.text) }
        if (deleted.toSet() != deletions.map { it.song.text }.toSet() || deleted.size != deletions.size) return "the songs to restore are ${deletions.map { it.song.text }}, and $deleted can be"
        return setlistDifferenceFrom(seen) ?: playsDifferenceFrom(seen)
    }

    private fun nameSongs(seen: SeenLibrary): String? {
        songs.filter { it.fileName == null }.forEach { song ->
            val name = (seen.files.filterValues { it == song.text }.keys - songs.mapNotNull { it.fileName }.toSet()).firstOrNull()
                ?: return "${song.text} is nowhere among ${seen.files}"
            name(song, name)
        }
        return null
    }

    private fun setlistDifferenceFrom(seen: SeenLibrary): String? {
        if (seen.setlistFiles.map { it.copy(size = 0) }.toSet() != seen.setlists.map { it.copy(size = 0) }.toSet() || seen.setlists.size != seen.setlistFiles.size) {
            return "the setlists listed are ${seen.setlists}, and the files are ${seen.setlistFiles}"
        }
        if (seen.setlists.map { it.description }.sorted() != setlists.map { it.description }.sorted()) return "the setlists are to be ${setlists.map { it.description }}, and are ${seen.setlists.map { it.description }}"
        val deleted = seen.deleted.filterIsInstance<RecentlyDeleted.Setlist>().map { it.setlist.description }.sorted()
        if (deleted != deletedSetlists.map { it.description }.sorted()) return "the setlists to restore are ${deletedSetlists.map { it.description }}, and $deleted can be"
        setlists.forEach { setlist ->
            val file = seen.setlists.first { it.description == setlist.description }
            setlist.fileName = file.fileName
            if (setlist.isUnclear) setlist.adopt(file)
            val held = setlist.entries.map { (it.song?.fileName ?: it.name) to it.plays }.sortedBy { it.first }
            val actual = file.entries.map { it.songFileName to Plays(it.tempo, it.capo, it.transposition) }.sortedBy { it.first }
            if (held != actual) return "the setlist ${setlist.description} is to hold $held, and holds $actual"
            file.entries.firstOrNull { it.songFileName in seen.files && seen.playsShown(it.songFileName, file.fileName) != Plays(it.tempo, it.capo, it.transposition) }?.let {
                return "${it.songFileName} plays as ${seen.playsShown(it.songFileName, file.fileName)} in ${file.fileName}, which says $it"
            }
        }
        return null
    }

    private fun HeldSetlist.adopt(file: Setlist) {
        isUnclear = false
        entries.clear()
        file.entries.mapTo(entries) { entry ->
            val song = songOf(entry.songFileName)
            HeldEntry(song, name = entry.songFileName.takeIf { song == null }, plays = Plays(entry.tempo, entry.capo, entry.transposition))
        }
    }

    private fun playsDifferenceFrom(seen: SeenLibrary): String? {
        songs.forEach { song ->
            val name = checkNotNull(song.fileName)
            val shown = seen.playsShown(name, null)
            if (shown != song.plays) return "$name is to play as ${song.plays}, and plays as $shown"
            if (seen.playsStored(name) != song.plays) return "$name is to play as ${song.plays}, and is stored to play as ${seen.playsStored(name)}"
        }
        val leftOver = seen.storedNames - songs.map { it.fileName }.toSet() - leftBehind.keys
        return if (leftOver.isEmpty()) null else "the preferences still play $leftOver, which nobody has"
    }
}
