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

import com.pandulapeter.campfire.data.formats.zip.ByteArrayBuilder
import com.pandulapeter.campfire.data.formats.zip.ZipSource
import kotlinx.coroutines.yield

/**
 * Reads the rows of a SQLite database's tables, straight from the published file format
 * (https://www.sqlite.org/fileformat2.html): no library reads one on every platform. Only what copying rows out needs is
 * here: no index, no query, and no table without row numbers (`WITHOUT ROWID`), which is refused.
 *
 * The file is untrusted, and is read a page at a time from wherever it is, never held whole. A sound table's pages belong
 * to it alone, so reading more pages than the database has, which is where a loop or two rows sharing their pages end up,
 * is damage; so are cells that add up to more than the page they are in. Nothing is allocated by a size the file names
 * before that many bytes were read, and a row is read up to [MAX_ROW_SIZE]. Damage is a [SqliteException] for the whole
 * table rather than for its rows: a library silently missing some of its songs is worse than one that does not open.
 */
class SqliteDatabase private constructor(private val pages: SqlitePages, private val usableSize: Int, private val encoding: SqliteEncoding) {

    private var tables = emptyMap<String, SqliteTable>()

    /** Whether the database has a table called [name], in any case. */
    fun hasTable(name: String) = name.lowercase() in tables

    /**
     * Hands every row of [table] to [onRow], in the order of their numbers, with the values of those of [columns] the
     * table has. Column names are matched in any case, and are the row's as given here. No rows where there is no such
     * table.
     */
    suspend fun readRows(table: String, columns: Collection<String>, onRow: (SqliteRow) -> Unit) {
        tables[table.lowercase()]?.let { readRows(it, columns, onRow) }
    }

    private suspend fun readRows(table: SqliteTable, columns: Collection<String>, onRow: (SqliteRow) -> Unit) {
        val namesByIndex = columns.mapNotNull { name -> table.indexOf(name)?.let { it to name } }.toMap()
        TableWalk().rows(table.rootPage) { rowId, record ->
            val values = record.values(namesByIndex.keys)
            // The column that is the row's number is stored as a NULL.
            onRow(SqliteRow(namesByIndex.entries.associate { (index, name) -> name to (values[index] ?: rowId.takeIf { index == table.rowIdColumn }) }))
        }
    }

    /** One pass over a table, which may read as many pages as the database has. */
    private inner class TableWalk {
        private var pagesRead = 0L

        private suspend fun page(number: Long): ByteArray {
            if (++pagesRead > pages.count) throw SqliteException("Damaged database: a table's pages are linked in a loop.")
            return pages.read(number)
        }

        suspend fun rows(rootPage: Long, onRow: (rowId: Long, record: SqliteRecord) -> Unit) {
            val pending = ArrayDeque(listOf(rootPage))
            while (pending.isNotEmpty()) {
                yield()
                val number = pending.removeLast()
                val page = page(number)
                val start = if (number == 1L) FILE_HEADER_SIZE else 0
                val cellCount = page.unsigned(start + 3, 2).toInt()
                when (val type = page.unsignedByte(start)) {
                    INTERIOR_PAGE -> {
                        if (pagesRead + pending.size + cellCount >= pages.count) throw SqliteException("Damaged database: a table has more pages than the file.")
                        pending += page.unsigned(start + 8, 4)
                        // The last one in is read first, so the rows come out in their order.
                        for (index in cellCount - 1 downTo 0) pending += page.unsigned(page.cellAt(start + 12, index), 4)
                    }
                    LEAF_PAGE -> {
                        var remaining = usableSize
                        for (index in 0 until cellCount) remaining -= row(page, page.cellAt(start + 8, index), remaining, onRow)
                    }
                    else -> throw SqliteException("Page $number, of type $type, is not one of a table with row numbers.")
                }
            }
        }

        private fun ByteArray.cellAt(pointers: Int, index: Int) = unsigned(pointers + index * 2, 2).toInt()

        /** Reads the row whose cell is at [offset] of [page], answering how many bytes of the page it takes, at most [remaining]. */
        private suspend fun row(page: ByteArray, offset: Int, remaining: Int, onRow: (rowId: Long, record: SqliteRecord) -> Unit): Int {
            val reader = VarintReader(page, position = offset)
            val size = reader.next()
            val rowId = reader.next()
            if (size < 0) throw SqliteException("Damaged database: a row of $size bytes.")
            val localSize = localSizeOf(size)
            val end = reader.position + localSize + if (localSize < size) PAGE_NUMBER_SIZE else 0
            if (end > usableSize || end - offset > remaining) throw SqliteException("Damaged database: a row does not fit its page.")
            val payload = ByteArrayBuilder(localSize)
            payload.bytes(page, reader.position, localSize)
            val wanted = minOf(size, MAX_ROW_SIZE.toLong()).toInt()
            var next = if (localSize < size) page.unsigned(end - PAGE_NUMBER_SIZE, PAGE_NUMBER_SIZE) else 0L
            while (payload.size < wanted) {
                val overflow = page(next)
                next = overflow.unsigned(0, PAGE_NUMBER_SIZE)
                payload.bytes(overflow, PAGE_NUMBER_SIZE, minOf(usableSize - PAGE_NUMBER_SIZE, wanted - payload.size))
            }
            onRow(rowId, SqliteRecord(payload = payload.build(), size = size, encoding = encoding))
            return end - offset
        }

        /** How many bytes of a row of [size] are in its page, the rest being on overflow pages: the format's own formula. */
        private fun localSizeOf(size: Long): Int {
            val most = usableSize - 35
            if (size <= most) return size.toInt()
            val least = (usableSize - 12) * 32 / 255 - 23
            val filled = least + ((size - least) % (usableSize - PAGE_NUMBER_SIZE)).toInt()
            return if (filled <= most) filled else least
        }
    }

