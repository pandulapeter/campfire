/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.library

import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.source.TestPictures
import com.pandulapeter.campfire.testing.HardName
import kotlinx.datetime.LocalDate
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

/** A file picked for an import: an archive with its [entries] by path, or one loose file under its [name]. */
internal class PickedFile(val name: String, val entries: Map<String, ByteArray>, val isArchive: Boolean)

/**
 * What a user of [LibrarySimulation] writes, names, and is sent, from few enough titles that names collide all the time:
 * titles that normalize alike, that end in the number a collision adds, in another script, and too long for a file name.
 * No two texts it writes are the same unless it hands out an earlier one on purpose, since each ends in a line of its
 * own ([versionOf]), which is how the simulation knows a song again under whatever name it is filed.
 */
internal class GeneratedLibrary(private val random: Random) {

    private var version = 0

    fun songText(title: String = title(), artist: String = (if (random.nextInt(8) == 0) HARD_NAMES else ARTISTS).random(random), picture: String? = null) = buildString {
        append("{title: $title}\n")
        if (random.nextInt(4) == 0) append("{subtitle: ${SUBTITLES.random(random)}}\n")
        if (artist.isNotEmpty()) append("{artist: $artist}\n")
        if (random.nextInt(4) == 0) append("{transpose: 2}\n")
        if (picture != null) append("{image: src=\"$picture\"}\n")
        append("[G]Down by the [D]water\n")
        append(nextVersion())
    }

    fun title() = (if (random.nextInt(4) == 0) HARD_NAMES else TITLES).random(random)

    /** [text] as somebody left it after an edit: the header, the words, or the picture changed, and a line of its own. */
    fun edited(text: String): String {
        val lines = text.trimEnd().lines()
        val changed = when (random.nextInt(5)) {
            0 -> lines.map { if (it.startsWith("{title:")) "{title: ${title()}}" else it }
            1 -> lines.filterNot { it.startsWith("{image:") }
            2 -> lines.filterNot { it.startsWith("{subtitle:") }
            else -> lines
        }
        return changed.filterNot(::isVersion).joinToString("\n", postfix = "\n") + nextVersion()
    }

    private fun nextVersion() = "[C]Version ${++version}\n"

    fun setlist(songNames: List<String>) = Setlist(
        fileName = "",
        title = (if (random.nextInt(6) == 0) HARD_NAMES else SETLIST_TITLES).random(random),
        description = listOf("", "By the fire").random(random),
        date = date(),
        isCountdownShown = random.nextBoolean(),
        isArchived = random.nextInt(5) == 0,
        entries = List(if (songNames.isEmpty()) 0 else random.nextInt(5)) { entry(songNames.random(random)) }.distinctBy { LibraryFiles.identityKey(it.songFileName) },
        closingBreaks = breaks(),
        size = 0,
    )

    fun date() = LocalDate(2026, 1 + random.nextInt(12), 1 + random.nextInt(28))

    fun entry(songName: String) = Setlist.Entry(
        songFileName = songName,
        transposition = random.nextInt(-2, 3),
        tempo = listOf(null, 90, 140).random(random),
        capo = listOf(null, 0, 3).random(random),
        note = listOf("", "", "Capo on").random(random),
        breaks = breaks(),
    )

    fun breaks() = List(listOf(0, 0, 1, 2).random(random)) {
        Setlist.Break(title = listOf("", "Interval").random(random), length = listOf(null, 20.minutes).random(random))
    }

    fun overrides() = SongOverrides(
        transposition = listOf(null, -1, 4).random(random),
        tempo = listOf(null, 77).random(random),
        capo = listOf(null, 0, 2).random(random),
    )

    fun styleText(name: String = STYLE_NAMES.random(random)) =
        "{x_campfire_start_of_style: label=\"$name\" time=\"4/4\"}\n{x_campfire_track: kick: ${List(4) { if (random.nextBoolean()) "x" else "." }.joinToString(" ")}}\n{x_campfire_end_of_style}\n"

    fun styleName() = STYLE_NAMES.random(random)

