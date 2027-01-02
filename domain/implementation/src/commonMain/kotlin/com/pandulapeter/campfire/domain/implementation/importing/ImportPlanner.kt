/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.withFilesOf
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.withDistinctSongs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.yield

/**
 * What an import does with each song and setlist of a batch, as a function of the batch and of what the library
 * holds. Nothing is written and nothing is numbered here: a file that goes in keeps the name its header derives,
 * and the storage layer numbers it as it is written, which is the only moment that can see what is on disk.
 *
 * A name stands for a whole family — `x`, `x_2`, `x_3`… — because the storage layer numbers a name that is taken,
 * while an incoming song is always named by its header and so always asks for the un-numbered one. Holding it
 * against that one file alone reports the second arrangement of a song as a conflict with the first on every
 * re-import of an export, and offers to replace the first with it.
 *
 * A song that arrives under a numbered sibling of its header's name the library lists (`x_2.cho`, as an export hands
 * the second arrangement out) is held against that very file instead: a backup restored with Replace goes back onto
 * the files it came from rather than replacing `x.cho` once and numbering the rest afresh. Each library file is asked
 * about once. The risk accepted with it: a loose file somebody named `x_2.cho` by hand that differs from the library's
 * `x_2.cho` asks to replace it, where it would otherwise arrive as one more numbered file.
 *
 * Setlists follow the same rule by their titles, except that a library setlist whose own title ends in the number
 * (`Route 66` in `route_66`) is nobody's numbered sibling.
 */
internal object ImportPlanner {

    /** What two texts of the same version of a song share: files imported before formatting was automatic must still match their formatted re-imports. */
    fun formattedComparable(text: String) = ChordProSplitter.comparable(ChordProPrettifier.prettify(text))

    /** One song of the batch, already named by its own header (`SongRepository.importFileName`). */
    data class IncomingSong(
        val fileName: String,
        val text: String,
        val sourceFileName: String?,
        val isConverted: Boolean = false,
        /** See [ImportPlan.SongEntry.origin]. */
        val origin: Int? = null,
        /** See [ImportPlan.SongEntry.title]. */
        val title: String = "",
        val artist: String = "",
        /** See [ImportPlan.SongEntry.images]. */
        val images: List<ImportPlan.SongImage> = emptyList(),
        /** See [ImportPlan.SongEntry.wholePageText]. */
        val wholePageText: String? = null,
        /** See [ImportPlan.SongEntry.pageTitle]. */
        val pageTitle: String? = null,
        /** See [ImportPlan.SongEntry.pageArtist]. */
        val pageArtist: String? = null,
        /** See [ImportPlan.SongEntry.cutAfterLines]. */
        val cutAfterLines: Int? = null,
        /** See [ImportPlan.SongEntry.leftOutPartCount]. */
        val leftOutPartCount: Int = 0,
    )

    /** One setlist of the batch, as `SetlistRepository.parseSetlist` named it, and the name of the file it arrived in. */
    data class IncomingSetlist(
        val setlist: Setlist,
        val sourceFileName: String,
        /** See [ImportPlan.SetlistEntry.origin]. */
        val origin: Int? = null,
        /** See [ImportPlan.SetlistEntry.isDated]. */
        val isDated: Boolean = true,
    )

    /**
     * Where each song file of the batch lands, by the name it arrived under, kept apart per picked file it came out of
     * ([ImportPlan.SongEntry.origin]): names are only unique within one archive, and two backups picked together can
     * each hold a different `Amazing Grace.cho`, which each one's setlists mean their own of.
     */
    class SongFileNames(private val byOrigin: Map<Int?, Map<String, String>>) {

        private val all by lazy { byOrigin.values.fold(emptyMap<String, String>()) { names, origin -> names + origin } }
        private val forOrigins = mutableMapOf<Int?, Map<String, String>>()

        /**
         * What a setlist from [origin] points at: its own archive's songs first, then the rest of the batch's, which is
         * what a loose setlist picked beside loose songs, or one naming a song that arrived elsewhere, still finds.
         */
        fun forOrigin(origin: Int?) = forOrigins.getOrPut(origin) { byOrigin[origin]?.let { all + it } ?: all }

        /** Every name of the batch, the later origin's where two share one. */
        fun asMap() = all