    companion object {

        /**
         * Opens the database in [source], and with it the write-ahead log beside it ([wal], a file of the database's name
         * and `-wal`), which holds what was written since SQLite last moved it into the file. Throws a [SqliteException]
         * for what is no database this reads; whatever a source throws is passed on.
         */
        suspend fun open(source: ZipSource, wal: ZipSource? = null): SqliteDatabase {
            val log = wal?.let { SqliteWal.open(it) }
            val fileHeader = if (source.size >= FILE_HEADER_SIZE) ByteArray(FILE_HEADER_SIZE).also { source.read(0, it, 0, it.size) } else null
            if (fileHeader != null && !isDatabase(fileHeader)) throw SqliteException("Not a SQLite database.")
            val pageSize = log?.pageSize?.toLong() ?: fileHeader?.unsigned(16, 2)?.let { if (it == 1L) 65_536L else it }
            if (pageSize == null || !SqlitePages.isPageSize(pageSize)) throw SqliteException("Not a SQLite database.")
            val pages = SqlitePages(source = source, wal = log, pageSize = pageSize.toInt())
            // Read again as the first page, which the log may hold a newer one of.
            val header = pages.read(1)
            if (!isDatabase(header)) throw SqliteException("Not a SQLite database.")
            if (header.unsignedByte(19) > WAL_READ_VERSION) throw SqliteException("A database of a newer format than this reads.")
            val usableSize = pages.pageSize - header.unsignedByte(20)
            if (usableSize < MIN_USABLE_SIZE) throw SqliteException("Damaged database: $usableSize usable bytes on a page.")
            val encoding = when (val number = header.unsigned(56, 4)) {
                0L, 1L -> SqliteEncoding.UTF_8
                2L -> SqliteEncoding.UTF_16_LE
                3L -> SqliteEncoding.UTF_16_BE
                else -> throw SqliteException("Damaged database: text encoding $number.")
            }
            return SqliteDatabase(pages = pages, usableSize = usableSize, encoding = encoding).apply { readSchema() }
        }

        /** Whether a file starting with [head] says it is a SQLite database. */
        private fun isDatabase(head: ByteArray) = MAGIC.indices.all { head[it] == MAGIC[it] }

        /** The most of one row that is read; what its later columns hold past it is null. */
        const val MAX_ROW_SIZE = 16 shl 20

        private val MAGIC = "SQLite format 3\u0000".encodeToByteArray()
        private val SCHEMA = SqliteTable(rootPage = 1, columns = listOf("type", "name", "tbl_name", "rootpage", "sql"), rowIdColumn = null)
        private const val FILE_HEADER_SIZE = 100
        private const val WAL_READ_VERSION = 2
        private const val MIN_USABLE_SIZE = 480
        private const val INTERIOR_PAGE = 5
        private const val LEAF_PAGE = 13
        private const val PAGE_NUMBER_SIZE = 4
    }

    private suspend fun readSchema() {
        val found = mutableMapOf<String, SqliteTable>()
        readRows(SCHEMA, SCHEMA.columns) { row ->
            val name = row.text("name")
            val rootPage = row.long("rootpage")
            val sql = row.text("sql")
            if (row.text("type") == "table" && name != null && rootPage != null && sql != null) found[name.lowercase()] = SqliteTable.of(rootPage, sql)
        }
        tables = found
    }
}
