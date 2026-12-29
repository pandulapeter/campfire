/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.testing

import kotlin.random.Random

/**
 * Hands every reader [text] as a cut or a slip leaves it: ended after any of its characters, there with a backslash as the
 * last one, and with single characters picked by [seed] taken out or turned into a backslash or half an emoji. A reader of
 * [readers], each under its name, may throw nothing but what [isRefusal] says its caller takes for a refused file. [step]
 * leaves out all but every so many ends of a text long for its reader.
 */
fun assertReadsDamaged(text: String, readers: Map<String, (String) -> Unit>, step: Int = 1, seed: Int = 1, isRefusal: (Throwable) -> Boolean = { false }) {
    val random = Random(seed)
    val failures = mutableMapOf<String, String>()
    fun read(damaged: String) = readers.forEach { (name, read) ->
        val thrown = runCatching { read(damaged) }.exceptionOrNull()?.takeUnless(isRefusal) ?: return@forEach
        val failure = "$name: ${thrown::class.simpleName}"
        if (failure !in failures) failures[failure] = "${thrown.message} for \"${damaged.takeLast(60)}\"\n${thrown.stackTraceToString().lines().take(6).joinToString("\n")}"
    }
    for (end in 0..text.length step step) {
        read(text.substring(0, end))
        read(text.substring(0, end) + "\\")
    }
    if (text.isNotEmpty()) {
        repeat(CHANGES) {
            val at = random.nextInt(text.length)
            listOf("", "\\", "\uD83D").forEach { read(text.replaceRange(at, at + 1, it)) }
        }
    }
    if (failures.isNotEmpty()) throw AssertionError(failures.entries.joinToString("\n\n") { "${it.key}: ${it.value}" })
}

private const val CHANGES = 200