        companion object {

            /** Every name under the origin of the files picked loose. */
            fun ofLooseFiles(songFileNames: Map<String, String>) = SongFileNames(mapOf(null to songFileNames))
        }
    }

    /**
     * Plans each song by comparing only the library files in its collision family.
     *
     * Two passes, because whether a song is a question depends on the rest of the batch: a library file the batch
     * brings back unchanged is one the batch says belongs in the library, and replacing it with a different song that
     * wants its name would lose the very song the batch carries - and point every setlist of the batch that names it
     * at the song that replaced it. So every song is held against the library first, and only then against the songs
     * before it, with the library files the batch carries known. A song that wants the name of one of those is one more
     * song of the batch wanting a name an earlier one has, which goes in numbered.
     *
     * @param setlistSongs See [SongCopies.of].
     */
    suspend fun planSongs(
        incoming: List<IncomingSong>,
        libraryFileNames: Collection<String>,
        setlistSongs: Map<Int, List<Set<String>>> = emptyMap(),
        readLibraryText: suspend (fileName: String) -> String?,
    ): List<ImportPlan.SongEntry> {
        val libraryFamilies = libraryFileNames.groupedByFamily(LibraryFiles.SONG_EXTENSIONS)
        val libraryFileNameSet = libraryFileNames.toHashSet()
        val families = mutableMapOf<String, SongFamily>()
        val songs = incoming.inArrivingOrder(LibraryFiles.SONG_EXTENSIONS, { it.fileName }, { it.sourceFileName })
        val familyMembers = songs.map { it.fileName }.distinct().associateWith { desired ->
            desired.familyKeys(LibraryFiles.SONG_EXTENSIONS).firstOrNull()?.let(libraryFamilies::get).orEmpty()
        }
        // The library file each song arrived under, where that is not its own name. An export hands its songs out under
        // their library names while the import names each one by its header, and a library file named before the rule it
        // would be named by today (a letter the table did not know yet, or a file nobody ever renamed) is still the same
        // song when it holds the same text.
        val arrivedAsNames = songs.map { song -> song.sourceFileName?.takeIf { it != song.fileName && it in libraryFileNameSet } }
        val numberedSiblings = songs.map { song ->
            song.sourceFileName?.let { arrivedAs ->
                listedNumberedSibling(arrivedAs, desired = song.fileName, members = familyMembers.getValue(song.fileName), extensions = LibraryFiles.SONG_EXTENSIONS)
            }
        }
        // Every family's library files read up front and in parallel, rather than one file after another as each family
        // comes up: a backup imported back into a large library has a family for every song of it - and where that
        // library was named by an older rule, an arrived-as file for every song of it too.
        val libraryTexts = readAll(
            fileNames = familyMembers.flatMap { (desired, members) -> familyCandidates(desired, members) }
                .plus(arrivedAsNames.filterNotNull())
                .distinct(),
            readLibraryText = readLibraryText,
        )
        val arrivedAsComparables = mutableMapOf<String, String?>()
        val libraryMatches = songs.mapIndexed { index, song ->
            // Two texts are formatted and folded for each song of a backup coming back, on the web's only thread.
            yield()
            val family = families.getOrPut(song.fileName) {
                songFamilyOf(
                    desired = song.fileName,
                    members = familyMembers.getValue(song.fileName),
                    libraryTexts = libraryTexts,
                )
            }
            val arrivedAs = arrivedAsNames[index]
            // Most songs of most imports are the only one of their name, and folding the text of every one of them
            // for a comparison nothing asks for would copy the whole batch once more.
            val comparable = if (!family.hasLibraryTexts && arrivedAs == null) null else formattedComparable(song.text)
            suspend fun isSameAs(fileName: String) = arrivedAsComparables.getOrPut(fileName) {
                (if (fileName in libraryTexts) libraryTexts[fileName] else readLibraryText(fileName))?.let(::formattedComparable)
            } == comparable
            // The file it arrived as is tried before the family's first file holding its text, which matters where the
            // library holds that text twice: a setlist of the batch naming that file then still points where the library's does.
            val libraryFileName = numberedSiblings[index]?.takeIf { comparable != null && isSameAs(it) }
                ?: arrivedAs?.takeIf { isSameAs(it) }
                ?: comparable?.let { family.libraryFileNamesOf(it).firstOrNull() }
            LibraryMatch(family = family, comparable = comparable, libraryFileName = libraryFileName)
        }.toMutableList()
        // How many copies of its group before it the library lacks too, for a song that is one of SongCopies.
        val copyRanks = mutableMapOf<Int, Int>()
        SongCopies.of(songs, setlistSongs, ::formattedComparable).forEach { copies ->
            val first = libraryMatches[copies.first()]
            SongCopies.libraryFileNames(
                arrivedAs = copies.map { songs[it].sourceFileName.orEmpty() },
                matches = copies.map { libraryMatches[it].libraryFileName },
                held = first.comparable?.let(first.family::libraryFileNamesOf).orEmpty(),
                desired = songs[copies.first()].fileName,
                taken = familyMembers.getValue(songs[copies.first()].fileName),
            ).forEachIndexed { index, fileName -> libraryMatches[copies[index]] = libraryMatches[copies[index]].copy(libraryFileName = fileName) }
            copies.filter { libraryMatches[it].libraryFileName == null }.forEachIndexed { rank, index -> copyRanks[index] = rank }
        }
        val keptLibraryFileNames = libraryMatches.mapNotNullTo(hashSetOf()) { it.libraryFileName }
        val askedLibraryFileNames = hashSetOf<String>()
        val entries = songs.mapIndexed { index, song ->
            val (family, libraryComparable, libraryFileName) = libraryMatches[index]
            if (libraryFileName != null) {
                return@mapIndexed song.toEntry(fileName = libraryFileName, status = ImportPlan.Status.IDENTICAL)
            }
            // Folded only once there is an earlier song of the family to hold it against.
            val comparable = libraryComparable ?: if (family.hasPlannedSongs) formattedComparable(song.text) else null
            val repeatedEntryIndex = comparable?.let { family.plannedEntryIndicesOf(it).getOrNull(copyRanks[index] ?: 0) }
            if (repeatedEntryIndex != null) {
                return@mapIndexed song.toEntry(status = ImportPlan.Status.IDENTICAL, repeatedEntryIndex = repeatedEntryIndex)
            }
            family.plan(index = index, text = song.text)
            // The question is about one library file - the numbered sibling the song arrived as, else the one under its
            // name - so it is raised once: a second song wanting that file has nothing left to replace, and goes in
            // numbered. So does every song wanting a file the batch brings back unchanged, which is not the library's to
            // give up.
            val questionedFileName = numberedSiblings[index] ?: family.takenFileName
            val isConflicting = questionedFileName != null && questionedFileName !in keptLibraryFileNames &&
                askedLibraryFileNames.add(questionedFileName)
            song.toEntry(
                status = if (isConflicting) ImportPlan.Status.CONFLICTING else ImportPlan.Status.NEW,
                replacesFileName = questionedFileName?.takeIf { isConflicting && it != song.fileName },
            )
        }.toMutableList()
        // Only the first of two repeats is written, so it takes along what files only the other brought.
        entries.forEach { entry -> entry.repeatedEntryIndex?.let { entries[it] = entries[it].withFilesOf(entry) } }
        return entries
    }

