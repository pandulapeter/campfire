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

import java.io.File

/**
 * The arguments this process was started with as Windows holds them. Java's launcher reads its command line through the
 * system's code page, so a character outside it (`ő` on a Western one, Cyrillic, an emoji) reaches `main` as a `?` or a
 * look-alike letter, and a file named with one is not found, or another file is. Windows keeps the command line in
 * UTF-16, which the web view helper, the one native library of the app's own, reads for this (`CampfireWebView.cpp`).
 */
internal object WindowsCommandLine {

    /**
     * [args] with every character as it was typed, or [args] itself: on another system, started with none (so that a
     * plain start loads no library for this), in a build without the helper, and wherever the command line does not end
     * in [args] ([argumentsRecovered]).
     */
    fun recovered(args: List<String>): List<String> {
        if (!isWindows || args.isEmpty()) return args
        val library = System.getProperty("compose.application.resources.dir")
            ?.let { File(it, System.mapLibraryName(HELPER_LIBRARY_NAME)) }
            ?.takeIf { it.isFile }
            ?: return args
        return try {
            System.load(library.absolutePath)
            argumentsRecovered(args, arguments()?.toList().orEmpty())
        } catch (_: LinkageError) {
            args
        }
    }

    /** The whole command line split as Windows splits one, the program and the runtime's own options first; null where it cannot be read. */
    @JvmStatic
    external fun arguments(): Array<String>?

    /** The name `NativeWebView` loads the helper by, from the same folder. */
    private const val HELPER_LIBRARY_NAME = "campfirewebview"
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
