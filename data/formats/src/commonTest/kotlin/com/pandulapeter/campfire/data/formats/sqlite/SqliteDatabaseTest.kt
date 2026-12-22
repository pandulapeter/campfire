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

import com.pandulapeter.campfire.data.formats.zip.ByteArrayZipSource
import com.pandulapeter.campfire.data.formats.zip.Mutator
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Reads the databases of [SqliteFixtures], sound and damaged. */
internal class SqliteDatabaseTest {

    private suspend fun open(bytes: ByteArray, wal: ByteArray? = null) = SqliteDatabase.open(ByteArrayZipSource(bytes), wal?.let(::ByteArrayZipSource))

    private suspend fun SqliteDatabase.rows(table: String, vararg columns: String) = mutableListOf<SqliteRow>().also { rows -> readRows(table, columns.toList()) { rows += it } }

    private suspend fun notes(bytes: ByteArray, wal: ByteArray? = null) = open(bytes, wal).rows("Note", "ID", "body").associate { it.text("ID") to it.text("body") }

    @Test
    fun `a table of many pages is read in the order of its rows`() = runTest {
        val rows = open(SqliteFixtures.file("utf-8.sqlite3")).rows("note", "id", "amount", "ratio")

        assertEquals((1..700).map { "note-$it" } + "last", rows.map { it.text("id") })
        assertEquals((1L..700L).map { it * 1_000_000 } + null, rows.map { it.long("amount") })
        assertEquals("0.25", rows.first().text("ratio"))
        assertEquals("1", rows[3].text("ratio"))
        assertEquals(175L, rows[699].long("ratio"))
    }

    @Test
    fun `a text on overflow pages is read whole in every encoding`() = runTest {
        listOf("utf-8.sqlite3", "utf-16le.sqlite3", "utf-16be.sqlite3").forEach { name ->
            assertEquals("Start " + "Ő".repeat(5_000) + " end", notes(SqliteFixtures.file(name))["note-7"], name)
        }
    }

    @Test
    fun `a column added after a row was written is null in it`() = runTest {
        val rows = open(SqliteFixtures.file("utf-8.sqlite3")).rows("Note", "extra", "picture", "nowhere")

        assertNull(rows.first().text("extra"))
        assertEquals("added", rows.last().text("extra"))
        assertNull(rows.last().text("picture"))
        assertNull(rows.last().text("nowhere"))
    }

    @Test
    fun `an integer primary key is the number of its row`() = runTest {
        val database = open(SqliteFixtures.file("utf-8.sqlite3"))

        assertEquals(listOf(-3L to "minus three", 5L to "five", 9_000_000_000L to "many"), database.rows("Numbered", "id", "name").map { it.long("id") to it.text("name") })
        assertEquals("7", database.rows("NumberedApart", "id").single().text("id"))
    }

    @Test
    fun `a missing table has no rows and one without row numbers is refused`() = runTest {
        val database = open(SqliteFixtures.file("utf-8.sqlite3"))

        assertFalse(database.hasTable("Song"))
        assertTrue(database.rows("Song", "title").isEmpty())
        assertFailsWith<SqliteException> { database.rows("Unnumbered", "id") }
    }

    @Test
    fun `a database left in WAL mode is read with and without its log`() = runTest {
        val file = SqliteFixtures.file("wal.sqlite3")
        val log = SqliteFixtures.file("wal.sqlite3-wal")

        assertEquals(mapOf<String?, String?>("old" to "before", "kept" to "same"), notes(file))
        assertEquals(mapOf<String?, String?>("old" to "before", "kept" to "same"), notes(file, ByteArray(0)))
        val withLog = notes(file, log)
        assertEquals(32, withLog.size)
        assertEquals("after", withLog["old"])
        assertEquals("written to the log 30", withLog["new-30"])
    }

    @Test
    fun `a transaction the log does not hold whole is left out`() = runTest {
        val file = SqliteFixtures.file("wal.sqlite3")
        val log = SqliteFixtures.file("wal.sqlite3-wal")
        val expected = mapOf<String?, String?>("old" to "after", "kept" to "same")

        assertEquals(expected, notes(file, log.copyOf(log.size - 100)))
        assertEquals(expected, notes(file, log.copyOf().also { it[log.size - 1] = (it[log.size - 1] + 1).toByte() }))
    }

    @Test
    fun `what is no database and a cut off one are refused`() = runTest {
        val file = SqliteFixtures.file("utf-8.sqlite3")

        assertFailsWith<SqliteException> { open(ByteArray(0)) }
        assertFailsWith<SqliteException> { open(ByteArray(4_096) { 'a'.code.toByte() }) }
        assertFailsWith<SqliteException> { open(file.copyOf(100)) }
        assertFailsWith<SqliteException> { notes(file.copyOf(file.size / 2)) }
    }

    @Test
    fun `a table linked in a loop is refused`() = runTest {
        // The root of Note is page 2, whose rightmost child becomes the root itself.
        val file = SqliteFixtures.file("utf-8.sqlite3").also { it.writePageNumber(at = PAGE_SIZE + 8, number = 2) }

        assertFailsWith<SqliteException> { notes(file) }
    }

    @Test
    fun `an overflow page naming itself as the next ends with its row`() = runTest {
        val file = SqliteFixtures.file("utf-8.sqlite3")
        // Every overflow page, told by the long body it holds.
        val overflowPages = (file.indices step PAGE_SIZE).filter { file[it + 6] == file[it + 8] && file[it + 6] < 0 }
        overflowPages.forEach { file.writePageNumber(at = it, number = it / PAGE_SIZE + 1) }

        assertTrue(overflowPages.size > 10)
        assertEquals(701, notes(file).size)
    }

    @Test
    fun `cells sharing the bytes of one row are refused`() = runTest {
        val file = SqliteFixtures.file("utf-8.sqlite3")
        val leaf = (PAGE_SIZE until file.size step PAGE_SIZE).first { file[it].toInt() == 13 && file[it + 4] > 5 }
        file[leaf + 4] = 100
        for (cell in 1 until 100) file.copyInto(file, leaf + 8 + cell * 2, leaf + 8, leaf + 10)

        assertFailsWith<SqliteException> { notes(file) }
    }

    @Test
    fun `damaged databases are read or refused`() = runTest {
        val files = listOf("utf-16le.sqlite3", "wal.sqlite3").map { SqliteFixtures.file(it) }
        val log = SqliteFixtures.file("wal.sqlite3-wal")
        repeat(MUTATIONS) { seed ->
            val mutator = Mutator(seed)
            val isLogDamaged = seed % 4 == 3
            val file = files[seed % files.size].let { if (isLogDamaged) it else mutator.mutate(it) }
            try {
                val database = open(file, if (seed % 2 == 0) null else if (isLogDamaged) mutator.mutate(log) else log)
                listOf("Note", "Numbered", "NumberedApart").forEach { database.rows(it, "ID", "body", "amount", "ratio", "extra", "name") }
            } catch (_: SqliteException) {
                // Refused.
            } catch (exception: Throwable) {
                fail("Seed $seed failed with $exception", exception)
            }
        }
    }

    private fun ByteArray.writePageNumber(at: Int, number: Int) {
        for (index in 0 until 4) this[at + index] = (number ushr (24 - index * 8)).toByte()
    }

    private companion object {
        const val PAGE_SIZE = 512
        const val MUTATIONS = 2_000
    }
}