    /** What the first pass of [planSongs] found out about one song: the library file it already is, if any. */
    private data class LibraryMatch(
        val family: SongFamily,
        /** The song's text folded for comparison, where the first pass needed it; null where there was nothing to hold it against. */
        val comparable: String?,
        val libraryFileName: String?,
    )

    /**
     * Plans setlists by their collision family, without treating another file in the batch as a library conflict.
     *
     * A setlist is compared as it would be written, with every entry pointing where [songFileNames] (the name each song
     * file arrived under, mapped to the library file it ends up as) says its song went: a setlist that names an
     * incoming song is only the library's setlist when that song lands where the library's one points. Before anything
     * is written that is where the plan expects the songs to go ([plannedSongFileNames]), which is the answer for
     * everything but a conflicting song kept next to the library's one — the numbered name it gets is only known once
     * it has been written, which is why [replanSetlists] asks again then.
     */
    fun planSetlists(
        incoming: List<IncomingSetlist>,
        librarySetlists: List<Setlist>,
        songFileNames: SongFileNames,
    ) = planInOrder(
        incoming = incoming.inArrivingOrder(SETLIST_EXTENSIONS, { it.setlist.fileName }, { it.sourceFileName }),
        librarySetlists = librarySetlists,
        songFileNames = songFileNames,
    )

