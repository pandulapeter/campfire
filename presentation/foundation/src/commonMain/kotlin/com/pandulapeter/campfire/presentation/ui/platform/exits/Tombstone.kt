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

/**
 * What a native crash's tombstone (Android's `debuggerd/proto/tombstone.proto`, whose field numbers these are) says of where
 * the crash was: the system's build, the signal, the reason an abort gave, and the frames of the thread it was on, each with its library's build
 * ID, which is what finds the library's symbols. The registers, the memory, the open files, and the system's log it holds as
 * well are left out.
 */
internal fun crashOf(tombstone: ByteArray): String {
    var crashedThread = 0L
    val lines = mutableListOf<String>()
    val threads = mutableMapOf<Long, ByteArray>()
    tombstone.protoFields().forEach { field ->
        when (field.number) {
            2 -> lines += "Build fingerprint: ${field.text}"
            6 -> crashedThread = field.value
            10 -> lines += signalOf(field.bytes)
            14 -> lines += "Abort message: ${field.text}"
            15 -> field.bytes.protoFields().firstOrNull { it.number == 1 }?.let { lines += "Cause: ${it.text}" }
            16 -> {
                val entry = field.bytes.protoFields().toList()
                threads[entry.firstOrNull { it.number == 1 }?.value ?: 0] = entry.firstOrNull { it.number == 2 }?.bytes ?: ByteArray(0)
            }
        }
    }
    threads[crashedThread]?.let { thread ->
        val fields = thread.protoFields().toList()
        lines += "Thread ${fields.firstOrNull { it.number == 2 }?.text.orEmpty()}"
        fields.filter { it.number == 4 }.take(MAX_FRAMES).forEachIndexed { index, frame -> lines += frameOf(index, frame.bytes) }
    }
    return lines.joinToString("\n")
}

private fun signalOf(signal: ByteArray): String {
    val fields = signal.protoFields().associateBy { it.number }
    val address = fields[9]?.value?.takeIf { fields[8]?.value == 1L }
    return "Signal ${fields[1]?.value ?: 0} (${fields[2]?.text.orEmpty()}), code ${fields[3]?.value?.toInt() ?: 0} (${fields[4]?.text.orEmpty()})" +
        address?.let { ", at ${it.asAddress()}" }.orEmpty()
}

private fun frameOf(index: Int, frame: ByteArray): String {
    val fields = frame.protoFields().associateBy { it.number }
    val function = fields[4]?.text?.takeIf { it.isNotEmpty() }?.let { " ($it+${fields[5]?.value ?: 0})" }.orEmpty()
    val buildId = fields[8]?.text?.takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()
    return "  #$index ${(fields[1]?.value ?: 0).asAddress()} ${fields[6]?.text.orEmpty().substringAfterLast('/')}$function$buildId"
}

internal fun Long.asAddress() = "0x" + toULong().toString(16)

private const val MAX_FRAMES = 40

/** One field of a protobuf message: a number is in [value], a text or a message in [bytes]. */
private class ProtoField(val number: Int, val value: Long, val bytes: ByteArray) {
    val text get() = bytes.decodeToString()
}

/** The fields of a protobuf message, as many as are whole: a message cut short ends where it was cut. */
private fun ByteArray.protoFields(): Sequence<ProtoField> = sequence {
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
