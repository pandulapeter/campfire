/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.PrintStream
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * The crashes a UI test does not fail by itself, recorded while it is open. The app's `ApplicationScope` and the
 * repositories' and sync's scopes handle an exception nothing caught by printing it ("… ended in an exception nothing
 * caught: …"), so it only shows in the output; a plain thread's death goes to the default handler. Both are recorded
 * here: every line written to standard output or error that holds the phrase, and every throwable the default handler
 * receives. A coroutine without a handler (the view model's) is collected by kotlinx-coroutines-test's `runTest` instead,
 * which fails the test when it ends.
 *
 * The streams write through to the ones Gradle gave the test, and [close] puts back all three, so the next test class
 * in the same JVM is not recorded.
 */
internal class CrashRecorder : AutoCloseable {
    private val records = ConcurrentLinkedQueue<Throwable>()
    private val previousOut = System.out
    private val previousErr = System.err
    private val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

    init {
        System.setOut(recordingStream(previousOut))
        System.setErr(recordingStream(previousErr))
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            records.add(throwable)
            previousHandler?.uncaughtException(thread, throwable) ?: previousErr.println("Exception in thread \"${thread.name}\": $throwable")
        }
    }

    /** Whether anything has been recorded since this was opened. */
    val hasRecords get() = records.isNotEmpty()

    /** Throws the first crash recorded, if there is one. */
    fun check() {
        records.peek()?.let { throw it }
    }

    override fun close() {
        System.setOut(previousOut)
        System.setErr(previousErr)
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    }

    private fun recordingStream(target: PrintStream) = PrintStream(LineRecorder(target), true, Charsets.UTF_8)

    /** Writes through to [target], and records each line that reports a job's unhandled exception once it ends. */
    private inner class LineRecorder(private val target: PrintStream) : OutputStream() {
        private val line = ByteArrayOutputStream()

        @Synchronized
        override fun write(byte: Int) {
            target.write(byte)
            if (byte == '\n'.code) endLine() else line.write(byte)
        }

        @Synchronized
        override fun flush() = target.flush()

        private fun endLine() {
            val text = line.toString(Charsets.UTF_8)
            line.reset()
            if (text.contains(UNHANDLED_PHRASE)) records.add(IllegalStateException(text.trim()))
        }
    }
}

/** What the app's handlers print for a job's exception nothing caught (`ApplicationScope`, `RepositoryEnvironment`). */
private const val UNHANDLED_PHRASE = "exception nothing caught"
