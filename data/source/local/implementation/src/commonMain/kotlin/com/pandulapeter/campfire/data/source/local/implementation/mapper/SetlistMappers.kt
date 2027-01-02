/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.keepingSongs
import com.pandulapeter.campfire.data.model.setlist.withDistinctSongs
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistBreakDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistSongDocument
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Whether the document names a day that reads as one, a day of every year (`--12-24`) included. [toModel] gives one
 * that does not the day it is handed.
 */
internal val SetlistDocument.isDated get() = date?.let { it.toLocalDate() ?: it.toYearlessDay() } != null

/**
 * [undatedDay] is today: the day of a document that names none, and the day a day of every year is counted from, which
 * is that day itself or the first one after it.
 */
internal fun SetlistDocument.toModel(fileName: String, size: Long, undatedDay: LocalDate) = Setlist(
    fileName = fileName,
    title = title,
    description = description,
    date = date?.let { it.toLocalDate() ?: it.toYearlessDay()?.firstFrom(undatedDay) } ?: undatedDay,
    isCountdownShown = isCountdownShown,
    isArchived = isArchived,
    entries = songs.map { it.toModel() },
    size = size,
    unknownFields = unknownFields.toFieldsText(),
    closingBreaks = closingBreaks.map { it.toModel() },
    needsNewerVersion = SetlistDocumentFormat.needsNewerVersion(this),
)
    // A document that was edited by hand can leave a blank entry behind or name the same song twice. The second
    // mention is dropped and the first one wins, its transposition with it: the screens key their rows and the
    // pager its pages by the song's file name, and a setlist naming a song twice would put the same key up twice.
    .keepingSongs { it.songFileName.isNotBlank() }
    .withDistinctSongs()

/** Written the way it is read, so that a file never carries a duplicate whatever built the setlist in memory. */
internal fun Setlist.toDocument() = withDistinctSongs().let { distinct ->
    SetlistDocument(
        title = title,
        description = description,
        date = date.toString(),
        isCountdownShown = isCountdownShown,
        isArchived = isArchived,
        songs = distinct.entries.map { it.toDocument() },
        closingBreaks = distinct.closingBreaks.map { it.toDocument() },
        unknownFields = unknownFields.toFields(),
    )
}

/**
 * The setlist with its entries as the storage lists the songs they name ([listedNameOf], `FileStorage.listedNameOf`), so
 * that they can be compared with the library's songs. The first of two that then name one song wins, as in [toModel].
 */
internal fun Setlist.respelled(listedNameOf: (String) -> String) =
    copy(entries = entries.map { it.copy(songFileName = listedNameOf(it.songFileName)) }).withDistinctSongs()

/** [Setlist.respelled] for the entries a deleted song remembers its place among, whose breaks are the setlist's own to keep. */
internal fun List<Setlist.Entry>.respelled(listedNameOf: (String) -> String) =
    map { it.copy(songFileName = listedNameOf(it.songFileName)) }.distinctBy { it.songFileName }

internal fun SetlistSongDocument.toModel() = Setlist.Entry(
    songFileName = file,
    transposition = transposition,
    tempo = tempo,
    capo = capo,
    unknownFields = unknownFields.toFieldsText(),
    note = note.orEmpty(),
    breaks = breaks.map { it.toModel() },
)

internal fun Setlist.Entry.toDocument() = SetlistSongDocument(
    file = songFileName,
    transposition = transposition,
    tempo = tempo,
    capo = capo,
    note = note.takeIf { it.isNotBlank() },
    breaks = breaks.map { it.toDocument() },
    unknownFields = unknownFields.toFields(),
)

private fun SetlistBreakDocument.toModel() =
    Setlist.Break(title = title, length = ChordProDuration.parse(duration), unknownFields = unknownFields.toFieldsText())

private fun Setlist.Break.toDocument() =
    SetlistBreakDocument(title = title, duration = length?.let(ChordProDuration::format), unknownFields = unknownFields.toFields())

/** An ISO date, or the day of an ISO date-time (`2026-10-06T20:00:00`), which names the day just as well. */
private fun String.toLocalDate() = try {
    LocalDate.parse(trim().substringBefore('T'))
} catch (_: IllegalArgumentException) {
    null
}

/**
 * The month and day of an ISO date without a year (`--12-24`), which names that day of every year: what a setlist
 * offered year after year, such as the website's Christmas one, is dated with. Only ever read: [toDocument] writes the
 * day it stood for.
 */
private fun String.toYearlessDay() = YEARLESS_DAY.matchEntire(trim())
    ?.let { match -> match.groupValues[1].toInt() to match.groupValues[2].toInt() }
    ?.takeIf { (month, day) -> dayOf(year = LEAP_YEAR, month = month, day = day) != null }

/** The first such day that is not before [today]; February 29 waits for its year. */
private fun Pair<Int, Int>.firstFrom(today: LocalDate) = (today.year..today.year + YEARS_BETWEEN_LEAP_DAYS).firstNotNullOfOrNull { year ->
    dayOf(year = year, month = first, day = second)?.takeIf { it >= today }
}

private fun dayOf(year: Int, month: Int, day: Int) = try {
    LocalDate(year, month, day)
} catch (_: IllegalArgumentException) {
    null
}

private val YEARLESS_DAY = Regex("""--(\d{2})-(\d{2})""")
private const val LEAP_YEAR = 2000

/** 2096 to 2104: a century that is no leap year puts eight years between two of them. */
private const val YEARS_BETWEEN_LEAP_DAYS = 8

private fun JsonObject.toFieldsText() = if (isEmpty()) "" else toString()

/** The model's text is only ever one this mapper wrote, but it is a public field, and a save is no place to fail. */
private fun String.toFields() = if (isEmpty()) JsonObject(emptyMap()) else try {
    Json.parseToJsonElement(this) as? JsonObject ?: JsonObject(emptyMap())
} catch (_: IllegalArgumentException) {
    JsonObject(emptyMap())
}
