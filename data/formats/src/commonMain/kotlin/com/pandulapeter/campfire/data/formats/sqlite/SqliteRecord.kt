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

/** How the texts of a database are written, by the number its header gives the encoding. */
internal enum class SqliteEncoding { UTF_8, UTF_16_LE, UTF_16_BE }

/**
 * Reads the values of a record, the bytes a row is stored as: a header of one type number per column, then the values
 * one after the other.
 *
 * @param payload The record, or as much of it as was read.
 * @param size How long the whole record is.
 */
internal class SqliteRecord(private val payload: ByteArray, private val size: Long, private val encoding: SqliteEncoding) {

    /**
     * The values of the columns at [indices], by their index: a number as a [Long] or a [Double], a text as a [String],
     * and anything else (a blob, a `NULL`, a value past the end of [payload] where the record goes on) left out.
     */
    fun values(indices: Set<Int>): Map<Int, Any> {
        val header = VarintReader(payload, position = 0)
        val headerSize = header.next()
        if (headerSize !in 1..size) throw SqliteException("Damaged database: a record's header is $headerSize bytes.")
        if (headerSize > payload.size) return emptyMap()
        val lastIndex = indices.maxOrNull() ?: return emptyMap()
        val values = mutableMapOf<Int, Any>()
        var position = headerSize
        var index = 0
        while (index <= lastIndex && header.position < headerSize) {
            val type = header.next()
            val length = lengthOf(type)
            if (length > size - position) throw SqliteException("Damaged database: a value goes past its record.")
            if (index in indices && position + length <= payload.size) valueOf(type, position.toInt(), length.toInt())?.let { values[index] = it }
            position += length
            index++
        }
        return values
    }

    private fun lengthOf(type: Long): Long = when (type) {
        in 0L..4L -> type
        5L -> 6L
        6L, 7L -> 8L
        8L, 9L -> 0L
        else -> if (type >= FIRST_BLOB_TYPE) (type - FIRST_BLOB_TYPE) / 2 else throw SqliteException("Damaged database: a value of type $type.")
    }

    private fun valueOf(type: Long, position: Int, length: Int): Any? = when {
        type == 0L -> null
        type <= 6L -> payload.signed(position, length)
        type == 7L -> Double.fromBits(payload.signed(position, length))
        type == 8L -> 0L
        type == 9L -> 1L
        type % 2 == 0L -> null
        encoding == SqliteEncoding.UTF_8 -> payload.decodeToString(position, position + length)
        else -> {
            val low = if (encoding == SqliteEncoding.UTF_16_LE) 0 else 1
            CharArray(length / 2) { index ->
                val at = position + index * 2
                ((payload[at + low].toInt() and 0xFF) or ((payload[at + 1 - low].toInt() and 0xFF) shl 8)).toChar()
            }.concatToString()
        }
    }

    private companion object {
        const val FIRST_BLOB_TYPE = 12L
    }
}
