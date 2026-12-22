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

/** Reads the unsigned byte at [offset]. */
internal fun ByteArray.unsignedByte(offset: Int): Int {
    requireBytes(offset, 1)
    return this[offset].toInt() and 0xFF
}

/** Reads the big-endian integer of [length] bytes at [offset], the first of them as an unsigned one. */
internal fun ByteArray.unsigned(offset: Int, length: Int): Long {
    requireBytes(offset, length)
    var value = 0L
    for (index in offset until offset + length) value = (value shl 8) or (this[index].toLong() and 0xFF)
    return value
}

/** Reads the big-endian two's complement integer of [length] bytes (1 to 8) at [offset]. */
internal fun ByteArray.signed(offset: Int, length: Int): Long {
    val unusedBits = 64 - length * 8
    return (unsigned(offset, length) shl unusedBits) shr unusedBits
}

private fun ByteArray.requireBytes(offset: Int, count: Int) {
    if (offset < 0 || offset > size - count) throw SqliteException("Damaged database: $count byte(s) at offset $offset are outside $size.")
}

/** Reads the variable-length integers of [bytes] one after the other, from [position]. */
internal class VarintReader(private val bytes: ByteArray, var position: Int) {

    fun next(): Long {
        var value = 0L
        repeat(MAX_LENGTH - 1) {
            val byte = bytes.unsignedByte(position++)
            value = (value shl 7) or (byte and 0x7F).toLong()
            if (byte < 0x80) return value
        }
        return (value shl 8) or bytes.unsignedByte(position++).toLong()
    }

    private companion object {
        const val MAX_LENGTH = 9
    }
}