    /**
     * A folder or an archive somebody sends: songs under the names an export gives them, under numbers, or under names of
     * their own, some of them [libraryTexts] coming back; the setlists playing them; styles; and in an archive pictures.
     */
    suspend fun picked(libraryTexts: Collection<String>, libraryNames: Collection<String>, libraryStyles: Map<String, String>): List<PickedFile> {
        val isArchive = random.nextBoolean()
        val files = linkedMapOf<String, ByteArray>()
        repeat(random.nextInt(5)) { index ->
            val picture = if (isArchive && random.nextInt(3) == 0) "photo ${random.nextInt(4)}.png" else null
            val text = when (random.nextInt(4)) {
                0 -> libraryTexts.randomOrNull(random) ?: songText()
                1 -> files.values.firstOrNull()?.decodeToString()?.takeIf { it.startsWith("{title") } ?: songText()
                else -> songText(picture = picture)
            }
            val title = text.lineSequence().first().removePrefix("{title: ").removeSuffix("}")
            val name = when (random.nextInt(4)) {
                0 -> "song $index.cho"
                1 -> LibraryFiles.normalizedName(title) + "_2.cho"
                2 -> "$title.cho"
                else -> LibraryFiles.normalizedName(title) + ".cho"
            }
            if (files.keys.none { LibraryFiles.isSameLibraryName(it, name) }) files[name] = text.encodeToByteArray()
        }
        val songNames = files.keys.toList()
        repeat(random.nextInt(3)) { index ->
            val setlist = setlist(songNames + songNames + libraryNames.take(2) + "nowhere.cho")
            val document = setlist.toDocument().let { if (random.nextInt(4) == 0) it.copy(date = null) else it }
            files["set $index${LibraryFiles.SETLIST_EXTENSION}"] = SetlistDocumentFormat.encode(document).encodeToByteArray()
        }
        if (random.nextInt(3) == 0) files["groove${LibraryFiles.STYLE_EXTENSION}"] = styleText().encodeToByteArray()
        // A style of the library coming back under a name of its own, beside another one that has the name of its file.
        if (libraryStyles.isNotEmpty() && random.nextInt(3) == 0) {
            val (name, text) = libraryStyles.entries.random(random)
            files["mine${LibraryFiles.STYLE_EXTENSION}"] = text.encodeToByteArray()
            files[name] = styleText().encodeToByteArray()
        }
        if (!isArchive) return files.map { (name, bytes) -> PickedFile(name = name, entries = mapOf(name to bytes), isArchive = false) }
        repeat(4) { files["${LibraryFiles.ARCHIVE_FILES_FOLDER}photo $it.png"] = TestPictures.png(seed = it, size = 200) }
        return listOf(PickedFile(name = "sent.zip", entries = files, isArchive = true))
    }

    companion object {
        /** Every name that can be a header's value and a file's, as a song sent under its title is named. */
        private val HARD_NAMES = HardName.entries.filter { it.canNameFile(LibraryFiles.SONG_EXTENSION) }.map { it.text }.filter { name -> name.isNotBlank() && name == name.trim() && name.none { it in "{}" } && !LibraryFiles.isHiddenFileName(name) }

        private val TITLES = listOf("River", "River!", "River 2", "Route 66", "Árvíztűrő", "arvizturo", "שיר", "Con", "Long ".repeat(40).trim())
        private val SUBTITLES = listOf("Live", "2")
        private val ARTISTS = listOf("", "", "Ann", "The Bobs & Co")
        private val SETLIST_TITLES = listOf("Gig", "gig", "Gig 2", "Route 66", "Nyár", "Broken")
        private val STYLE_NAMES = listOf("Folk", "folk", "Folk 2", "Waltz")

        private fun isVersion(line: String) = line.startsWith("[C]Version ")

        /** The line that tells [text] from every other one written, whatever an import or a tag added to it. */
        fun versionOf(text: String?) = text?.lineSequence()?.lastOrNull(::isVersion)
    }
}

/** The archive a [PickedFile] is. */
internal suspend fun PickedFile.zipped() = ZipWriter.write(entries.map { (name, bytes) -> ZipEntry(name, bytes) })
