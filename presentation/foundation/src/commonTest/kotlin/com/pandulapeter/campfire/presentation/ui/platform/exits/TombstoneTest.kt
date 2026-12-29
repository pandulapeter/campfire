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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class TombstoneTest {

    private fun varint(value: Long): ByteArray {
        var rest = value
        val bytes = mutableListOf<Byte>()
        do {
            val low = (rest and 0x7F).toInt()
            rest = rest ushr 7
            bytes += (if (rest == 0L) low else low or 0x80).toByte()
        } while (rest != 0L)
        return bytes.toByteArray()
    }

    private fun number(field: Int, value: Long) = varint(field.toLong() shl 3) + varint(value)

    private fun bytes(field: Int, value: ByteArray) = varint((field.toLong() shl 3) or 2) + varint(value.size.toLong()) + value

    private fun text(field: Int, value: String) = bytes(field, value.encodeToByteArray())

    private fun thread(id: Long, name: String, vararg frames: ByteArray) = bytes(
        16,
        number(1, id) + bytes(2, number(1, id) + text(2, name) + frames.fold(ByteArray(0)) { all, frame -> all + bytes(4, frame) }),
    )

    private val tombstone = text(2, "google/a/b:17/C/1:user/release-keys") + number(5, 100) + number(6, 102) + text(9, "com.pandulapeter.campfire") +
        bytes(10, number(1, 11) + text(2, "SIGSEGV") + number(3, -6) + text(4, "SI_TKILL") + number(8, 1) + number(9, 0x10)) +
        text(14, "it is gone") +
        thread(100, "main", number(1, 1)) +
        thread(
            102,
            "RenderThread",
            number(1, 0x1f00) + number(2, -1) + text(4, "SkCanvas::draw") + number(5, 24) + text(6, "/data/app/x/libskiko.so") + text(8, "abcd"),
            number(1, 0x20) + text(6, "/apex/libc.so"),
        ) +
        bytes(18, text(1, "main") + bytes(2, text(6, "a line of the system’s log")))

    @Test
    fun `the signal and the crashed thread’s frames are read and nothing of the system’s log`() = assertEquals(
        """
        Build fingerprint: google/a/b:17/C/1:user/release-keys
        Signal 11 (SIGSEGV), code -6 (SI_TKILL), at 0x10
        Abort message: it is gone
        Thread RenderThread
          #0 0x1f00 libskiko.so (SkCanvas::draw+24) abcd
          #1 0x20 libc.so
        """.trimIndent(),
        crashOf(tombstone),
    )

    @Test
    fun `a tombstone cut short or damaged is read as far as it goes`() {
        tombstone.indices.forEach { crashOf(tombstone.copyOf(it)) }
        repeat(500) { seed ->
            val random = Random(seed)
            crashOf(tombstone.copyOf().also { damaged -> repeat(4) { damaged[random.nextInt(damaged.size)] = random.nextInt().toByte() } })
        }
    }
}