    /** [planSetlists] for a batch whose songs all share one origin. */
    fun planSetlists(
        incoming: List<IncomingSetlist>,
        librarySetlists: List<Setlist>,
        songFileNames: Map<String, String>,
    ) = planSetlists(incoming = incoming, librarySetlists = librarySetlists, songFileNames = SongFileNames.ofLooseFiles(songFileNames))

    /**
     * Plans the setlists of [planned] again once the songs have been written and [songFileNames] holds the names they
     * actually got, keeping the order of the plan so that each result lines up with the entry it was planned from.
     */
    fun replanSetlists(
        planned: List<ImportPlan.SetlistEntry>,
        librarySetlists: List<Setlist>,
        songFileNames: SongFileNames,
    ) = planInOrder(
        // The origin goes back in too, or the setlists written would point at the batch's songs rather than their own.
        incoming = planned.map { IncomingSetlist(setlist = it.setlist, sourceFileName = it.sourceFileName, origin = it.origin, isDated = it.isDated) },
        librarySetlists = librarySetlists,
        songFileNames = songFileNames,
    )

    /** [replanSetlists] for a batch whose songs all share one origin. */
    fun replanSetlists(
        planned: List<ImportPlan.SetlistEntry>,
        librarySetlists: List<Setlist>,
        songFileNames: Map<String, String>,
    ) = replanSetlists(planned = planned, librarySetlists = librarySetlists, songFileNames = SongFileNames.ofLooseFiles(songFileNames))

    /** Where the plan expects each song file to land: its own name, the library file it already is, or its repeat's. */
    fun plannedSongFileNames(songs: List<ImportPlan.SongEntry>): SongFileNames {
        val fileNames = arrayOfNulls<String>(songs.size)
        val songFileNames = mutableMapOf<Int?, MutableMap<String, String>>()
        val copies = SongCopies.FileNames()
        songs.forEachIndexed { index, entry ->
            val fileName = entry.repeatedEntryIndex?.let(fileNames::getOrNull) ?: copies.nameOf(entry)
            fileNames[index] = fileName
            entry.sourceFileName?.let { songFileNames.getOrPut(entry.origin) { mutableMapOf() }[it] = fileName }
        }
        return SongFileNames(songFileNames)
    }

    /**
     * The setlist as it is written: every entry following its song to the name [songFileNames] gives it, one per song
     * file, as the storage keeps them - the first, with its transposition, tempo and capo, as the storage does.
     */
    fun Setlist.withSongFileNames(songFileNames: Map<String, String>) = copy(
        entries = entries.map { entry -> entry.copy(songFileName = songFileNames[entry.songFileName] ?: entry.songFileName) },
    ).withDistinctSongs()

