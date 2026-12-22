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

/**
 * The pages a write-ahead log holds and its database does not yet: what was committed since SQLite last moved the log
 * into the file. The log may end in a transaction nobody committed, and behind that in what is left of an older log, so
 * only the frames up to the last commit whose salts and running checksum are the log's own count.
 *
 * @param pageCount How many pages the database has with the log's last commit.
 */
internal class SqliteWal private constructor(val pageSize: Int, val pageCount: Long, private val source: ZipSource, private val offsets: Map<Long, Long>) {

    /** How many different pages the log holds. */
    val heldPageCount get() = offsets.size

    /** Fills [page] with the log's version of page [number], answering whether it has one. */
    suspend fun read(number: Long, page: ByteArray): Boolean {
        source.read(offsets[number] ?: return false, page, 0, pageSize)
        return true
    }

    /** SQLite's checksum over 8 bytes at a time, each running on from what came before it. */
    private class Checksum(private val isBigEndian: Boolean) {
        private var first = 0
        private var second = 0

        fun add(bytes: ByteArray, length: Int) {
            for (at in 0 until length step 8) {
                first += bytes.word(at) + second
                second += bytes.word(at + 4) + first
            }
        }

        fun matches(bytes: ByteArray, offset: Int) = first == bytes.unsigned(offset, 4).toInt() && second == bytes.unsigned(offset + 4, 4).toInt()

        private fun ByteArray.word(at: Int): Int {
            val value = unsigned(at, 4).toInt()
            if (isBigEndian) return value
            return (value ushr 24) or ((value ushr 8) and 0xFF00) or ((value shl 8) and 0xFF0000) or (value shl 24)
        }
    }

    companion object {

        /** The committed pages of the log [source], or null where it holds none, as SQLite takes one it does not recognize. */
        suspend fun open(source: ZipSource): SqliteWal? {
            if (source.size < HEADER_SIZE) return null
            val header = ByteArray(HEADER_SIZE).also { source.read(0, it, 0, HEADER_SIZE) }
            val magic = header.unsigned(0, 4)
            val pageSize = header.unsigned(8, 4)
            if (magic != LITTLE_ENDIAN_MAGIC && magic != LITTLE_ENDIAN_MAGIC + 1) return null
            if (!SqlitePages.isPageSize(pageSize)) return null
            val checksum = Checksum(isBigEndian = magic != LITTLE_ENDIAN_MAGIC)
            checksum.add(header, HEADER_SIZE - 8)
            if (!checksum.matches(header, HEADER_SIZE - 8)) return null
            val committed = mutableMapOf<Long, Long>()
            val pending = mutableMapOf<Long, Long>()
            var pageCount = 0L
            var position = HEADER_SIZE.toLong()
            val frameHeader = ByteArray(FRAME_HEADER_SIZE)
            val page = ByteArray(pageSize.toInt())
            while (source.size - position >= FRAME_HEADER_SIZE + pageSize) {
                source.read(position, frameHeader, 0, FRAME_HEADER_SIZE)
                if (frameHeader.unsigned(8, 8) != header.unsigned(16, 8)) break
                source.read(position + FRAME_HEADER_SIZE, page, 0, page.size)
                checksum.add(frameHeader, 8)
                checksum.add(page, page.size)
                if (!checksum.matches(frameHeader, 16)) break
                pending[frameHeader.unsigned(0, 4)] = position + FRAME_HEADER_SIZE
                val pageCountAfterCommit = frameHeader.unsigned(4, 4)
                if (pageCountAfterCommit != 0L) {
                    pageCount = pageCountAfterCommit
                    committed += pending
                    pending.clear()
                }
                position += FRAME_HEADER_SIZE + pageSize
            }
            return if (committed.isEmpty()) null else SqliteWal(pageSize = pageSize.toInt(), pageCount = pageCount, source = source, offsets = committed)
        }

        private const val HEADER_SIZE = 32
        private const val FRAME_HEADER_SIZE = 24
        private const val LITTLE_ENDIAN_MAGIC = 0x377F0682L
    }
}
