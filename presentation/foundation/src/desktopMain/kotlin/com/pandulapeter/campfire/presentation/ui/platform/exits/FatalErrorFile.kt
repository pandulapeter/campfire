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

import com.pandulapeter.campfire.presentation.ui.platform.exitIntake
import java.io.File

/**
 * Writes what the JVM's fatal error file (`hs_err_pid<process>.log`) says of the process before this one into the log, where
 * it crashed in native code: the JVM leaves that file in the working directory, or in the temporary one where it may not
 * write there (an app started from the Finder or from Program Files). Called once, after the log is installed.
 */
fun takeFatalErrorOfTheJvm() {
    val intake = exitIntake ?: return
    val processId = intake.previousProcessId
    val file = listOf("user.dir", "java.io.tmpdir")
        .mapNotNull(System::getProperty)
        .map { File(it, "hs_err_pid$processId.log") }
        .firstOrNull { it.isFile }
    // Asked with nothing to take as well, which is what ends the first run.
    intake.take(listOfNotNull(file?.let { fatalErrorRecord(processId = processId, time = it.lastModified(), readText = it::readText) }))
}

internal fun fatalErrorRecord(processId: Long?, time: Long, readText: () -> String) = ExitRecord(
    id = "$processId/$time",
    isCrash = true,
    processId = processId,
    time = time,
    mayBeException = false,
    headline = "${java.time.Instant.ofEpochMilli(time)}, the JVM crashed",
    details = {
        try {
            fatalErrorOf(readText())
        } catch (exception: Exception) {
            "Could not read its fatal error file: ${exception.message}"
        }
    },
)

/**
 * The summary the file starts with and the stacks of the thread it crashed on. Nothing else of it: the environment, the
 * command line, and the memory map after them name the user and what else is installed.
 */
internal fun fatalErrorOf(file: String): String {
    val lines = file.lines()
    val summary = lines.takeWhile { it.startsWith("#") || it.isBlank() }.map { it.trim('#', ' ') }.filter { it.isNotEmpty() }
    val stacks = STACK_TITLES.flatMap { title ->
        // The Java frames follow the native ones with no blank line between.
        val section = lines.dropWhile { !it.startsWith(title) }
        section.take(1) + section.drop(1).takeWhile { line -> line.isNotBlank() && STACK_TITLES.none(line::startsWith) }.take(MAX_LINES)
    }
    return (summary + stacks).joinToString("\n")
}

private val STACK_TITLES = listOf("Current thread", "siginfo:", "Native frames:", "Java frames:")
private const val MAX_LINES = 40
