/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.sqlite

import com.pandulapeter.campfire.data.formats.zip.ZipSource

/** The pages of a database, numbered from 1, each as the last commit left it: the [wal]'s where it holds the page, else the file's. */
internal class SqlitePages(private val source: ZipSource, private val wal: SqliteWal?, val pageSize: Int) {

    /** How many pages there are, never more than the bytes hold, whatever the log says. */
    val count: Long = (source.size / pageSize).let { inFile -> if (wal == null) inFile else minOf(wal.pageCount, inFile + wal.heldPageCount) }

    /** The page [number], read anew every time. */
    suspend fun read(number: Long): ByteArray {
        if (number !in 1..count) throw SqliteException("Damaged database: page $number of $count.")
        val page = ByteArray(pageSize)
        if (wal?.read(number, page) == true) return page
        val position = (number - 1) * pageSize
        if (position > source.size - pageSize) throw SqliteException("Damaged database: page $number is past the end of the file.")
        source.read(position, page, 0, pageSize)
        return page
    }

    companion object {
        fun isPageSize(size: Long) = size in 512L..65_536L && size and (size - 1) == 0L
    }
}
