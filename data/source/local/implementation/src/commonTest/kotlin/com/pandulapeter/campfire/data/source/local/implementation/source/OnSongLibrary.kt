/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.formats.zip.ByteArrayZipSource
import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipReader
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import kotlin.io.encoding.Base64

/**
 * An OnSong library of invented songs in the tables OnSong makes, written by sqlite3 (3.54): `OnSong.sqlite3` and its
 * `OnSong.sqlite3-wal`, which alone holds the second set, packed into one zip archive in Base64.
 *
 * - Songs: `KETTLE` (chord rows, in C), `LANTERN` (in G, a capo of 2 switched on in the library alone), `LANTERN-OFF`
 *   (the same title, `Capo: 2` in its text and switched off), `HARBOUR` (ChordPro, in D), `CHART` and `GONE` (shown as
 *   PDFs), `LOOSE` (a text file's, with no text in the database), a deleted one, and OnSong's welcome and template songs.
 * - Sets: `EVENING` (27 December 2026: `KETTLE`, `HARBOUR` in F, `LANTERN` in A at a capo of 4, the deleted song, and
 *   `CHART`), one without a title before it (3 January 2027: `LANTERN-OFF`, `LANTERN` without its capo, and `KETTLE` in a
 *   key of another mode), and OnSong's welcome set.
 */
internal object OnSongLibrary {

    const val DATABASE = "OnSong.sqlite3"
    const val LOG = "OnSong.sqlite3-wal"
    val CHART = "%PDF-1.4 a chart".encodeToByteArray()

    suspend fun file(name: String) = ZipReader.read(ByteArrayZipSource(Base64.decode(ARCHIVE))).entries.single { it.name == name }.bytes

    /** The library as a backup holds it: beside the database, the files of its songs, one written for a typed song too, and what is OnSong's own. */
    suspend fun backup(database: ByteArray? = null, log: ByteArray? = null) = ZipWriter.write(
        listOf(
            ZipEntry("Songs/KETTLE/Copper Kettle Morning.onsong", "Copper Kettle Morning\nThe Sample Makers\n\n[C]Copper kettle".encodeToByteArray()),
            ZipEntry("Songs/CHART/Printed Chart.pdf", CHART),
            ZipEntry("Songs/OTHER/Printed Chart.pdf", "%PDF-1.4 another chart".encodeToByteArray()),
            ZipEntry("Loose Text.txt", "[G]Loose as the [D]wind".encodeToByteArray()),
            ZipEntry("OnSong Manual.pdf", "%PDF-1.4 the manual".encodeToByteArray()),
            ZipEntry("Media/backing.mp3", ByteArray(64)),
            ZipEntry(DATABASE, database ?: file(DATABASE)),
            ZipEntry(LOG, log ?: file(LOG)),
        ),
    )

    /**
     * A backup by an older version, whose database keeps its notes as property lists: one song in G with a capo of 2 switched off, its tempo,
     * time signature, and copyright in its notes alone, and one set playing it in A at a tempo of its own.
     */
    fun olderBackup() = Base64.decode(OLDER_ARCHIVE)

    private const val OLDER_ARCHIVE =
        "UEsDBBQAAAAIAAAAgUtdCVZAlQMAAAAYAAAOAAAAT25Tb25nLnNxbGl0ZTPtWM1u20YQJvVjWQQMIQdBQH3olgHaGKC1VgIkqaPIZSzZFUIrikkXMILAWItr" +
        "iTXJZZcr27rVjos8QR+hT9JbLwV66Av00Fco0EuGkigpkdICRYACDj8sqeHM7OzM7A5XXPO54QiKThj3iED3pIwky9JXCEmSlIVrSZoiM75iyNK/IyuVf/xl" +
        "Jf0XED9LqVfpX+WfUhaQHxKXR9lc6fZt+VVWkGOXmszvmlQ0BfVmyKXt/YZuNZClPzEaaEaA7oRA1NEZ4Z0e4aj1zEKtA8PQQtBZxGfcprzp2/QCOb6gXTqV" +
        "oXpjRz8wLLShCU78MGAhnSgtkNlP6SAeQOuQgMXKms8EDWPR2qWWzpVWV+UrPBvh+CezKDJ0Z4HrqL3f3NP3D9HTxqEmHOHSBVH3PY/wGa84JYLayIb7+3Kg" +
        "DaXC8Siqgydr65mlkr4qS06kEH7nwgI7In3Bhs9HYw+PKmMie9WUc6ViUb7uT6ODKzUX138O6njgOj6dxsQgy76YPJ/SwTlENMm3pgJHnTydOC4NiOhNGP2Q" +
        "Rjx0zJhLif/hZt3ucyIc5i9eBppNXRrNRTzu/LJb+yK1VHpU/KfUj/KehrpZjopnJSpk+QcJWoL/C9cX8q3iPXy5tVKQlgsFefn18+W9pmHsOa6LTAEl6CGr" +
        "z33H71o9ikziBbD89sgp5eECHWVOSYElt4le7L5ULOoFbFNRvgEuRZVNBZhDE+HIxIv6SzGysru7m6puXXguOgNdWJWP1Up5Q0XU7zAb5I/VA2tn/aG6VVOq" +
        "n9WfbVuH7QYKXCcUqH3wxGhuI3UdYz0ALzCuW3XUNpqmhcAGxo2WitSeEMEmxufn52USaZU7zIsUQ9zmLKBcDAwwtg4dyrawVRhmZP0td4BrOx1RU/JVKNoa" +
        "sb/th2KH8W2oqyqOWCA5IW5IcazTYcGAO92emMghdgiodnej8gC12DGzB+hzSN+j6K0TVvFYPO4eCqdzOmhFlTkxQDgnEZGPncmPdEWU7VgLeOO6rlWqOCaj" +
        "TjgOAceG5ntP+n55f7bzSBFevabT9QlMHX03qvv44TSEeKgqHuaypihR/cP+DC1BggQfCXLpYj7aYob7f/pPCVqCBAluJkpyrrC6kstL5teEn9FQ6L+//u17" +
        "+Mof7f9/S9ASJEjw8SCTLuTN4f6f+kOCliDBTcTVJ3K+UIzOVa4/NaP/vLp+Mw82Fp8XPLg7c14w9/3/BlBLAQIUAxQAAAAIAAAAgUtdCVZAlQMAAAAYAAAO" +
        "AAAAAAAAAAAAAACAAQAAAABPblNvbmcuc3FsaXRlM1BLBQYAAAAAAQABADwAAADBAwAAAAA="

    private const val ARCHIVE =
        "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"
}
