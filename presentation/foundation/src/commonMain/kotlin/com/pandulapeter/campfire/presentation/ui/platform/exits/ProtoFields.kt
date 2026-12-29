/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

/** One field of a protobuf message: a number is in [value], a text or a message in [bytes]. */
internal class ProtoField(val number: Int, val value: Long, val bytes: ByteArray) {
    val text get() = bytes.decodeToString()
}

/** The fields of a protobuf message, as many as are whole: a message cut short ends where it was cut. */
internal fun ByteArray.protoFields(): Sequence<ProtoField> = sequence {
    var position = 0

    fun readNumber(): Long? {
        var number = 0L
        var shift = 0
        while (position < size && shift < Long.SIZE_BITS) {
            val byte = this@protoFields[position++].toInt()
            number = number or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) return number
            shift += 7
        }
        return null
    }

    while (position < size) {
        val key = readNumber() ?: break
        val number = (key ushr 3).toInt()
        val length = when ((key and 7).toInt()) {
            0 -> {
                yield(ProtoField(number = number, value = readNumber() ?: break, bytes = ByteArray(0)))
                continue
            }
            1 -> 8L
            2 -> readNumber() ?: break
            5 -> 4L
            else -> break
        }
        if (length !in 0..(size - position).toLong()) break
        yield(ProtoField(number = number, value = 0, bytes = copyOfRange(position, position + length.toInt())))
        position += length.toInt()
    }
}