    private fun planInOrder(
        incoming: List<IncomingSetlist>,
        librarySetlists: List<Setlist>,
        songFileNames: SongFileNames,
    ): List<ImportPlan.SetlistEntry> {
        val libraryFamilies = librarySetlists.map { it.fileName }.groupedByFamily(SETLIST_EXTENSIONS)
        val librarySetlistsByFileName = librarySetlists.associateBy { it.fileName }
        val written = incoming.map { it.setlist.withSongFileNames(songFileNames.forOrigin(it.origin)) }
        val numberedSiblings = incoming.map { (setlist, sourceFileName) ->
            listedNumberedSibling(
                arrivedAs = sourceFileName,
                desired = setlist.fileName,
                members = setlist.fileName.familyKeys(SETLIST_EXTENSIONS).firstOrNull()?.let(libraryFamilies::get).orEmpty(),
                extensions = SETLIST_EXTENSIONS,
            )?.takeUnless { librarySetlistsByFileName.getValue(it).isNamedByItsTitle }
        }
        // See planSongs: every setlist against the library first, so that a library setlist the batch brings back
        // unchanged is known before a different one wanting its name could be made a question about replacing it.
        val identicalSetlists = incoming.mapIndexed { index, (setlist, sourceFileName, _, isDated) ->
            val members = setlist.fileName.familyKeys(SETLIST_EXTENSIONS).firstOrNull()?.let(libraryFamilies::get).orEmpty()
                .mapNotNull(librarySetlistsByFileName::get)
            // See planSongs: the file it arrived as first, which may also be one named before today's rule.
            (listOfNotNull(numberedSiblings[index]?.let(librarySetlistsByFileName::get), librarySetlistsByFileName[sourceFileName]) + members)
                .firstOrNull { it.holdsTheSameAs(written[index], isDated) }
        }
        val keptLibraryFileNames = identicalSetlists.mapNotNullTo(hashSetOf()) { it?.fileName }
        val plannedSetlists = mutableMapOf<String, MutableList<Setlist>>()
        val conflictingFileNames = mutableSetOf<String>()
        fun isQuestion(fileName: String?) =
            fileName in librarySetlistsByFileName && fileName !in keptLibraryFileNames && fileName !in conflictingFileNames
        return incoming.mapIndexed { index, (setlist, sourceFileName, origin, isDated) ->
            fun entry(fileName: String, status: ImportPlan.Status, replacesFileName: String? = null) = ImportPlan.SetlistEntry(
                fileName = fileName,
                setlist = setlist,
                status = status,
                sourceFileName = sourceFileName,
                origin = origin,
                isDated = isDated,
                replacesFileName = replacesFileName,
            )
            val identical = identicalSetlists[index]
            val planned = plannedSetlists.getOrPut(setlist.fileName) { mutableListOf() }
            when {
                identical != null -> entry(fileName = identical.fileName, status = ImportPlan.Status.IDENTICAL)
                // A repeat of an earlier one still goes back onto a numbered sibling of its own nothing has asked about yet.
                !isQuestion(numberedSiblings[index]) && planned.any { it.holdsTheSameAs(written[index], isDated) } ->
                    entry(fileName = setlist.fileName, status = ImportPlan.Status.IDENTICAL)

                else -> {
                    planned += written[index]
                    val questionedFileName = numberedSiblings[index] ?: setlist.fileName
                    val isConflicting = isQuestion(questionedFileName)
                    if (isConflicting) conflictingFileNames += questionedFileName
                    entry(
                        fileName = setlist.fileName,
                        status = if (isConflicting) ImportPlan.Status.CONFLICTING else ImportPlan.Status.NEW,
                        replacesFileName = questionedFileName.takeIf { isConflicting && it != setlist.fileName },
                    )
                }
            }
        }
    }

    /** Whether its title gives the very name its file has, any number at the end of it included. */
    private val Setlist.isNamedByItsTitle
        get() = fileName.isSpellingOf(LibraryFiles.normalizedName(title) + LibraryFiles.SETLIST_EXTENSION)

    /**
     * Every user-facing field decides whether a setlist is the same as the incoming [other], except the date of a file
     * that named none ([isOtherDated] false), and with it the countdown, which no file older than the date can say
     * either: the day [other] carries is then only the one it is imported on, which a copy of it already in the library
     * can never match - the bundled demo setlist is one, and asking for it again would otherwise always be a question.
     * The entries are compared as they are found, whatever case and Unicode form each setlist spells its songs in.
     */
    private fun Setlist.holdsTheSameAs(other: Setlist, isOtherDated: Boolean) =
        title == other.title && description == other.description &&
            (!isOtherDated || (date == other.date && isCountdownShown == other.isCountdownShown)) &&
            isArchived == other.isArchived && entries.byIdentity() == other.entries.byIdentity() &&
            closingBreaks == other.closingBreaks && unknownFields == other.unknownFields

    private fun List<Setlist.Entry>.byIdentity() = map { it.copy(songFileName = LibraryFiles.identityKey(it.songFileName)) }

    private fun IncomingSong.toEntry(
        status: ImportPlan.Status,
        fileName: String = this.fileName,
        repeatedEntryIndex: Int? = null,
        replacesFileName: String? = null,
    ) = ImportPlan.SongEntry(
        fileName = fileName,
        text = text,
        status = status,
        sourceFileName = sourceFileName,
        repeatedEntryIndex = repeatedEntryIndex,
        replacesFileName = replacesFileName,
        isConverted = isConverted,
        origin = origin,
        title = title,
        artist = artist,
        images = images,
        wholePageText = wholePageText,
        pageTitle = pageTitle,
        pageArtist = pageArtist,
        cutAfterLines = cutAfterLines,
        leftOutPartCount = leftOutPartCount,
    )

