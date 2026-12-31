/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

/**
 * The arguments this process was started with as Windows holds them. Java's launcher reads its command line through the
 * system's code page, so a character outside it (`ő` on a Western one, Cyrillic, an emoji) reaches `main` as a `?` or a
 * look-alike letter, and a file named with one is not found, or another file is. Windows keeps the command line in
 * UTF-16, which [WindowsHelper] reads for this.
 */
internal object WindowsCommandLine {

    /**
     * [args] with every character as it was typed, or [args] itself: on another system, started with none (so that a
     * plain start loads no library for this), in a build without the helper, and wherever the command line does not end
     * in [args] ([argumentsRecovered]).
     */
    fun recovered(args: List<String>): List<String> {
        if (!isWindows || args.isEmpty()) return args
        if (!WindowsHelper.isLoaded) return args
        return argumentsRecovered(args, WindowsHelper.commandLine()?.toList().orEmpty())
    }
}

/**
 * The last arguments of [commandLine], one for each of [args], where each is the argument Java read through the code
 * page: the same text wherever it is ASCII, which no code page changes. Anything else leaves [args] as they are, since
 * the launcher may have rewritten them (a wildcard it expanded, an `@file` it read).
 */
internal fun argumentsRecovered(args: List<String>, commandLine: List<String>): List<String> {
    val written = commandLine.takeLast(args.size)
    return if (written.size == args.size && args.indices.all { isReadThroughCodePage(read = args[it], written = written[it]) }) written else args
}

private fun isReadThroughCodePage(read: String, written: String) =
    Regex(NON_ASCII.split(written).joinToString(separator = ".*", transform = Regex::escape), RegexOption.DOT_MATCHES_ALL).matches(read)

private val NON_ASCII = Regex("[^\\x00-\\x7F]+")
