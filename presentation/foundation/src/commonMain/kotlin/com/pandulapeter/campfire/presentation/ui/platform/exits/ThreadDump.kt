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
 * What says why the app did not respond, of the dump of every thread Android takes then: the main thread, and the ones that
 * held what it, or the one before, was waiting for, under the system's own build. Empty where [dump] has no main thread.
 */
internal fun blockedThreadsOf(dump: String): String {
    val threads = threadStart.split(dump).drop(1).map { it.substringBefore("\n\n").trimEnd() }
    val chain = mutableListOf(threads.firstOrNull { it.startsWith("\"main\" ") } ?: return "")
    while (chain.size < MAX_THREADS) {
        val holder = heldBy.find(chain.last())?.groupValues?.get(1) ?: break
        chain += threads.firstOrNull { it !in chain && Regex("\\btid=$holder\\b") in it.lineSequence().first() } ?: break
    }
    // The lines starting with | are the scheduler's figures, and three times as long as they are useful.
    val stacks = chain.map { thread -> thread.lineSequence().filterNot { it.trimStart().startsWith("| ") }.take(MAX_LINES).joinToString("\n") }
    return (listOfNotNull(dump.lineSequence().firstOrNull { it.startsWith("Build fingerprint: ") }) + stacks).joinToString("\n")
}

/** A thread ends with an empty line, but the first one, the main thread, has none before it. */
private val threadStart = Regex("^(?=\")", RegexOption.MULTILINE)
private val heldBy = Regex("held by thread (\\d+)")
private const val MAX_THREADS = 4
private const val MAX_LINES = 50