    private suspend fun readAll(
        fileNames: List<String>,
        readLibraryText: suspend (fileName: String) -> String?,
    ): Map<String, String?> = fileNames.chunked(READ_BATCH_SIZE).flatMap { batch ->
        coroutineScope { batch.map { fileName -> async { fileName to readLibraryText(fileName) } }.awaitAll() }
    }.toMap()

    /**
     * The library files [songFamilyOf] looks at: the name itself first and the rest by their number, so that where the
     * library holds the same text twice an incoming copy of it is always said to be the same one of them.
     */
    private fun familyCandidates(desired: String, members: List<String>) =
        (members + desired).distinct().sortedWith(compareBy<String>({ it != desired }, { it.length }, { it }))

    /** Builds a family once per import, however many incoming songs share its desired name, from [libraryTexts]. */
    private fun songFamilyOf(
        desired: String,
        members: List<String>,
        libraryTexts: Map<String, String?>,
    ): SongFamily {
        val libraryFileNames = mutableMapOf<String, MutableList<String>>()
        // The spelling the library lists the desired name under. Every name recorded here is what the setlists of the
        // batch are pointed at and what the import opens, so it has to be one the song list holds - and a file system
        // that does not tell case apart (macOS and Windows), or the two Unicode forms (APFS), answers a read of the
        // derived name with the file listed under another spelling of it.
        val listedDesired = members.firstOrNull { it == desired } ?: members.firstOrNull { it.isSpellingOf(desired) }
        var takenFileName: String? = null
        familyCandidates(desired, members).forEach { fileName ->
            // Already read, through the derived name the file system answered with it.
            if (fileName != desired && fileName == takenFileName) return@forEach
            val text = libraryTexts[fileName] ?: return@forEach
            // Only a read of the derived name itself says whether a replacement would have a file to write over. Where
            // the listing does not hold that name, the file that answered is the one it lists under another spelling;
            // with nothing listed under any spelling of it, it is a file written since the scan, under its own name.
            val listedName = if (fileName == desired) listedDesired ?: desired else fileName
            if (fileName == desired) takenFileName = listedName
            libraryFileNames.getOrPut(formattedComparable(text)) { mutableListOf() } += listedName
        }
        return SongFamily(takenFileName = takenFileName, libraryFileNames = libraryFileNames)
    }

    private class SongFamily(
        /**
         * The library file under the derived name itself, as the library lists it: what makes a different song a
         * question, and what replacing it writes over. Null while the name is free.
         */
        val takenFileName: String?,
        /** The library files each comparable text of the family is found in, in the order of [familyCandidates]. */
        private val libraryFileNames: Map<String, List<String>>,
    ) {
        private val plannedSongs = mutableListOf<IndexedValue<String>>()
        private val plannedEntryIndices = mutableMapOf<String, MutableList<Int>>()
        private var foldedSongCount = 0

        /** Whether the library holds any text in this family, which is what makes folding an incoming song worth it. */
        val hasLibraryTexts get() = libraryFileNames.isNotEmpty()

        /** Whether an earlier song of the batch has been planned under this name, which is what a repeat is held against. */
        val hasPlannedSongs get() = plannedSongs.isNotEmpty()

        fun libraryFileNamesOf(comparable: String) = libraryFileNames[comparable].orEmpty()

        /** The texts planned so far are only folded once a second song asks about them, which most never see. */
        fun plannedEntryIndicesOf(comparable: String): List<Int> {
            while (foldedSongCount < plannedSongs.size) {
                val song = plannedSongs[foldedSongCount++]
                plannedEntryIndices.getOrPut(formattedComparable(song.value)) { mutableListOf() } += song.index
            }
            return plannedEntryIndices[comparable].orEmpty()
        }

        fun plan(index: Int, text: String) {
            plannedSongs += IndexedValue(index = index, value = text)
        }
    }

    private val SETLIST_EXTENSIONS = listOf(LibraryFiles.SETLIST_EXTENSION)

    /** How many library files are read at once, bounded for the reason the song scan is. */
    private const val READ_BATCH_SIZE = 64
}
