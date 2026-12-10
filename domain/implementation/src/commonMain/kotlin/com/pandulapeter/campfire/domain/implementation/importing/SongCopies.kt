/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * Songs of one archive that hold the same text and stay files of their own all the same. A setlist names a song file once,
 * so a song played twice in a set is a copy of its file: taken for one song, as any other repeat of a batch is, the
 * setlist would lose one of the two, with its place, key, capo, and tempo.
 */
internal object SongCopies {

    /**
     * The places in [songs] of each such group: the copies the setlists of their archive name, once one of them names several
     * together. Files picked loose have no archive to say that they were different files somewhere.
     *
     * @param setlistSongs The names each setlist of an archive names its songs by, by the archive ([ImportPlan.SongEntry.origin]).
     */
    fun of(
        songs: List<ImportPlanner.IncomingSong>,
        setlistSongs: Map<Int, List<Set<String>>>,
        comparable: (text: String) -> String,
    ): List<List<Int>> = songs.indices
        .filter { songs[it].sourceFileName != null && songs[it].origin in setlistSongs }
        .groupBy { songs[it].origin to songs[it].fileName }
        .flatMap { (key, sameName) ->
            val setlists = setlistSongs.getValue(key.first!!)
            (if (sameName.size > 1) sameName.groupBy { comparable(songs[it].text) }.values else emptyList()).map { copies ->
                val names = copies.mapTo(hashSetOf()) { songs[it].sourceFileName }
                val together = setlists.map { setlist -> names.filterTo(hashSetOf()) { it in setlist } }.filter { it.size > 1 }
                if (together.isEmpty()) emptyList() else copies.filter { index -> setlists.any { songs[index].sourceFileName in it } }
            }
        }
        .filter { it.size > 1 }

    /**
     * The library file each copy of a group is, null for one the library lacks. A backup coming back finds the very files
     * it was made of. Anywhere else the copies were written in their order under whatever numbers were free, so they are
     * found in that order again, which is what makes a second import of an archive find its setlists unchanged. The copies
     * the library lacks are written under the free numbers, which can come before those of the files it holds, so they
     * take the places those numbers will have among them.
     *
     * @param arrivedAs The name each copy arrived under.
     * @param matches The library file each copy would be on its own.
     * @param held The library's files of the copies' name that hold their text, in the order of their numbers.
     * @param desired The name the copies' header gives them.
     * @param taken The library's files of that name, whatever they hold.
     */
    fun libraryFileNames(
        arrivedAs: List<String>,
        matches: List<String?>,
        held: List<String>,
        desired: String,
        taken: Collection<String>,
    ): List<String?> {
        val own = arrivedAs.map { name -> held.firstOrNull { it == name } ?: held.firstOrNull { LibraryFiles.isSameLibraryName(it, name) } }
        // One matched by a name of an older rule is outside the numbered files, and takes none of them.
        val numbered = matches.indices.filter { matches[it] == null || matches[it] in held }
        val areAllOwn = numbered.all { own[it] != null }
        val places = if (areAllOwn || held.size >= numbered.size) held else (held + freeNames(desired, taken).take(numbered.size - held.size))
            .sortedWith(compareBy({ !LibraryFiles.isSameLibraryName(it, desired) }, { it.length }, { it }))
        return matches.mapIndexed { index, match ->
            val rank = numbered.indexOf(index)
            if (rank < 0) match else if (areAllOwn) own[index] else places.getOrNull(rank)?.takeIf { it in held }
        }
    }

    /** The names the storage gives new files wanting [desired], in its order: the name itself, then its free numbers. */
    private fun freeNames(desired: String, taken: Collection<String>): Sequence<String> {
        val extension = desired.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        val base = desired.removeSuffix(extension)
        return (sequenceOf(desired) + generateSequence(2) { it + 1 }.map { base + LibraryFiles.NAME_SEPARATOR + it + extension })
            .filter { name -> taken.none { LibraryFiles.isSameLibraryName(it, name) } }
    }

    /**
     * Names the songs of a plan as they will be written, as far as a setlist of the plan has to tell them apart: a new song
     * whose text an earlier entry of its name holds takes the next number, the rest the name they ask for.
     */
    class FileNames {
        private val firstTexts = mutableMapOf<String, String>()
        private val counts = mutableMapOf<Pair<String, String>, Int>()

        fun nameOf(entry: ImportPlan.SongEntry): String {
            val fileName = entry.fileName
            val firstText = firstTexts[fileName]
            if (firstText == null) {
                firstTexts[fileName] = entry.text
                return fileName
            }
            // Folded only for a name wanted twice, which most never are.
            val firstKey = fileName to ChordProSplitter.comparable(firstText)
            if (firstKey !in counts) counts[firstKey] = 1
            val key = fileName to ChordProSplitter.comparable(entry.text)
            val count = (counts[key] ?: 0) + 1
            counts[key] = count
            val extension = fileName.substringAfterLast('.', "")
            return if (entry.status == ImportPlan.Status.NEW && count > 1) "${fileName.substringBeforeLast('.')}_$count.$extension" else fileName
        }
    }
}
